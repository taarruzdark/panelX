package tr.yerelpanel;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

final class WorkspaceStyle {
    static final int CANVAS = Color.rgb(13, 17, 23);
    static final int SURFACE = Color.rgb(22, 29, 39);
    static final int LAYER = Color.rgb(28, 38, 51);
    static final int STROKE = Color.rgb(49, 63, 81);
    static final int INK = Color.rgb(240, 244, 250);
    static final int MUTED = Color.rgb(164, 178, 196);
    static final int ACCENT = Color.rgb(245, 200, 120);
    static final int SELECTED = Color.rgb(54, 44, 30);
    private final Context context;

    WorkspaceStyle(Context context) { this.context = context; }
    int dp(int size) { return Math.round(size * context.getResources().getDisplayMetrics().density); }

    LinearLayout column() {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    TextView text(String value, int size, int color, boolean emphasized) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.create(emphasized ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        view.setLineSpacing(dp(2), 1f);
        return view;
    }

    GradientDrawable shape(int fill, int border, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(radius));
        if (border != Color.TRANSPARENT) shape.setStroke(dp(1), border);
        return shape;
    }

    Button button(String value, boolean primary) {
        Button button = new Button(context);
        button.setText(value);
        button.setAllCaps(false);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setMinHeight(dp(44));
        button.setMinimumHeight(dp(44));
        button.setPadding(dp(12), dp(8), dp(12), dp(8));
        button.setGravity(Gravity.CENTER);
        button.setTextSize(14);
        button.setTextColor(ColorStateList.valueOf(primary ? CANVAS : INK));
        setButtonBackground(button, primary ? ACCENT : LAYER, primary ? Color.TRANSPARENT : STROKE);
        return button;
    }

    void setButtonBackground(Button button, int fill, int border) {
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),
                shape(fill, border, 10), null));
    }

    LinearLayout card(String title) {
        LinearLayout card = column();
        card.setPadding(dp(16), dp(14), dp(16), dp(14));
        card.setBackground(shape(SURFACE, STROKE, 14));
        TextView label = text(title, 19, INK, true);
        label.setPadding(0, 0, 0, dp(10));
        card.addView(label);
        return card;
    }

    EditText input(String hint) {
        EditText input = new EditText(context);
        input.setHint(hint);
        input.setHintTextColor(MUTED);
        input.setTextColor(INK);
        input.setSingleLine(true);
        input.setPadding(dp(12), dp(10), dp(12), dp(10));
        input.setBackground(shape(CANVAS, STROKE, 8));
        input.setMinimumHeight(dp(48));
        return input;
    }
}
