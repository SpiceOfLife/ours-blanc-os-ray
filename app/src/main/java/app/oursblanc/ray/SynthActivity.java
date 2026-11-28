package app.oursblanc.ray;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.oursblanc.ray.audio.PolySynth;
import app.oursblanc.ray.midi.MidiHub;
import app.oursblanc.ray.ui.KeyboardView;
import app.oursblanc.ray.ui.Segmented;
import app.oursblanc.ray.ui.Slider;
import app.oursblanc.ray.ui.Theme;
import app.oursblanc.ray.ui.Ui;

public class SynthActivity extends BaseActivity implements KeyboardView.Player {
    private KeyboardView keyboard;
    private TextView octaveLabel;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        final PolySynth s = engine.synth;

        LinearLayout octave = new LinearLayout(this);
        octave.setGravity(Gravity.CENTER_VERTICAL);
        octave.addView(Ui.plainButton(this, "−", Theme.LABEL, new View.OnClickListener() {
            public void onClick(View v) { shift(-12); }
        }));
        octaveLabel = Ui.text(this, "", 14, Theme.LABEL2, false);
        octaveLabel.setPadding(Theme.dp(10), 0, Theme.dp(10), 0);
        octave.addView(octaveLabel);
        octave.addView(Ui.plainButton(this, "+", Theme.LABEL, new View.OnClickListener() {
            public void onClick(View v) { shift(12); }
        }));

        LinearLayout root = page("Synth", true, octave);

        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        controls.setGravity(Gravity.CENTER_VERTICAL);
        controls.setPadding(Theme.dp(12), 0, Theme.dp(4), Theme.dp(2));
        controls.addView(new Segmented(this, PolySynth.WAVE_NAMES, s.wave, new Segmented.OnSelect() {
            public void onSelect(int i) { s.wave = i; }
        }), new LinearLayout.LayoutParams(Theme.dp(220), Theme.dp(32)));
        controls.addView(slider("Cutoff", s.cutoff, Theme.BLUE, new Slider.OnChange() {
            public void onChange(float v) { s.cutoff = v; }
        }), Ui.weight(1));
        controls.addView(slider("Reso", s.resonance, Theme.BLUE, new Slider.OnChange() {
            public void onChange(float v) { s.resonance = v; }
        }), Ui.weight(1));
        controls.addView(slider("Attack", s.attack, Theme.ORANGE, new Slider.OnChange() {
            public void onChange(float v) { s.attack = v; }
        }), Ui.weight(1));
        controls.addView(slider("Release", s.release, Theme.ORANGE, new Slider.OnChange() {
            public void onChange(float v) { s.release = v; }
        }), Ui.weight(1));
        controls.addView(slider("Detune", s.detune, Theme.PURPLE, new Slider.OnChange() {
            public void onChange(float v) { s.detune = v; }
        }), Ui.weight(1));
        controls.addView(slider("Volume", s.volume, Theme.GREEN, new Slider.OnChange() {
            public void onChange(float v) { s.volume = v; }
        }), Ui.weight(1));
        root.addView(controls, new LinearLayout.LayoutParams(Ui.MATCH, Theme.dp(54)));

        keyboard = new KeyboardView(this, this);
        keyboard.setLowNote(Prefs.sp().getInt("synth.low", 48));
        root.addView(keyboard, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f));
        updateOctave();
    }

    private Slider slider(String label, float value, int tint, Slider.OnChange l) {
        return new Slider(this, label, value, l).tint(tint);
    }

    private void shift(int semis) {
        keyboard.setLowNote(keyboard.getLowNote() + semis);
        Prefs.sp().edit().putInt("synth.low", keyboard.getLowNote()).apply();
        updateOctave();
    }

    private void updateOctave() {
        octaveLabel.setText("C" + (keyboard.getLowNote() / 12 - 1));
    }

    @Override
    public void noteOn(int note, int velocity) {
        engine.noteOn(note, velocity);
        MidiHub.get().send(0x90, note, velocity);
    }

    @Override
    public void noteOff(int note) {
        engine.noteOff(note);
        MidiHub.get().send(0x80, note, 0);
    }

    @Override
    protected void onPause() {
        keyboard.releaseAll();
        super.onPause();
    }
}
