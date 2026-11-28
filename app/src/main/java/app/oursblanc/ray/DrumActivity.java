package app.oursblanc.ray;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.oursblanc.ray.audio.StepSequencer;
import app.oursblanc.ray.ui.Segmented;
import app.oursblanc.ray.ui.Slider;
import app.oursblanc.ray.ui.StepGridView;
import app.oursblanc.ray.ui.Theme;
import app.oursblanc.ray.ui.Toggle;
import app.oursblanc.ray.ui.Ui;

public class DrumActivity extends BaseActivity {
    private StepGridView grid;
    private TextView playButton, bpmLabel;
    private boolean lastPlaying;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        playButton = Ui.button(this, "Play", Theme.GREEN, new View.OnClickListener() {
            public void onClick(View v) {
                engine.seq.active = true;
                engine.toggle();
            }
        });
        playButton.setPadding(Theme.dp(18), Theme.dp(6), Theme.dp(18), Theme.dp(6));
        LinearLayout root = page("Drums", true, playButton);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Theme.dp(12), 0, Theme.dp(12), Theme.dp(4));

        bar.addView(Ui.plainButton(this, "−", Theme.LABEL, new View.OnClickListener() {
            public void onClick(View v) { engine.setBpm(Math.round(engine.bpm) - 1); updateBpm(); }
        }));
        bpmLabel = Ui.text(this, "", 16, Theme.LABEL, true);
        bpmLabel.setGravity(Gravity.CENTER);
        bar.addView(bpmLabel, new LinearLayout.LayoutParams(Theme.dp(84), Ui.WRAP));
        bar.addView(Ui.plainButton(this, "+", Theme.LABEL, new View.OnClickListener() {
            public void onClick(View v) { engine.setBpm(Math.round(engine.bpm) + 1); updateBpm(); }
        }));

        bar.addView(new Slider(this, "Swing", engine.seq.swing, new Slider.OnChange() {
            public void onChange(float v) { engine.seq.swing = v; }
        }).tint(Theme.ORANGE), new LinearLayout.LayoutParams(Theme.dp(140), Ui.WRAP));

        TextView click = Ui.text(this, "Click", 14, Theme.LABEL2, false);
        click.setPadding(Theme.dp(8), 0, Theme.dp(8), 0);
        bar.addView(click);
        bar.addView(new Toggle(this, engine.metro.active, new Toggle.OnToggle() {
            public void onToggle(boolean on) { engine.metro.active = on; }
        }));

        View spacer = new View(this);
        bar.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
        bar.addView(new Segmented(this, StepSequencer.PRESET_NAMES, -1, new Segmented.OnSelect() {
            public void onSelect(int i) { engine.seq.loadPreset(i); grid.invalidate(); }
        }), new LinearLayout.LayoutParams(Theme.dp(300), Theme.dp(32)));
        root.addView(bar, new LinearLayout.LayoutParams(Ui.MATCH, Theme.dp(54)));

        grid = new StepGridView(this, engine);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f);
        lp.setMargins(Theme.dp(8), 0, Theme.dp(8), Theme.dp(4));
        root.addView(grid, lp);

        TextView hint = Ui.text(this, "Tap: off → on → accent   ·   Tap a name to play it, hold to mute", 11, Theme.LABEL3, false);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, 0, 0, Theme.dp(6));
        root.addView(hint);
        updateBpm();
        updatePlay(true);
    }

    private void updateBpm() { bpmLabel.setText(Math.round(engine.bpm) + " BPM"); }

    private void updatePlay(boolean force) {
        boolean p = engine.isPlaying();
        if (!force && p == lastPlaying) return;
        lastPlaying = p;
        playButton.setText(p ? "Stop" : "Play");
        int c = p ? Theme.RED : Theme.GREEN;
        Ui.setBg(playButton, Ui.pressable(c, Ui.darker(c), 12));
    }

    @Override
    protected boolean wantsFrames() { return true; }

    @Override
    protected void onFrame() {
        grid.invalidate();
        updatePlay(false);
    }
}
