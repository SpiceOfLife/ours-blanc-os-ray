package app.oursblanc.ray.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Simple vector glyphs for the home screen tiles, drawn in white on a colored rounded square. */
public class Glyph extends View {
    public static final int SYNTH = 0, DRUMS = 1, METRONOME = 2, WEB = 3, MIDI = 4, SETTINGS = 5;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path path = new Path();
    private final int kind;
    private final int color;

    public Glyph(Context c, int kind, int color) {
        super(c);
        this.kind = kind;
        this.color = color;
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(Theme.dp(46), Theme.dp(46));
    }

    @Override
    protected void onDraw(Canvas c) {
        float s = getWidth();
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        rect.set(0, 0, s, s);
        c.drawRoundRect(rect, s * 0.23f, s * 0.23f, paint);
        paint.setColor(0xFFFFFFFF);
        float u = s / 10f;
        switch (kind) {
            case SYNTH: { // piano keys
                paint.setStyle(Paint.Style.FILL);
                rect.set(2 * u, 2.6f * u, 8 * u, 7.4f * u);
                c.drawRoundRect(rect, u * 0.5f, u * 0.5f, paint);
                paint.setColor(color);
                for (int i = 1; i < 4; i++) c.drawRect(2 * u + i * 1.5f * u - u * 0.08f, 2.6f * u, 2 * u + i * 1.5f * u + u * 0.08f, 7.4f * u, paint);
                for (int i : new int[]{1, 2}) c.drawRect(2 * u + i * 1.5f * u - u * 0.4f, 2.6f * u, 2 * u + i * 1.5f * u + u * 0.4f, 5.3f * u, paint);
                c.drawRect(2 * u + 3 * 1.5f * u - u * 0.4f, 2.6f * u, 2 * u + 3 * 1.5f * u + u * 0.4f, 5.3f * u, paint);
                break;
            }
            case DRUMS: { // 2x2 pads
                float g = 0.5f * u, p = 2.3f * u, size = (s - 2 * p - g) / 2f;
                for (int y = 0; y < 2; y++) for (int x = 0; x < 2; x++) {
                    rect.set(p + x * (size + g), p + y * (size + g), p + x * (size + g) + size, p + y * (size + g) + size);
                    c.drawRoundRect(rect, u * 0.5f, u * 0.5f, paint);
                }
                break;
            }
            case METRONOME: { // pyramid with arm
                path.reset();
                path.moveTo(3.9f * u, 2.2f * u);
                path.lineTo(6.1f * u, 2.2f * u);
                path.lineTo(7.6f * u, 7.8f * u);
                path.lineTo(2.4f * u, 7.8f * u);
                path.close();
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(u * 0.7f);
                paint.setStrokeJoin(Paint.Join.ROUND);
                c.drawPath(path, paint);
                paint.setStrokeCap(Paint.Cap.ROUND);
                c.drawLine(5 * u, 7f * u, 6.9f * u, 3.2f * u, paint);
                break;
            }
            case WEB: { // globe
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(u * 0.6f);
                c.drawCircle(5 * u, 5 * u, 3 * u, paint);
                rect.set(3.7f * u, 2 * u, 6.3f * u, 8 * u);
                c.drawOval(rect, paint);
                c.drawLine(2 * u, 5 * u, 8 * u, 5 * u, paint);
                break;
            }
            case MIDI: { // 5-pin DIN
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(u * 0.6f);
                c.drawCircle(5 * u, 5 * u, 3.1f * u, paint);
                paint.setStyle(Paint.Style.FILL);
                double[] ang = {180, 225, 270, 315, 360};
                for (double a : ang) {
                    double r = Math.toRadians(a);
                    c.drawCircle((float) (5 * u + Math.cos(r) * 1.9f * u), (float) (5.3f * u + Math.sin(r) * 1.9f * u), u * 0.42f, paint);
                }
                rect.set(4.5f * u, 7.3f * u, 5.5f * u, 8.1f * u);
                c.drawRect(rect, paint);
                break;
            }
            case SETTINGS:
            default: { // gear
                paint.setStyle(Paint.Style.FILL);
                for (int i = 0; i < 8; i++) {
                    c.save();
                    c.rotate(i * 45, 5 * u, 5 * u);
                    rect.set(4.35f * u, 1.7f * u, 5.65f * u, 3.4f * u);
                    c.drawRoundRect(rect, u * 0.3f, u * 0.3f, paint);
                    c.restore();
                }
                c.drawCircle(5 * u, 5 * u, 2.5f * u, paint);
                paint.setColor(color);
                c.drawCircle(5 * u, 5 * u, 1.1f * u, paint);
                break;
            }
        }
    }
}
