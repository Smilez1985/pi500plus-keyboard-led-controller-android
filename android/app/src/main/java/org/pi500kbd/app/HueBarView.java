package org.pi500kbd.app;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/** Horizontal rainbow hue bar (0..360 degrees) with a draggable marker. */
public class HueBarView extends View {

    public interface OnHueChangedListener {
        void onHueChanged(float hueDeg, boolean finished);
    }

    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint markerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint markerDarkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float hue = 0f;
    private OnHueChangedListener listener;

    public HueBarView(Context context) {
        super(context);
        init();
    }

    public HueBarView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public HueBarView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        markerPaint.setStyle(Paint.Style.STROKE);
        markerPaint.setColor(Color.WHITE);
        markerPaint.setStrokeWidth(3f);
        markerDarkPaint.setStyle(Paint.Style.STROKE);
        markerDarkPaint.setColor(0x99000000);
        markerDarkPaint.setStrokeWidth(6f);
    }

    public void setListener(OnHueChangedListener l) {
        this.listener = l;
    }

    public void setHue(float hueDeg) {
        this.hue = ((hueDeg % 360f) + 360f) % 360f;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth();
        float h = getHeight();
        int[] colors = new int[7];
        for (int i = 0; i <= 6; i++) {
            colors[i] = Color.HSVToColor(new float[]{i * 60f % 360f, 1f, 1f});
        }
        barPaint.setShader(new LinearGradient(0, 0, w, 0, colors, null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, barPaint);
        float cx = hue / 360f * w;
        canvas.drawLine(cx, 0, cx, h, markerDarkPaint);
        canvas.drawLine(cx, 0, cx, h, markerPaint);
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int action = event.getAction();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE
                || action == MotionEvent.ACTION_UP) {
            float w = Math.max(1f, getWidth());
            float x = Math.min(w, Math.max(0f, event.getX()));
            hue = x / w * 359.9f;
            invalidate();
            if (listener != null) {
                listener.onHueChanged(hue, action == MotionEvent.ACTION_UP);
            }
            return true;
        }
        return super.onTouchEvent(event);
    }
}
