package tr.yerelpanel;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.Locale;

final class WorkspaceStyle {
    static final int CANVAS = Color.rgb(9, 10, 14);
    static final int SURFACE = Color.rgb(20, 23, 30);
    static final int LAYER = Color.rgb(30, 34, 43);
    static final int STROKE = 0x1fffffff;
    static final int INK = Color.rgb(240, 243, 248);
    static final int MUTED = Color.rgb(152, 163, 179);
    static final int ACCENT = Color.rgb(245, 200, 120);
    static final int SELECTED = Color.rgb(54, 44, 30);
    static final int TEAL = 0xff2dd4bf, LIME = 0xff8bd334, VIOLET = 0xffa78bfa, ORANGE = 0xfffb923c;
    static final int BLUE = 0xff60a5fa, PINK = 0xfff472b6, RED = 0xfff87171, SKY = 0xff38bdf8;
    static final int[] KEYS = {TEAL, VIOLET, ORANGE, BLUE, LIME, PINK, ACCENT, SKY, RED};
    static final Locale TURKISH = Locale.forLanguageTag("tr");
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
        view.setText(L.t(value));
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTypeface(Typeface.create(emphasized ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        view.setLineSpacing(dp(2), 1f);
        return view;
    }

    /** Widget caption in PhoneBox style: small, bold, letter-spaced capitals in the widget's colour. */
    TextView caption(String value, int color) {
        TextView view = text(L.upper(L.t(value)), 13, color, false);
        view.setTypeface(Charts.BOLD);
        view.setLetterSpacing(0.12f);
        view.setSingleLine(true);
        view.setEllipsize(android.text.TextUtils.TruncateAt.END);
        return view;
    }

    GradientDrawable shape(int fill, int border, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(radius));
        if (border != Color.TRANSPARENT) shape.setStroke(dp(1), border);
        return shape;
    }

    /** Glassy widget surface: a soft vertical gradient with a hairline edge. */
    Drawable tile(int tint) {
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{blend(0xff1b1f28, tint, 0.07f), 0xff12151b});
        shape.setCornerRadius(dp(22));
        shape.setStroke(dp(1), 0x1affffff);
        return shape;
    }

    static int blend(int base, int tint, float amount) {
        int r = Math.round(Color.red(base) * (1 - amount) + Color.red(tint) * amount);
        int g = Math.round(Color.green(base) * (1 - amount) + Color.green(tint) * amount);
        int b = Math.round(Color.blue(base) * (1 - amount) + Color.blue(tint) * amount);
        return Color.rgb(r, g, b);
    }

    Button button(String value, boolean primary) {
        Button button = new Button(context);
        button.setText(L.t(value));
        button.setAllCaps(false);
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setMinHeight(dp(44));
        button.setMinimumHeight(dp(44));
        button.setPadding(dp(16), dp(8), dp(16), dp(8));
        button.setGravity(Gravity.CENTER);
        button.setTextSize(15);
        button.setStateListAnimator(null);
        button.setTextColor(ColorStateList.valueOf(primary ? CANVAS : INK));
        setButtonBackground(button, primary ? ACCENT : LAYER, primary ? Color.TRANSPARENT : STROKE);
        return button;
    }

    /** Rounded key tinted with a colour, like the coloured launcher keys of a stream deck. */
    Button key(String value, int color) {
        Button button = button(value, false);
        button.setTextColor(INK);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(Charts.alpha(color, 70)),
                shapeWithEdge(blend(0xff171a21, color, 0.16f), Charts.alpha(color, 150), 18), null));
        return button;
    }

    /** Full-round pill, filled or outlined. */
    Button pill(String value, boolean filled) {
        Button button = button(value, filled);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),
                shapeWithEdge(filled ? ACCENT : 0x14ffffff, filled ? Color.TRANSPARENT : 0x22ffffff, 999), null));
        return button;
    }

    private GradientDrawable shapeWithEdge(int fill, int border, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(radius >= 999 ? 9999 : dp(radius));
        if (border != Color.TRANSPARENT) shape.setStroke(dp(1), border);
        return shape;
    }

    /** Places a fixed-size, tinted icon before the label so vector artwork size never affects the layout. */
    void setIcon(Button button, int resource, int sizeDp, int tint) {
        Drawable icon = context.getDrawable(resource);
        if (icon == null) return;
        icon = icon.mutate();
        icon.setBounds(0, 0, dp(sizeDp), dp(sizeDp));
        icon.setTint(tint);
        button.setCompoundDrawablesRelative(icon, null, null, null);
        button.setCompoundDrawablePadding(dp(10));
    }

    void setButtonBackground(Button button, int fill, int border) {
        button.setBackgroundTintList(null);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33ffffff),
                shape(fill, border, 12), null));
    }

    EditText input(String hint) {
        EditText input = new EditText(context);
        input.setHint(L.t(hint));
        input.setHintTextColor(MUTED);
        input.setTextColor(INK);
        input.setSingleLine(true);
        input.setPadding(dp(14), dp(10), dp(14), dp(10));
        input.setBackground(shape(0x0dffffff, STROKE, 12));
        input.setMinimumHeight(dp(48));
        return input;
    }
}
