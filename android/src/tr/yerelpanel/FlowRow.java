package tr.yerelpanel;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;

/** Lays children out left to right and starts a new line when the next child does not fit. */
final class FlowRow extends ViewGroup {
    private final int gap;

    FlowRow(Context context, int gap) {
        super(context);
        this.gap = gap;
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int available = MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight();
        boolean bounded = MeasureSpec.getMode(widthSpec) != MeasureSpec.UNSPECIFIED;
        int x = 0, lineHeight = 0, height = 0, widest = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            LayoutParams params = child.getLayoutParams();
            child.measure(getChildMeasureSpec(widthSpec, getPaddingLeft() + getPaddingRight(), params.width),
                    getChildMeasureSpec(heightSpec, getPaddingTop() + getPaddingBottom(), params.height));
            int width = Math.min(child.getMeasuredWidth(), bounded ? available : Integer.MAX_VALUE);
            if (x > 0 && bounded && x + gap + width > available) {
                height += lineHeight + gap;
                x = 0;
                lineHeight = 0;
            }
            x += (x > 0 ? gap : 0) + width;
            widest = Math.max(widest, x);
            lineHeight = Math.max(lineHeight, child.getMeasuredHeight());
        }
        height += lineHeight + getPaddingTop() + getPaddingBottom();
        int width = bounded ? MeasureSpec.getSize(widthSpec) : widest + getPaddingLeft() + getPaddingRight();
        setMeasuredDimension(width, resolveSize(height, heightSpec));
    }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        int available = right - left - getPaddingLeft() - getPaddingRight();
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        int x = 0, y = getPaddingTop(), lineHeight = 0;
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            if (child.getVisibility() == GONE) continue;
            int width = Math.min(child.getMeasuredWidth(), available);
            if (x > 0 && x + gap + width > available) {
                y += lineHeight + gap;
                x = 0;
                lineHeight = 0;
            }
            if (x > 0) x += gap;
            int start = rtl ? right - left - getPaddingRight() - x - width : getPaddingLeft() + x;
            child.layout(start, y, start + width, y + child.getMeasuredHeight());
            x += width;
            lineHeight = Math.max(lineHeight, child.getMeasuredHeight());
        }
    }
}
