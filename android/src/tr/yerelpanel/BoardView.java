package tr.yerelpanel;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;

/**
 * Positions widget views by grid cell. Landscape uses the saved 12 × 6 grid as is. Portrait reflows the
 * same widgets in reading order onto a 6-column grid that keeps each widget's height and grows downwards.
 */
final class BoardView extends ViewGroup {
    static final class Cell {
        int column, row, width, height;
        Cell(int column, int row, int width, int height) {
            this.column = column;
            this.row = row;
            this.width = width;
            this.height = height;
        }
    }

    private final int gap;
    private final ArrayList<Cell> cells = new ArrayList<>();
    private int columns = Board.COLUMNS, rows = Board.ROWS;
    private int viewportHeight;

    BoardView(Context context, int gap) {
        super(context);
        this.gap = gap;
        setClipToPadding(false);
    }

    void setViewportHeight(int height) {
        if (viewportHeight != height) {
            viewportHeight = height;
            requestLayout();
        }
    }

    /** Adds the widgets of a page; portrait reflows them. Views must be added in the order of board.ordered(). */
    void place(Board board, boolean portrait, ArrayList<View> views) {
        removeAllViews();
        cells.clear();
        ArrayList<Board.Widget> widgets = board.ordered();
        if (!portrait) {
            columns = Board.COLUMNS;
            rows = Board.ROWS;
            for (Board.Widget w : widgets) cells.add(new Cell(w.column, w.row, w.width, w.height));
        } else {
            columns = 6;
            int[] skyline = new int[columns];
            int bottom = 0;
            for (Board.Widget w : widgets) {
                int width = Math.min(columns, Math.max(Math.min(w.kind.minWidth, columns), (w.width + 1) / 2));
                if (w.width >= 6) width = columns;
                int bestColumn = 0, bestRow = Integer.MAX_VALUE;
                for (int c = 0; c + width <= columns; c++) {
                    int top = 0;
                    for (int k = c; k < c + width; k++) top = Math.max(top, skyline[k]);
                    if (top < bestRow) {
                        bestRow = top;
                        bestColumn = c;
                    }
                }
                for (int k = bestColumn; k < bestColumn + width; k++) skyline[k] = bestRow + w.height;
                bottom = Math.max(bottom, bestRow + w.height);
                cells.add(new Cell(bestColumn, bestRow, width, w.height));
            }
            rows = Math.max(12, bottom);
        }
        for (View view : views) addView(view);
    }

    private int cellWidth(int width) {
        return (width - getPaddingLeft() - getPaddingRight() - gap * (columns - 1)) / columns;
    }

    private int cellHeight() {
        int visibleRows = columns == Board.COLUMNS ? Board.ROWS : 12;
        int height = viewportHeight - getPaddingTop() - getPaddingBottom() - gap * (visibleRows - 1);
        return Math.max(1, height / visibleRows);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec);
        if (viewportHeight == 0) viewportHeight = MeasureSpec.getSize(heightSpec);
        int cw = cellWidth(width), ch = cellHeight();
        for (int i = 0; i < getChildCount() && i < cells.size(); i++) {
            Cell cell = cells.get(i);
            getChildAt(i).measure(
                    MeasureSpec.makeMeasureSpec(cw * cell.width + gap * (cell.width - 1), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(ch * cell.height + gap * (cell.height - 1), MeasureSpec.EXACTLY));
        }
        int height = getPaddingTop() + getPaddingBottom() + ch * rows + gap * (rows - 1);
        setMeasuredDimension(width, Math.max(height, columns == Board.COLUMNS ? viewportHeight : 0));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int cw = cellWidth(r - l), ch = cellHeight();
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        for (int i = 0; i < getChildCount() && i < cells.size(); i++) {
            Cell cell = cells.get(i);
            View child = getChildAt(i);
            int x = getPaddingLeft() + cell.column * (cw + gap);
            if (rtl) x = r - l - x - child.getMeasuredWidth();
            int y = getPaddingTop() + cell.row * (ch + gap);
            child.layout(x, y, x + child.getMeasuredWidth(), y + child.getMeasuredHeight());
        }
    }
}
