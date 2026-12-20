package org.pi500kbd.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/**
 * "Paint"-style saturation/value field: x = saturation, y = value (top bright, bottom black)
 * for a fixed hue (set from the hue bar).
 */
public class ColorPickerView extends View {

    public interface OnColorChangedListener {
        void onColorChanged(int hue255, int sat255, int val255, boolean finished);
    }

    private final Paint satPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringDarkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private float hue = 0f;       // 0..360
    private float sat = 1f;       // 0..1
    private float val = 1f;       // 0..1
    private OnColorChangedListener listener;

    public ColorPickerView(Context context) {
        super(context);
        init();
    }

    public ColorPickerView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public ColorPickerView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setColor(Color.WHITE);
        ringPaint.setStrokeWidth(3f);
        ringDarkPaint.setStyle(Paint.Style.STROKE);
        ringDarkPaint.setColor(0x99000000);
        ringDarkPaint.setStrokeWidth(5f);
    }

    public void setListener(OnColorChangedListener l) {
        this.listener = l;
    }

    public void setHue(float hueDeg) {
        this.hue = ((hueDeg % 360f) + 360f) % 360f;
        invalidate();
    }

    public void setHsv(int hue255, int sat255, int val255) {
        this.hue = hue255 * 360f / 255f;
        this.sat = sat255 / 255f;
        this.val = val255 / 255f;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        rect.set(0, 0, w, h);
        int pure = Color.HSVToColor(new float[]{hue, 1f, 1f});
        satPaint.setShader(new LinearGradient(0, 0, w, 0, Color.WHITE, pure, Shader.TileMode.CLAMP));
        canvas.drawRect(rect, satPaint);
        valPaint.setShader(new LinearGradient(0, 0, 0, h, Color.TRANSPARENT, Color.BLACK, Shader.TileMode.CLAMP));
        canvas.drawRect(rect, valPaint);
        float cx = sat * w;
        float cy = (1f - val) * h;
        canvas.drawCircle(cx, cy, 11f, ringDarkPaint);
        canvas.drawCircle(cx, cy, 11f, ringPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getAction();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE
                || action == MotionEvent.ACTION_UP) {
            float w = Math.max(1f, getWidth());
            float h = Math.max(1f, getHeight());
            sat = Math.min(1f, Math.max(0f, event.getX() / w));
            val = Math.min(1f, Math.max(0f, 1f - event.getY() / h));
            invalidate();
            if (listener != null) {
                listener.onColorChanged(Math.round(hue * 255f / 360f),
                        Math.round(sat * 255f), Math.round(val * 255f),
                        action == MotionEvent.ACTION_UP);
            }
            return true;
        }
        return super.onTouchEvent(event);
    }
}
