package tr.yerelpanel;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import java.util.ArrayList;
import java.util.Calendar;

/** Canvas-drawn widget content that scales with whatever cell size the grid gives it. */
final class Charts {
    private Charts() {}

    static final Typeface THIN = Typeface.create("sans-serif-thin", Typeface.NORMAL);
    static final Typeface LIGHT = Typeface.create("sans-serif-light", Typeface.NORMAL);
    static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);
    static final Typeface BOLD = Typeface.create("sans-serif", Typeface.BOLD);

    static int alpha(int color, int alpha) { return (color & 0x00ffffff) | (alpha << 24); }

    /** Ring gauge: value in the middle, coloured caption and detail underneath. */
    static final class Gauge extends View {
        private final Paint track = new Paint(Paint.ANTI_ALIAS_FLAG), arc = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF bounds = new RectF();
        private final int color;
        private final String caption;
        private float fraction = -1;
        private String value = "—", unit = "", detail = "";

        Gauge(Context context, String caption, int color) {
            super(context);
            this.caption = caption;
            this.color = color;
            track.setStyle(Paint.Style.STROKE);
            track.setColor(0x1affffff);
            arc.setStyle(Paint.Style.STROKE);
            arc.setStrokeCap(Paint.Cap.ROUND);
            arc.setColor(color);
            text.setTextAlign(Paint.Align.CENTER);
        }

        void set(float fraction, String value, String unit, String detail) {
            this.fraction = fraction;
            this.value = value;
            this.unit = unit;
            this.detail = detail;
            setContentDescription(L.t(caption) + " " + value + unit + (detail.isEmpty() ? "" : ", " + detail));
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            float labelSize = Math.min(Math.min(h * 0.075f, w * 0.1f), 17 * getResources().getDisplayMetrics().scaledDensity);
            float captionSpace = labelSize * 3.4f;
            float size = Math.max(10, Math.min(w * 0.8f, h - captionSpace));
            float stroke = Math.max(4, size * 0.085f);
            float top = Math.max(0, (h - size - captionSpace) / 2f);
            float cx = w / 2f, cy = top + size / 2f;
            bounds.set(cx - size / 2 + stroke / 2, cy - size / 2 + stroke / 2,
                    cx + size / 2 - stroke / 2, cy + size / 2 - stroke / 2);
            track.setStrokeWidth(stroke);
            arc.setStrokeWidth(stroke);
            canvas.drawArc(bounds, 0, 360, false, track);
            if (fraction >= 0) {
                arc.setShadowLayer(stroke * 0.9f, 0, 0, alpha(color, 110));
                canvas.drawArc(bounds, -90, 360 * Math.max(0.005f, Math.min(1, fraction)), false, arc);
            }
            text.setColor(0xfff3f5f9);
            text.setTypeface(MEDIUM);
            text.setTextSize(size * 0.25f);
            float valueWidth = text.measureText(value);
            text.setTextSize(size * 0.11f);
            float unitWidth = unit.isEmpty() ? 0 : text.measureText(unit) + size * 0.02f;
            float start = cx - (valueWidth + unitWidth) / 2f;
            text.setTextAlign(Paint.Align.LEFT);
            text.setTextSize(size * 0.25f);
            float baseline = cy + size * 0.09f;
            canvas.drawText(value, start, baseline, text);
            if (!unit.isEmpty()) {
                text.setTextSize(size * 0.11f);
                text.setColor(0xffaab4c3);
                canvas.drawText(unit, start + valueWidth + size * 0.02f, baseline, text);
            }
            text.setTextAlign(Paint.Align.CENTER);
            text.setTypeface(BOLD);
            text.setLetterSpacing(0.12f);
            text.setTextSize(labelSize);
            text.setColor(color);
            float captionY = cy + size / 2 + labelSize * 1.7f;
            canvas.drawText(L.upper(L.t(caption)), cx, captionY, text);
            text.setLetterSpacing(0);
            text.setTypeface(Typeface.DEFAULT);
            text.setColor(0xff98a3b3);
            text.setTextSize(labelSize * 0.95f);
            canvas.drawText(ellipsize(detail, w * 0.92f), cx, captionY + labelSize * 1.45f, text);
        }

        private String ellipsize(String value, float width) {
            if (text.measureText(value) <= width) return value;
            int end = value.length();
            while (end > 1 && text.measureText(value, 0, end) + text.measureText("…") > width) end--;
            return value.substring(0, end) + "…";
        }
    }

    /** Area line chart for one or more series that share a scale. */
    static final class Spark extends View {
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint grid = new Paint();
        private final ArrayList<float[]> series = new ArrayList<>();
        private final ArrayList<Integer> colors = new ArrayList<>();
        private float ceiling = -1;

        Spark(Context context) {
            super(context);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeJoin(Paint.Join.ROUND);
            grid.setColor(0x0fffffff);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        /** Fixed top of the scale, such as 100 for percentages; negative scales to the data. */
        void setCeiling(float ceiling) { this.ceiling = ceiling; }

        void set(int index, float[] values, int color) {
            while (series.size() <= index) {
                series.add(new float[0]);
                colors.add(color);
            }
            series.set(index, values);
            colors.set(index, color);
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            for (int i = 1; i < 4; i++) canvas.drawLine(0, h * i / 4f, w, h * i / 4f, grid);
            float top = ceiling;
            if (top <= 0) {
                top = 1;
                for (float[] values : series) for (float v : values) top = Math.max(top, v * 1.15f);
            }
            line.setStrokeWidth(Math.max(2, getResources().getDisplayMetrics().density * 2));
            for (int s = 0; s < series.size(); s++) {
                float[] values = series.get(s);
                if (values.length < 2) continue;
                Path path = new Path();
                float step = w / (values.length - 1);
                for (int i = 0; i < values.length; i++) {
                    float x = i * step, y = h - 2 - (h - 4) * Math.min(1, values[i] / top);
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                int color = colors.get(s);
                line.setColor(color);
                Path area = new Path(path);
                area.lineTo(w, h);
                area.lineTo(0, h);
                area.close();
                fill.setShader(new LinearGradient(0, 0, 0, h, alpha(color, 90), alpha(color, 0), Shader.TileMode.CLAMP));
                canvas.drawPath(area, fill);
                canvas.drawPath(path, line);
            }
        }
    }

    /** Horizontal usage bars with a label and value above each bar. */
    static final class Bars extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF shape = new RectF();
        private String[] labels = {}, values = {}, notes = {};
        private float[] fractions = {};
        private int[] colors = {};

        Bars(Context context) { super(context); }

        /** Optional small line under each bar, such as when a limit resets. */
        void setNotes(String[] notes) {
            this.notes = notes == null ? new String[0] : notes;
            invalidate();
        }

        void set(String[] labels, String[] values, float[] fractions, int[] colors) {
            this.labels = labels;
            this.values = values;
            this.fractions = fractions;
            this.colors = colors;
            StringBuilder description = new StringBuilder();
            for (int i = 0; i < labels.length; i++) description.append(L.t(labels[i])).append(' ').append(values[i]).append(". ");
            setContentDescription(description);
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            if (labels.length == 0) return;
            float w = getWidth(), h = getHeight();
            boolean withNotes = notes.length == labels.length;
            float slot = h / labels.length;
            float textSize = Math.min(slot * (withNotes ? 0.26f : 0.32f), 17 * getResources().getDisplayMetrics().scaledDensity);
            float bar = Math.max(4, Math.min(slot * 0.16f, textSize * 0.55f));
            for (int i = 0; i < labels.length; i++) {
                float y = slot * i + slot * (withNotes ? 0.38f : 0.5f);
                paint.setTextSize(textSize);
                paint.setTextAlign(Paint.Align.RIGHT);
                paint.setColor(0xfff0f3f8);
                canvas.drawText(values[i], w, y, paint);
                float room = w - paint.measureText(values[i]) - textSize;
                paint.setTextAlign(Paint.Align.LEFT);
                paint.setColor(0xffd5dbe4);
                String label = L.t(labels[i]);
                if (paint.measureText(label) > room) {
                    int keep = label.length();
                    while (keep > 1 && paint.measureText(label, 0, keep) + paint.measureText("…") > room) keep--;
                    label = label.substring(0, keep) + "…";
                }
                canvas.drawText(label, 0, y, paint);
                float top = y + textSize * 0.45f;
                shape.set(0, top, w, top + bar);
                paint.setColor(0x1affffff);
                canvas.drawRoundRect(shape, bar / 2, bar / 2, paint);
                shape.right = Math.max(bar, w * Math.max(0, Math.min(1, fractions[i])));
                paint.setColor(colors[i % colors.length]);
                canvas.drawRoundRect(shape, bar / 2, bar / 2, paint);
                if (withNotes && notes[i] != null && !notes[i].isEmpty()) {
                    paint.setTextSize(textSize * 0.78f);
                    paint.setColor(0xff98a3b3);
                    canvas.drawText(notes[i], 0, top + bar + textSize * 1.05f, paint);
                }
            }
        }
    }

    /** Classic clock face with a sweeping second hand. */
    /** Analog clock: soft face, numerals at the quarters, tapered hands with a light shadow, a day-and-date window. */
    static final class Analog extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Path path = new android.graphics.Path();
        private final Runnable tick = this::invalidate;

        Analog(Context context) { super(context); }

        @Override protected void onDraw(Canvas canvas) {
            float cx = getWidth() / 2f, cy = getHeight() / 2f, r = Math.min(cx, cy) * 0.94f;
            paint.setShadowLayer(0, 0, 0, 0);
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new android.graphics.RadialGradient(cx, cy - r * 0.3f, r * 1.3f, 0x1cffffff, 0x06ffffff,
                    android.graphics.Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, r, paint);
            paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(r * 0.012f);
            paint.setColor(0x26ffffff);
            canvas.drawCircle(cx, cy, r, paint);
            paint.setStrokeCap(Paint.Cap.ROUND);
            for (int i = 0; i < 60; i++) {
                boolean hour = i % 5 == 0;
                if (hour && i % 15 == 0) continue;  // numerals stand there
                paint.setColor(hour ? 0xffe8ecf3 : 0x40e8ecf3);
                paint.setStrokeWidth(r * (hour ? 0.03f : 0.011f));
                double a = Math.PI * 2 * i / 60;
                float outer = r * 0.92f, inner = r * (hour ? 0.8f : 0.87f);
                canvas.drawLine(cx + (float) Math.sin(a) * inner, cy - (float) Math.cos(a) * inner,
                        cx + (float) Math.sin(a) * outer, cy - (float) Math.cos(a) * outer, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            paint.setTypeface(LIGHT);
            paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(r * 0.2f);
            paint.setColor(0xfff0f3f8);
            String[] numerals = {"12", "3", "6", "9"};
            for (int i = 0; i < 4; i++) {
                double a = Math.PI / 2 * i;
                float d = r * 0.78f;
                canvas.drawText(numerals[i], cx + (float) Math.sin(a) * d, cy - (float) Math.cos(a) * d + r * 0.07f, paint);
            }
            Calendar now = Calendar.getInstance();
            // Day and date, above the 6.
            String day = new java.text.SimpleDateFormat("EEE d", L.locale()).format(now.getTime()).toUpperCase(L.locale());
            paint.setTypeface(MEDIUM);
            paint.setTextSize(r * 0.09f);
            paint.setLetterSpacing(0.08f);
            paint.setColor(WorkspaceStyle.ACCENT);
            canvas.drawText(day, cx, cy + r * 0.42f, paint);
            paint.setLetterSpacing(0);
            paint.setTextAlign(Paint.Align.LEFT);

            float seconds = now.get(Calendar.SECOND) + now.get(Calendar.MILLISECOND) / 1000f;
            float minutes = now.get(Calendar.MINUTE) + seconds / 60f;
            float hours = now.get(Calendar.HOUR) + minutes / 60f;
            paint.setShadowLayer(r * 0.03f, 0, r * 0.012f, 0x80000000);
            hand(canvas, cx, cy, hours / 12f, r * 0.5f, r * 0.055f, 0xfff3f5f9);
            hand(canvas, cx, cy, minutes / 60f, r * 0.76f, r * 0.04f, 0xfff3f5f9);
            // Second hand: thin, accent coloured, with a counterweight tail.
            double a = Math.PI * 2 * seconds / 60;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(r * 0.014f);
            paint.setColor(WorkspaceStyle.ACCENT);
            canvas.drawLine(cx - (float) Math.sin(a) * r * 0.18f, cy + (float) Math.cos(a) * r * 0.18f,
                    cx + (float) Math.sin(a) * r * 0.86f, cy - (float) Math.cos(a) * r * 0.86f, paint);
            paint.setStyle(Paint.Style.FILL);
            canvas.drawCircle(cx, cy, r * 0.045f, paint);
            paint.setShadowLayer(0, 0, 0, 0);
            paint.setColor(0xff14161c);
            canvas.drawCircle(cx, cy, r * 0.018f, paint);
            setContentDescription(String.format(L.locale(), "%d:%02d", now.get(Calendar.HOUR_OF_DAY), now.get(Calendar.MINUTE)));
            if (isAttachedToWindow()) postDelayed(tick, 1000 - now.get(Calendar.MILLISECOND));
        }

        /** A hand that narrows towards its tip, with a short tail past the centre. */
        private void hand(Canvas canvas, float cx, float cy, float turn, float length, float width, int color) {
            canvas.save();
            canvas.rotate(turn * 360, cx, cy);
            path.reset();
            path.moveTo(cx - width / 2, cy + length * 0.14f);
            path.lineTo(cx - width * 0.32f, cy - length);
            path.quadTo(cx, cy - length - width * 0.5f, cx + width * 0.32f, cy - length);
            path.lineTo(cx + width / 2, cy + length * 0.14f);
            path.close();
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(color);
            canvas.drawPath(path, paint);
            canvas.restore();
        }

        @Override protected void onDetachedFromWindow() {
            removeCallbacks(tick);
            super.onDetachedFromWindow();
        }
    }
}
