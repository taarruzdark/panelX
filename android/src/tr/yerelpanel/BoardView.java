package tr.yerelpanel;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import java.util.ArrayList;

/**
 * Positions widget views by grid cell. Landscape uses the saved 12 × 6 grid as is. Portrait reflows the
 * same widgets first-fit onto a 6-column grid, keeping widths and heights, then stretches them into the gaps.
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
            ArrayList<boolean[]> taken = new ArrayList<>();
            int bottom = 0;
            for (Board.Widget w : widgets) {
                // Keep the landscape width where it fits, so a 2-wide gauge stays 2 wide and a clock stays 4.
                int width = w.width >= columns ? columns : Math.max(Math.min(w.kind.minWidth, columns), w.width);
                Cell cell = firstFree(taken, width, w.height);
                mark(taken, cell, true);
                cells.add(cell);
                bottom = Math.max(bottom, cell.row + cell.height);
            }
            // Close the gaps first-fit leaves: widen into empty columns, then grow into empty rows below.
            for (Cell cell : cells) {
                mark(taken, cell, false);
                while (cell.column + cell.width < columns && free(taken, cell.column + cell.width, cell.row, 1, cell.height)) {
                    cell.width++;
                }
                mark(taken, cell, true);
            }
            for (Cell cell : cells) {
                mark(taken, cell, false);
                while (cell.row + cell.height < bottom && free(taken, cell.column, cell.row + cell.height, cell.width, 1)) {
                    cell.height++;
                }
                mark(taken, cell, true);
            }
            rows = Math.max(12, bottom);
        }
        for (View view : views) addView(view);
    }

    private boolean free(ArrayList<boolean[]> taken, int column, int row, int width, int height) {
        for (int r = row; r < row + height; r++) {
            if (r >= taken.size()) continue;
            for (int c = column; c < column + width; c++) if (taken.get(r)[c]) return false;
        }
        return true;
    }

    private void mark(ArrayList<boolean[]> taken, Cell cell, boolean value) {
        while (taken.size() < cell.row + cell.height) taken.add(new boolean[columns]);
        for (int r = cell.row; r < cell.row + cell.height; r++) {
            for (int c = cell.column; c < cell.column + cell.width; c++) taken.get(r)[c] = value;
        }
    }

    private Cell firstFree(ArrayList<boolean[]> taken, int width, int height) {
        for (int row = 0; ; row++) {
            for (int column = 0; column + width <= columns; column++) {
                if (free(taken, column, row, width, height)) return new Cell(column, row, width, height);
            }
        }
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
