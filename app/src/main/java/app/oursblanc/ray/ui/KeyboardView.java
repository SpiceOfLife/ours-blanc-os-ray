package app.oursblanc.ray.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.SparseIntArray;
import android.view.MotionEvent;
import android.view.View;

/** Multi-touch piano keyboard with glissando (sliding a finger changes notes). */
public class KeyboardView extends View {
    public interface Player {
        void noteOn(int note, int velocity);
        void noteOff(int note);
    }

    private static final boolean[] BLACK = {false, true, false, true, false, false, true, false, true, false, true, false};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final SparseIntArray pointerNote = new SparseIntArray();
    private final int[] noteDown = new int[128];
    private final Player player;
    private int lowNote = 48; // C3
    private int whiteKeys = 15;

    public KeyboardView(Context c, Player p) {
        super(c);
        player = p;
        paint.setTextSize(Theme.dpf(11));
        paint.setTextAlign(Paint.Align.CENTER);
    }

    public void setLowNote(int n) {
        releaseAll();
        lowNote = Math.max(12, Math.min(96, n));
        invalidate();
    }

    public int getLowNote() { return lowNote; }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        whiteKeys = Math.max(8, Math.min(22, Math.round(w / Theme.dpf(40))));
    }

    private float whiteWidth() { return getWidth() / (float) whiteKeys; }

    /** White key index → MIDI note. */
    private int whiteToNote(int idx) {
        int octave = idx / 7, i = idx % 7;
        int[] map = {0, 2, 4, 5, 7, 9, 11};
        return lowNote + octave * 12 + map[i];
    }

    private int noteAt(float x, float y) {
        float ww = whiteWidth();
        float bh = getHeight() * 0.6f, bw = ww * 0.62f;
        int idx = (int) (x / ww);
        if (idx < 0) idx = 0;
        if (idx >= whiteKeys) idx = whiteKeys - 1;
        int note = whiteToNote(idx);
        if (y < bh) {
            float local = x - idx * ww;
            // black key on the right of this white key?
            if (local > ww - bw / 2 && idx + 1 < whiteKeys + 1 && note + 1 < 128 && BLACK[(note + 1) % 12]) return note + 1;
            if (local < bw / 2 && note - 1 >= 0 && BLACK[(note - 1 + 12) % 12] && idx > 0) return note - 1;
        }
        return note;
    }

    @Override
    protected void onDraw(Canvas c) {
        float ww = whiteWidth(), h = getHeight();
        float gap = Theme.dpf(1.5f), r = Theme.dpf(6);
        for (int i = 0; i < whiteKeys; i++) {
            int n = whiteToNote(i);
            paint.setColor(noteDown[n] > 0 ? Theme.BLUE : 0xFFF2F2F7);
            rect.set(i * ww + gap, -r, (i + 1) * ww - gap, h);
            c.drawRoundRect(rect, r, r, paint);
            if (n % 12 == 0) {
                paint.setColor(noteDown[n] > 0 ? 0xFFFFFFFF : Theme.GRAY);
                c.drawText("C" + (n / 12 - 1), i * ww + ww / 2, h - Theme.dpf(10), paint);
            }
        }
        float bw = ww * 0.62f, bh = h * 0.6f;
        for (int i = 0; i < whiteKeys; i++) {
            int n = whiteToNote(i) + 1;
            if (n < 128 && BLACK[n % 12]) {
                float cx = (i + 1) * ww;
                paint.setColor(noteDown[n] > 0 ? Theme.BLUE : 0xFF1C1C1E);
                rect.set(cx - bw / 2, -r, cx + bw / 2, bh);
                c.drawRoundRect(rect, r * 0.7f, r * 0.7f, paint);
            }
        }
    }

    private void press(int pointerId, int note, float y) {
        int vel = 70 + Math.round(57 * Math.min(1f, Math.max(0f, y / getHeight())));
        pointerNote.put(pointerId, note);
        if (noteDown[note]++ == 0) player.noteOn(note, vel);
    }

    private void release(int pointerId) {
        int idx = pointerNote.indexOfKey(pointerId);
        if (idx < 0) return;
        int note = pointerNote.valueAt(idx);
        pointerNote.removeAt(idx);
        if (noteDown[note] > 0 && --noteDown[note] == 0) player.noteOff(note);
    }

    public void releaseAll() {
        for (int i = 0; i < pointerNote.size(); i++) {
            int n = pointerNote.valueAt(i);
            if (noteDown[n] > 0) { noteDown[n] = 0; player.noteOff(n); }
        }
        pointerNote.clear();
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        switch (action) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                int i = e.getActionIndex();
                press(e.getPointerId(i), noteAt(e.getX(i), e.getY(i)), e.getY(i));
                break;
            }
            case MotionEvent.ACTION_MOVE: {
                for (int i = 0; i < e.getPointerCount(); i++) {
                    int id = e.getPointerId(i);
                    int note = noteAt(e.getX(i), e.getY(i));
                    int cur = pointerNote.get(id, -1);
                    if (cur != note) {
                        release(id);
                        press(id, note, e.getY(i));
                    }
                }
                break;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                release(e.getPointerId(e.getActionIndex()));
                break;
            case MotionEvent.ACTION_CANCEL:
                releaseAll();
                break;
            default:
                break;
        }
        invalidate();
        return true;
    }
}
