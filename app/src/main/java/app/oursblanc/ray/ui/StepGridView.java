package app.oursblanc.ray.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.MotionEvent;
import android.view.View;

import app.oursblanc.ray.audio.AudioEngine;
import app.oursblanc.ray.audio.DrumKit;
import app.oursblanc.ray.audio.StepSequencer;

/** 4 × 16 step grid. Tap a cell: off → on → accent. Tap a row name: play that drum / long-press: mute. */
public class StepGridView extends View {
    private static final int[] COLORS = {Theme.ORANGE, Theme.BLUE, Theme.YELLOW, Theme.PINK};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final AudioEngine engine;
    private final StepSequencer seq;

    public StepGridView(Context c, AudioEngine engine) {
        super(c);
        this.engine = engine;
        this.seq = engine.seq;
        paint.setTextSize(Theme.dpf(13));
        paint.setTypeface(Theme.MEDIUM);
    }

    private float labelWidth() { return Theme.dpf(62); }

    @Override
    protected void onDraw(Canvas c) {
        float lw = labelWidth();
        float cw = (getWidth() - lw) / StepSequencer.STEPS;
        float rh = getHeight() / (float) StepSequencer.TRACKS;
        float g = Theme.dpf(2.5f), r = Theme.dpf(6);
        int playStep = engine.isPlaying() ? seq.currentStep : -1;
        Paint.FontMetrics fm = paint.getFontMetrics();
        for (int t = 0; t < StepSequencer.TRACKS; t++) {
            float top = t * rh;
            boolean muted = seq.muted[t];
            paint.setColor(muted ? Theme.LABEL3 : COLORS[t]);
            c.drawText(DrumKit.NAMES[t], Theme.dpf(6), top + rh / 2 - (fm.ascent + fm.descent) / 2, paint);
            for (int s = 0; s < StepSequencer.STEPS; s++) {
                int v = seq.get(t, s);
                float left = lw + s * cw;
                rect.set(left + g, top + g, left + cw - g, top + rh - g);
                int base = (s / 4) % 2 == 0 ? Theme.ELEVATED : Theme.GROUPED;
                int col;
                if (v == 0) col = base;
                else if (v == 1) col = Theme.alpha(COLORS[t], muted ? 0.25f : 0.6f);
                else col = muted ? Theme.alpha(COLORS[t], 0.35f) : COLORS[t];
                paint.setColor(col);
                c.drawRoundRect(rect, r, r, paint);
                if (s == playStep) {
                    paint.setColor(0x55FFFFFF);
                    c.drawRoundRect(rect, r, r, paint);
                }
            }
        }
    }

    private long downTime;

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) {
            downTime = e.getEventTime();
            float lw = labelWidth();
            int track = (int) (e.getY() / (getHeight() / (float) StepSequencer.TRACKS));
            if (track < 0 || track >= StepSequencer.TRACKS) return true;
            if (e.getX() < lw) {
                engine.hitDrum(track, 1f);
            } else {
                int step = (int) ((e.getX() - lw) / ((getWidth() - lw) / StepSequencer.STEPS));
                if (step >= 0 && step < StepSequencer.STEPS) {
                    int v = seq.cycle(track, step);
                    if (v > 0 && !engine.isPlaying()) engine.hitDrum(track, v == 2 ? 1f : 0.62f);
                }
            }
            invalidate();
        } else if (a == MotionEvent.ACTION_UP) {
            if (e.getX() < labelWidth() && e.getEventTime() - downTime > 450) {
                int track = (int) (e.getY() / (getHeight() / (float) StepSequencer.TRACKS));
                if (track >= 0 && track < StepSequencer.TRACKS) seq.muted[track] = !seq.muted[track];
                invalidate();
            }
        }
        return true;
    }
}
