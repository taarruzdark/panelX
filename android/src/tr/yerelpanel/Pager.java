package tr.yerelpanel;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.widget.OverScroller;
import java.util.function.IntConsumer;

/** Full-screen horizontal pages that follow the finger and snap, like a launcher. */
final class Pager extends ViewGroup {
    private final OverScroller scroller;
    private final int slop, minimumFling;
    private VelocityTracker tracker;
    private float downX, downY, lastX;
    private boolean dragging;
    private int current;
    private IntConsumer listener;

    Pager(Context context) {
        super(context);
        scroller = new OverScroller(context);
        ViewConfiguration configuration = ViewConfiguration.get(context);
        slop = configuration.getScaledTouchSlop();
        minimumFling = configuration.getScaledMinimumFlingVelocity() * 4;
    }

    void setOnPageChanged(IntConsumer listener) { this.listener = listener; }
    int current() { return current; }

    void show(int page, boolean animate) {
        int target = Math.max(0, Math.min(getChildCount() - 1, page));
        int destination = target * getWidth();
        if (animate && getWidth() > 0) {
            scroller.startScroll(getScrollX(), 0, destination - getScrollX(), 0, 280);
            postInvalidateOnAnimation();
        } else {
            scroller.forceFinished(true);
            scrollTo(destination, 0);
        }
        if (target != current) {
            current = target;
            if (listener != null) listener.accept(target);
        }
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec), height = MeasureSpec.getSize(heightSpec);
        for (int i = 0; i < getChildCount(); i++) {
            getChildAt(i).measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(height, MeasureSpec.EXACTLY));
        }
        setMeasuredDimension(width, height);
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int width = r - l;
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).layout(i * width, 0, (i + 1) * width, b - t);
        if (changed && scroller.isFinished()) scrollTo(current * width, 0);
    }

    @Override public boolean onInterceptTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = lastX = event.getX();
                downY = event.getY();
                dragging = !scroller.isFinished();
                if (dragging) scroller.forceFinished(true);
                track(event);
                break;
            case MotionEvent.ACTION_MOVE:
                float dx = Math.abs(event.getX() - downX), dy = Math.abs(event.getY() - downY);
                if (dx > slop && dx > dy * 1.4f && getChildCount() > 1) {
                    dragging = true;
                    lastX = event.getX();
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                track(event);
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (!dragging) recycle();
                break;
        }
        return dragging;
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        track(event);
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!dragging && Math.abs(event.getX() - downX) > slop) dragging = true;
                if (dragging) {
                    float delta = lastX - event.getX();
                    int max = (getChildCount() - 1) * getWidth();
                    float next = getScrollX() + delta;
                    if (next < 0 || next > max) delta /= 3f;
                    scrollBy(Math.round(delta), 0);
                }
                lastX = event.getX();
                return true;
            case MotionEvent.ACTION_UP:
                int target = current;
                if (tracker != null) {
                    tracker.computeCurrentVelocity(1000);
                    float velocity = tracker.getXVelocity();
                    if (velocity < -minimumFling) target = current + 1;
                    else if (velocity > minimumFling) target = current - 1;
                    else target = Math.round(getScrollX() / (float) Math.max(1, getWidth()));
                }
                dragging = false;
                recycle();
                show(target, true);
                return true;
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                recycle();
                show(current, true);
                return true;
        }
        return true;
    }

    private void track(MotionEvent event) {
        if (tracker == null) tracker = VelocityTracker.obtain();
        tracker.addMovement(event);
    }

    private void recycle() {
        if (tracker != null) {
            tracker.recycle();
            tracker = null;
        }
    }

    @Override public void computeScroll() {
        if (scroller.computeScrollOffset()) {
            scrollTo(scroller.getCurrX(), 0);
            postInvalidateOnAnimation();
        }
    }

    /** Page indicator: a pill for the current page, dots for the others. */
    static final class Dots extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF shape = new RectF();
        private int count, selected;

        Dots(Context context) {
            super(context);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void set(int count, int selected) {
            this.count = count;
            this.selected = selected;
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            if (count < 2) return;
            float density = getResources().getDisplayMetrics().density;
            float dot = 7 * density, pill = 22 * density, space = 9 * density;
            float total = (count - 1) * (dot + space) + pill;
            float x = (getWidth() - total) / 2f, y = getHeight() / 2f;
            for (int i = 0; i < count; i++) {
                float width = i == selected ? pill : dot;
                paint.setColor(i == selected ? 0xffe8ecf3 : 0x55e8ecf3);
                shape.set(x, y - dot / 2, x + width, y + dot / 2);
                canvas.drawRoundRect(shape, dot / 2, dot / 2, paint);
                x += width + space;
            }
        }
    }
}
