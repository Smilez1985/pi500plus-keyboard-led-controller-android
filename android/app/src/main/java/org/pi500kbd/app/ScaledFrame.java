package org.pi500kbd.app;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

/**
 * 8.1b: content frame of the single-column Light layout.
 *
 * The content is laid out in a design width of 480 dp and scaled down uniformly when the
 * window is narrower — down to MIN_SCALE (0.875), below that not further: the content
 * keeps reflowing to the available width instead (text stays readable). Used inside the
 * vertical ScrollView, so too-short windows scroll.
 *
 * Width only: a flat window does not shrink the text; it scrolls.
 */
public class ScaledFrame extends ViewGroup {

    private static final float DESIGN_WIDTH_DP = 480f;
    /** 0.875: at 480 dp the smallest target (a key, 27.8 px) is still 24 px (WCAG 2.5.8). */
    private static final float MIN_SCALE = 0.875f;

    private float scale = 1f;
    private final int designWidth;

    public ScaledFrame(Context context) {
        super(context);
        designWidth = Math.round(DESIGN_WIDTH_DP * context.getResources().getDisplayMetrics().density);
    }

    public ScaledFrame(Context context, AttributeSet attrs) {
        super(context, attrs);
        designWidth = Math.round(DESIGN_WIDTH_DP * context.getResources().getDisplayMetrics().density);
    }

    public ScaledFrame(Context context, AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        designWidth = Math.round(DESIGN_WIDTH_DP * context.getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int widthMode = MeasureSpec.getMode(widthMeasureSpec);
        int width = MeasureSpec.getSize(widthMeasureSpec);
        if (widthMode == MeasureSpec.UNSPECIFIED || width <= 0) {
            width = designWidth;
        }
        float s = widthMode == MeasureSpec.UNSPECIFIED
                ? 1f : Math.max(MIN_SCALE, Math.min(1f, (float) width / designWidth));
        int heightMode = MeasureSpec.getMode(heightMeasureSpec);
        int heightSize = MeasureSpec.getSize(heightMeasureSpec);
        if (getChildCount() == 0) {
            scale = 1f;
            setMeasuredDimension(width, heightMode == MeasureSpec.EXACTLY ? heightSize : 0);
            return;
        }
        View child = getChildAt(0);
        int childWidth = Math.round(width / s);
        child.measure(MeasureSpec.makeMeasureSpec(childWidth, MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        scale = s;
        int height = Math.round(child.getMeasuredHeight() * s);
        if (heightMode == MeasureSpec.EXACTLY) {
            height = Math.max(height, heightSize);
        }
        setMeasuredDimension(width, height);
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            child.setPivotX(0f);
            child.setPivotY(0f);
            child.setScaleX(scale);
            child.setScaleY(scale);
            child.layout(0, 0, child.getMeasuredWidth(), child.getMeasuredHeight());
        }
    }
}
