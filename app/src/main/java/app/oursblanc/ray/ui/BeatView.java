package app.oursblanc.ray.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** Row of beat dots; the current beat lights up (accent in orange). */
public class BeatView extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int beats = 4;
    private int current = -1;

    public BeatView(Context c) { super(c); }

    public void set(int beats, int current) {
        if (beats != this.beats || current != this.current) {
            this.beats = beats;
            this.current = current;
            invalidate();
        }
    }

    @Override
    protected void onMeasure(int w, int h) {
        setMeasuredDimension(getDefaultSize(Theme.dp(300), w), Theme.dp(44));
    }

    @Override
    protected void onDraw(Canvas c) {
        float w = getWidth(), h = getHeight();
        float step = Math.min(Theme.dpf(46), w / Math.max(1, beats));
        float start = (w - step * beats) / 2f + step / 2f;
        float r = Math.min(Theme.dpf(14), step * 0.38f);
        for (int i = 0; i < beats; i++) {
            if (i == current) paint.setColor(i == 0 ? Theme.ORANGE : Theme.GREEN);
            else paint.setColor(Theme.ELEVATED);
            c.drawCircle(start + i * step, h / 2f, r, paint);
        }
    }
}
