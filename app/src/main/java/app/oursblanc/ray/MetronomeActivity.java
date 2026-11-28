package app.oursblanc.ray;

import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.oursblanc.ray.ui.BeatView;
import app.oursblanc.ray.ui.Segmented;
import app.oursblanc.ray.ui.Slider;
import app.oursblanc.ray.ui.Theme;
import app.oursblanc.ray.ui.Toggle;
import app.oursblanc.ray.ui.Ui;

public class MetronomeActivity extends BaseActivity {
    private TextView bpmLabel, playButton;
    private Slider bpmSlider;
    private BeatView beats;
    private Toggle drumsToggle;
    private boolean lastPlaying;
    private final long[] taps = new long[4];
    private int tapCount;

    private static final String[] BPB = {"1", "2", "3", "4", "5", "6", "7"};

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = page("Metronome", true, null);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(Theme.dp(20), Theme.dp(8), Theme.dp(20), Theme.dp(16));
        root.addView(col, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f));

        beats = new BeatView(this);
        col.addView(beats, Ui.margins(Ui.MATCH, Ui.WRAP, 0, 8, 0, 4));

        bpmLabel = Ui.text(this, "", 84, Theme.LABEL, false);
        bpmLabel.setTypeface(Theme.LIGHT);
        bpmLabel.setGravity(Gravity.CENTER);
        col.addView(bpmLabel);
        TextView unit = Ui.text(this, "BPM", 14, Theme.LABEL2, false);
        unit.setGravity(Gravity.CENTER);
        col.addView(unit);

        LinearLayout nudges = new LinearLayout(this);
        nudges.setGravity(Gravity.CENTER);
        int[] deltas = {-5, -1, 1, 5};
        for (final int d : deltas) {
            TextView btn = Ui.plainButton(this, (d > 0 ? "+" : "−") + Math.abs(d), Theme.LABEL, new View.OnClickListener() {
                public void onClick(View v) { setBpm(Math.round(engine.bpm) + d); }
            });
            nudges.addView(btn, Ui.margins(0, Ui.WRAP, 4, 0, 4, 0));
            ((LinearLayout.LayoutParams) btn.getLayoutParams()).weight = 1;
        }
        col.addView(nudges, Ui.margins(Ui.MATCH, Ui.WRAP, 0, 18, 0, 0));

        bpmSlider = new Slider(this, null, (engine.bpm - 30f) / 270f, new Slider.OnChange() {
            public void onChange(float v) { engine.setBpm(Math.round(30 + v * 270)); updateLabel(); }
        }).tint(Theme.GREEN);
        col.addView(bpmSlider, Ui.margins(Ui.MATCH, Ui.WRAP, 0, 10, 0, 0));

        TextView bpbTitle = Ui.text(this, "Beats per bar", 13, Theme.LABEL2, false);
        bpbTitle.setPadding(0, Theme.dp(14), 0, Theme.dp(6));
        col.addView(bpbTitle);
        col.addView(new Segmented(this, BPB, engine.metro.beatsPerBar - 1, new Segmented.OnSelect() {
            public void onSelect(int i) { engine.metro.beatsPerBar = i + 1; }
        }), new LinearLayout.LayoutParams(Ui.MATCH, Theme.dp(32)));

        LinearLayout drumsRow = new LinearLayout(this);
        drumsRow.setGravity(Gravity.CENTER_VERTICAL);
        drumsRow.addView(Ui.text(this, "Play drum pattern too", 15, Theme.LABEL, false), new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));
        drumsToggle = new Toggle(this, false, new Toggle.OnToggle() {
            public void onToggle(boolean on) { engine.seq.active = on; }
        });
        drumsRow.addView(drumsToggle);
        col.addView(drumsRow, Ui.margins(Ui.MATCH, Ui.WRAP, 0, 16, 0, 0));

        View spacer = new View(this);
        col.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1f));

        LinearLayout actions = new LinearLayout(this);
        actions.addView(Ui.plainButton(this, "Tap", Theme.BLUE, new View.OnClickListener() {
            public void onClick(View v) { tap(); }
        }), new LinearLayout.LayoutParams(0, Theme.dp(56), 1f));
        playButton = Ui.button(this, "Start", Theme.GREEN, new View.OnClickListener() {
            public void onClick(View v) {
                if (!engine.isPlaying()) {
                    engine.metro.active = true;
                    engine.seq.active = drumsToggle.isOn();
                }
                engine.toggle();
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Theme.dp(56), 1.4f);
        lp.leftMargin = Theme.dp(12);
        actions.addView(playButton, lp);
        col.addView(actions, new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP));

        updateLabel();
        updatePlay(true);
    }

    private void setBpm(float v) {
        engine.setBpm(v);
        bpmSlider.setValue((engine.bpm - 30f) / 270f);
        updateLabel();
    }

    private void updateLabel() { bpmLabel.setText(String.valueOf(Math.round(engine.bpm))); }

    private void tap() {
        long now = SystemClock.uptimeMillis();
        if (tapCount > 0 && now - taps[(tapCount - 1) % 4] > 2000) tapCount = 0;
        taps[tapCount % 4] = now;
        tapCount++;
        int n = Math.min(tapCount, 4);
        if (n >= 2) {
            long first = taps[(tapCount - n) % 4], last = taps[(tapCount - 1) % 4];
            float interval = (last - first) / (float) (n - 1);
            if (interval > 0) setBpm(Math.round(60000f / interval));
        }
    }

    private void updatePlay(boolean force) {
        boolean p = engine.isPlaying();
        if (!force && p == lastPlaying) return;
        lastPlaying = p;
        playButton.setText(p ? "Stop" : "Start");
        int c = p ? Theme.RED : Theme.GREEN;
        Ui.setBg(playButton, Ui.pressable(c, Ui.darker(c), 12));
    }

    @Override
    protected boolean wantsFrames() { return true; }

    @Override
    protected void onFrame() {
        beats.set(engine.metro.beatsPerBar, engine.isPlaying() ? engine.metro.currentBeat : -1);
        updatePlay(false);
    }
}
