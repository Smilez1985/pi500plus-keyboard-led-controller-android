package org.pi500kbd.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import java.util.List;

/**
 * Draws the keyboard from the hardware LED geometry (x/y 0..224/0..64) with the
 * physical key shapes of the Pi 500+ ISO layout: wide space bar, backspace, tab,
 * caps lock, shifts and the tall ISO enter key, all rounded with one uniform gap.
 * Optional key captions (German/English layout) from the VIA keymap.
 * Tap selects/deselects a key (hit test).
 */
public class KeyboardView extends View {

    public interface OnSelectionChangedListener {
        void onSelectionChanged(int count);
    }

    public interface OnLedPickListener {
        void onLedPicked(int idx);
    }

    private static final float MARGIN = 0.2f;        // world units (u)
    private static final float WORLD_W = 16.4f;      // 16u keyboard + 2 * margin
    private static final float WORLD_H = 6.4f;       // 6 rows + 2 * margin
    private static final float GAP = 0.14f;          // same gap between every key
    private static final float RADIUS = 0.12f;
    private static final float ENTER_RADIUS = 0.18f;
    private static final float X_PITCH = 15f;        // LED x steps per 1u

    private List<Keyboard.Led> leds;
    private float[] hsv = new float[0];      // 3 values per LED, 0..255 like the keyboard
    private boolean[] selected = new boolean[0];
    private String[] labels = new String[0];
    private int[] press = new int[0];      // press colour HSV per LED (-1 = none)
    private float[] keyLeft = new float[0];  // per LED: world rect in u (drawing + hit test)
    private float[] keyTop = new float[0];
    private float[] keyRight = new float[0];
    private float[] keyBottom = new float[0];
    private boolean[] keyEnter = new boolean[0];
    private float[] notchLeft = new float[0];
    private OnSelectionChangedListener selectionListener;
    private OnLedPickListener pickListener;
    private boolean pickMode;

    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint hintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path enterPath = new Path();
    private float scale = 1f;
    private float offX;
    private float offY;

    public KeyboardView(Context context) {
        super(context);
        init();
    }

    public KeyboardView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public KeyboardView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        bgPaint.setColor(0xFF12131A);
        outlinePaint.setColor(Color.WHITE);
        outlinePaint.setStyle(Paint.Style.STROKE);
        outlinePaint.setStrokeWidth(0.06f);
        hintPaint.setColor(0xFF9AA0B4);
        hintPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setFakeBoldText(true);
    }

    public void setLeds(List<Keyboard.Led> leds) {
        this.leds = leds;
        int n = leds == null ? 0 : leds.size();
        hsv = new float[n * 3];
        selected = new boolean[n];
        labels = new String[n];
        keyLeft = new float[n];
        keyTop = new float[n];
        keyRight = new float[n];
        keyBottom = new float[n];
        keyEnter = new boolean[n];
        notchLeft = new float[n];
        for (int i = 0; i < n; i++) {
            computeKey(i, leds.get(i));
        }
        // ISO enter notch: same gap to the key left of it in row 3 (column 13)
        int enterIdx = -1;
        int leftOfNotch = -1;
        for (int i = 0; i < n; i++) {
            Keyboard.Led led = leds.get(i);
            if (led.row == 2 && led.col == 14) {
                enterIdx = i;
            }
            if (led.row == 3 && led.col == 13) {
                leftOfNotch = i;
            }
        }
        if (enterIdx >= 0 && leftOfNotch >= 0) {
            notchLeft[enterIdx] = keyRight[leftOfNotch] + GAP;
        }
        invalidate();
    }

    /** Physical key in world units (u): position from LED geometry, width from the layout. */
    private void computeKey(int i, Keyboard.Led led) {
        float cx = (led.x + 7.5f) / X_PITCH + MARGIN;
        float cy = led.row + 0.5f + MARGIN;
        if (led.row == 2 && led.col == 14) {
            // ISO enter: tall key spanning rows 2 and 3, wide at the top, notch at the bottom left.
            keyEnter[i] = true;
            keyLeft[i] = 13.5f + GAP / 2f + MARGIN;
            keyRight[i] = 15.0f - GAP / 2f + MARGIN;
            keyTop[i] = 2.0f + GAP / 2f + MARGIN;
            keyBottom[i] = 4.0f - GAP / 2f + MARGIN;
            return;
        }
        float w = widthFor(led);
        keyLeft[i] = cx - w / 2f + GAP / 2f;
        keyRight[i] = cx + w / 2f - GAP / 2f;
        keyTop[i] = cy - 0.5f + GAP / 2f;
        keyBottom[i] = cy + 0.5f - GAP / 2f;
    }

    private static float widthFor(Keyboard.Led led) {
        int r = led.row;
        int c = led.col;
        if (r == 1 && c == 14) {
            return 2.0f;                       // Backspace
        }
        if (r == 2 && c == 0) {
            return 1.5f;                       // Tab
        }
        if (r == 3 && c == 0) {
            return 1.75f;                      // Caps Lock
        }
        if (r == 4 && c == 0) {
            return 1.25f;                      // left Shift
        }
        if (r == 4 && c == 13) {
            return 1.75f;                      // right Shift
        }
        if (r == 5 && (c == 0 || c == 1 || c == 2)) {
            return 1.25f;                      // Ctrl, GUI, Alt
        }
        if (r == 5 && c == 6) {
            return 6.25f;                      // Space bar
        }
        return 1.0f;
    }

    public void setAllHsv(int h, int s, int v) {
        if (leds == null) {
            return;
        }
        for (int i = 0; i < leds.size(); i++) {
            hsv[i * 3] = h;
            hsv[i * 3 + 1] = s;
            hsv[i * 3 + 2] = v;
        }
        invalidate();
    }

    /** Replaces the whole HSV state (3 values per LED, 0..255 like the keyboard). */
    public void setHsvState(int[] state) {
        int n = leds == null ? 0 : leds.size();
        hsv = new float[n * 3];
        if (state != null) {
            int m = Math.min(hsv.length, state.length);
            for (int i = 0; i < m; i++) {
                hsv[i] = state[i];
            }
        }
        invalidate();
    }

    /** Indices of all currently selected LEDs. */
    public int[] getSelectedIndices() {
        int c = getSelectedCount();
        int[] out = new int[c];
        int k = 0;
        for (int i = 0; i < selected.length; i++) {
            if (selected[i]) {
                out[k++] = i;
            }
        }
        return out;
    }

    public void setLedHsv(int idx, int h, int s, int v) {
        if (leds == null || idx < 0 || idx >= leds.size()) {
            return;
        }
        hsv[idx * 3] = h;
        hsv[idx * 3 + 1] = s;
        hsv[idx * 3 + 2] = v;
        invalidate();
    }

    /** Press colours (HSV 0..255) per LED, h = -1 when none: label is drawn bold+underlined in it. */
    public void setPressColours(int[] colours) {
        int n = leds == null ? 0 : leds.size();
        press = new int[n * 3];
        for (int i = 0; i < press.length; i++) {
            press[i] = (colours != null && i < colours.length) ? colours[i] : -1;
        }
        invalidate();
    }

    private void labelPaintFor(int i) {
        boolean hasPress = i * 3 + 2 < press.length && press[i * 3] >= 0;
        if (hasPress) {
            labelPaint.setColor(Color.HSVToColor(new float[]{
                    press[i * 3] * 360f / 255f,
                    press[i * 3 + 1] / 255f,
                    press[i * 3 + 2] / 255f}));
            labelPaint.setUnderlineText(true);
        } else {
            labelPaint.setColor(contrastColor(hsv[i * 3 + 1] / 255f, hsv[i * 3 + 2] / 255f));
            labelPaint.setUnderlineText(false);
        }
        labelPaint.setFakeBoldText(true);
    }

    /** Key captions (one per LED), e.g. from {@link KeyLabels}. */
    public void setLabels(String[] labels) {
        int n = leds == null ? 0 : leds.size();
        this.labels = new String[n];
        if (labels != null) {
            System.arraycopy(labels, 0, this.labels, 0, Math.min(n, labels.length));
        }
        invalidate();
    }

    public void setOnSelectionChangedListener(OnSelectionChangedListener l) {
        this.selectionListener = l;
    }

    /** Eyedropper mode: the next tap reports the tapped LED instead of toggling selection. */
    public void setPickMode(boolean on) {
        this.pickMode = on;
    }

    public void setOnLedPickListener(OnLedPickListener l) {
        this.pickListener = l;
    }

    public int getLedCount() {
        return leds == null ? 0 : leds.size();
    }

    public int getSelectedCount() {
        int c = 0;
        for (boolean b : selected) {
            if (b) {
                c++;
            }
        }
        return c;
    }

    public void selectAll() {
        for (int i = 0; i < selected.length; i++) {
            selected[i] = true;
        }
        invalidate();
        if (selectionListener != null) {
            selectionListener.onSelectionChanged(getSelectedCount());
        }
    }

    public void clearSelection() {
        for (int i = 0; i < selected.length; i++) {
            selected[i] = false;
        }
        invalidate();
        if (selectionListener != null) {
            selectionListener.onSelectionChanged(0);
        }
    }

    private void drawEnter(Canvas canvas, int i) {
        // One continuous rounded L-shape: outer corners rounded, notch corners rounded too,
        // no seam or pinch where the wide top part meets the lower part.
        float l = offX + keyLeft[i] * scale;
        float r = offX + keyRight[i] * scale;
        float t = offY + keyTop[i] * scale;
        float b = offY + keyBottom[i] * scale;
        float nl = offX + notchLeft[i] * scale;
        float mid = offY + (3.0f + MARGIN) * scale;
        float rad = ENTER_RADIUS * scale;
        float[] xs = {l, r, r, nl, nl, l};
        float[] ys = {t, t, b, b, mid, mid};
        enterPath.reset();
        roundedPolygon(enterPath, xs, ys, rad);
        canvas.drawPath(enterPath, fillPaint);
        if (selected[i]) {
            canvas.drawPath(enterPath, outlinePaint);
        }
        String label = (i < labels.length) ? labels[i] : null;
        if (label != null && !label.isEmpty()) {
            float textSize = 0.40f * scale;
            labelPaint.setTextSize(textSize);
            labelPaintFor(i);
            float cx = (l + r) / 2f;
            float cy = offY + (2.5f + MARGIN) * scale
                    - (labelPaint.ascent() + labelPaint.descent()) / 2f;
            canvas.drawText(label, cx, cy, labelPaint);
        }
    }

    /** Closed polygon with each corner rounded by a quadratic bend (works for convex and concave). */
    private static void roundedPolygon(Path path, float[] xs, float[] ys, float rad) {
        int n = xs.length;
        for (int i = 0; i < n; i++) {
            int ip = (i + n - 1) % n;
            int in = (i + 1) % n;
            float dx1 = xs[ip] - xs[i];
            float dy1 = ys[ip] - ys[i];
            float len1 = (float) Math.hypot(dx1, dy1);
            float dx2 = xs[in] - xs[i];
            float dy2 = ys[in] - ys[i];
            float len2 = (float) Math.hypot(dx2, dy2);
            float r1 = Math.min(rad, len1 / 2f);
            float r2 = Math.min(rad, len2 / 2f);
            float p1x = xs[i] + (len1 > 0 ? dx1 / len1 * r1 : 0);
            float p1y = ys[i] + (len1 > 0 ? dy1 / len1 * r1 : 0);
            float p2x = xs[i] + (len2 > 0 ? dx2 / len2 * r2 : 0);
            float p2y = ys[i] + (len2 > 0 ? dy2 / len2 * r2 : 0);
            if (i == 0) {
                path.moveTo(p1x, p1y);
            } else {
                path.lineTo(p1x, p1y);
            }
            path.quadTo(xs[i], ys[i], p2x, p2y);
        }
        path.close();
    }

    private static int contrastColor(float sat, float val) {
        float brightness = val * (1f - 0.45f * sat);
        return brightness > 0.6f ? 0xCC111111 : 0xEEFFFFFF;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int heightMode = MeasureSpec.getMode(heightMeasureSpec);
        if (heightMode != MeasureSpec.EXACTLY) {
            // 8.1b: wrap_content -> height follows the keyboard's aspect ratio
            // (16.4 : 6.4), so the preview stays compact in the single-column layout.
            int width = MeasureSpec.getSize(widthMeasureSpec);
            int height = width > 0 ? Math.round(width * WORLD_H / WORLD_W) : 0;
            setMeasuredDimension(width, height);
            return;
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        rect.set(0, 0, w, h);
        canvas.drawRoundRect(rect, 16f, 16f, bgPaint);

        if (leds == null || leds.isEmpty()) {
            hintPaint.setTextSize(Math.max(28f, h * 0.09f));
            canvas.drawText(getContext().getString(R.string.kv_hint), w / 2f, h / 2f, hintPaint);
            return;
        }

        scale = Math.min(w / WORLD_W, h / WORLD_H);
        offX = (w - WORLD_W * scale) / 2f;
        offY = (h - WORLD_H * scale) / 2f;
        outlinePaint.setStrokeWidth(Math.max(2f, 0.05f * scale));

        float[] hsvColor = new float[3];
        for (int i = 0; i < leds.size(); i++) {
            hsvColor[0] = hsv[i * 3] * 360f / 255f;
            hsvColor[1] = hsv[i * 3 + 1] / 255f;
            hsvColor[2] = hsv[i * 3 + 2] / 255f;
            fillPaint.setColor(Color.HSVToColor(hsvColor));

            if (keyEnter[i]) {
                drawEnter(canvas, i);
                continue;
            }
            rect.set(offX + keyLeft[i] * scale, offY + keyTop[i] * scale,
                    offX + keyRight[i] * scale, offY + keyBottom[i] * scale);
            float r = RADIUS * scale;
            canvas.drawRoundRect(rect, r, r, fillPaint);
            if (selected[i]) {
                float in = Math.max(2f, 0.04f * scale);
                rect.inset(-in, -in);
                canvas.drawRoundRect(rect, r + in, r + in, outlinePaint);
                rect.inset(in, in);
            }
            String label = (i < labels.length) ? labels[i] : null;
            if (label != null && !label.isEmpty()) {
                float keyW = keyRight[i] - keyLeft[i];
                float textSize = (label.length() == 1 ? 0.46f : 0.28f) * scale;
                labelPaint.setTextSize(textSize);
                float maxW = keyW * scale * 0.84f;
                if (labelPaint.measureText(label) > maxW) {
                    labelPaint.setTextSize(textSize * maxW / labelPaint.measureText(label));
                }
                labelPaintFor(i);
                float cx = (rect.left + rect.right) / 2f;
                float cy = (rect.top + rect.bottom) / 2f
                        - (labelPaint.ascent() + labelPaint.descent()) / 2f;
                canvas.drawText(label, cx, cy, labelPaint);
            }
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() != MotionEvent.ACTION_DOWN || leds == null || leds.isEmpty()) {
            return super.onTouchEvent(event);
        }
        float wx = (event.getX() - offX) / scale;
        float wy = (event.getY() - offY) / scale;
        int best = -1;
        float bestDist = Float.MAX_VALUE;
        for (int i = 0; i < leds.size(); i++) {
            if (wx < keyLeft[i] || wx > keyRight[i] || wy < keyTop[i] || wy > keyBottom[i]) {
                continue;
            }
            float cx = (keyLeft[i] + keyRight[i]) / 2f;
            float cy = (keyTop[i] + keyBottom[i]) / 2f;
            float d = (wx - cx) * (wx - cx) + (wy - cy) * (wy - cy);
            if (d < bestDist) {
                bestDist = d;
                best = i;
            }
        }
        if (best >= 0) {
            if (pickMode) {
                if (pickListener != null) {
                    pickListener.onLedPicked(best);
                }
                return true;
            }
            selected[best] = !selected[best];
            invalidate();
            if (selectionListener != null) {
                selectionListener.onSelectionChanged(getSelectedCount());
            }
            return true;
        }
        return super.onTouchEvent(event);
    }
}
