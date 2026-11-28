package app.oursblanc.ray;

import android.content.Intent;
import android.content.IntentFilter;
import android.os.BatteryManager;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import app.oursblanc.ray.midi.MidiHub;
import app.oursblanc.ray.ui.Glyph;
import app.oursblanc.ray.ui.Theme;
import app.oursblanc.ray.ui.Ui;

/** The launcher. There is no other home screen on the device: only music. */
public class HomeActivity extends BaseActivity {
    private TextView status, playButton, bpmLabel;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Theme.BACKGROUND);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Theme.dp(16), Theme.dp(22), Theme.dp(16), Theme.dp(16));
        scroll.addView(col);

        TextView title = Ui.text(this, "ours blanc", 32, Theme.LABEL, true);
        col.addView(title);
        status = Ui.text(this, "", 13, Theme.LABEL2, false);
        status.setPadding(0, Theme.dp(4), 0, Theme.dp(16));
        col.addView(status);

        col.addView(transportCard());

        Object[][] tiles = {
                {"Synth", "Play the polysynth", Glyph.SYNTH, Theme.BLUE, SynthActivity.class},
                {"Drums", "16-step drum machine", Glyph.DRUMS, Theme.ORANGE, DrumActivity.class},
                {"Metronome", "Click & tap tempo", Glyph.METRONOME, Theme.GREEN, MetronomeActivity.class},
                {"Web Apps", "ours blanc lab", Glyph.WEB, Theme.PURPLE, WebAppsActivity.class},
                {"MIDI", "Wi-Fi to your Mac", Glyph.MIDI, Theme.PINK, MidiActivity.class},
                {"Settings", "Audio, Wi-Fi, about", Glyph.SETTINGS, Theme.GRAY, SettingsActivity.class},
        };
        LinearLayout rowL = null;
        for (int i = 0; i < tiles.length; i++) {
            if (i % 2 == 0) {
                rowL = new LinearLayout(this);
                rowL.setOrientation(LinearLayout.HORIZONTAL);
                col.addView(rowL, Ui.margins(Ui.MATCH, Ui.WRAP, 0, 12, 0, 0));
            }
            View tile = tile((String) tiles[i][0], (String) tiles[i][1], (Integer) tiles[i][2],
                    (Integer) tiles[i][3], (Class<?>) tiles[i][4]);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Theme.dp(124), 1f);
            if (i % 2 == 0) lp.rightMargin = Theme.dp(6); else lp.leftMargin = Theme.dp(6);
            rowL.addView(tile, lp);
        }

        TextView hint = Ui.text(this, "Long-press Settings for the full Android settings.", 12, Theme.LABEL3, false);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, Theme.dp(18), 0, 0);
        col.addView(hint);
        setContentView(scroll);
    }

    private View transportCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(Theme.dp(16), Theme.dp(12), Theme.dp(12), Theme.dp(12));
        Ui.setBg(card, Ui.rounded(Theme.GROUPED, 16));

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);
        left.addView(Ui.text(this, "TEMPO", 11, Theme.LABEL2, false));
        bpmLabel = Ui.text(this, "", 28, Theme.LABEL, true);
        left.addView(bpmLabel);
        card.addView(left, new LinearLayout.LayoutParams(0, Ui.WRAP, 1f));

        card.addView(Ui.plainButton(this, "−", Theme.LABEL, new View.OnClickListener() {
            public void onClick(View v) { engine.setBpm(Math.round(engine.bpm) - 1); refresh(); }
        }), Ui.margins(Theme.dp(46), Ui.WRAP, 0, 0, 6, 0));
        card.addView(Ui.plainButton(this, "+", Theme.LABEL, new View.OnClickListener() {
            public void onClick(View v) { engine.setBpm(Math.round(engine.bpm) + 1); refresh(); }
        }), Ui.margins(Theme.dp(46), Ui.WRAP, 0, 0, 10, 0));
        playButton = Ui.button(this, "Play", Theme.GREEN, new View.OnClickListener() {
            public void onClick(View v) { engine.toggle(); handler.postDelayed(refresher, 60); }
        });
        card.addView(playButton, new LinearLayout.LayoutParams(Theme.dp(84), Ui.WRAP));
        return card;
    }

    private final Runnable refresher = new Runnable() { public void run() { refresh(); } };

    private View tile(String name, String sub, int glyph, int color, final Class<?> target) {
        LinearLayout t = new LinearLayout(this);
        t.setOrientation(LinearLayout.VERTICAL);
        t.setPadding(Theme.dp(14), Theme.dp(14), Theme.dp(14), Theme.dp(12));
        Ui.setBg(t, Ui.pressable(Theme.GROUPED, Theme.ELEVATED, 18));
        t.addView(new Glyph(this, glyph, color));
        FrameLayout spacer = new FrameLayout(this);
        t.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1f));
        t.addView(Ui.text(this, name, 17, Theme.LABEL, true));
        TextView s = Ui.text(this, sub, 12, Theme.LABEL2, false);
        s.setPadding(0, Theme.dp(3), 0, 0);
        t.addView(s);
        t.setClickable(true);
        t.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { startActivity(new Intent(HomeActivity.this, target)); }
        });
        if (target == SettingsActivity.class) {
            t.setOnLongClickListener(new View.OnLongClickListener() {
                public boolean onLongClick(View v) {
                    startActivity(new Intent(Settings.ACTION_SETTINGS));
                    return true;
                }
            });
        }
        return t;
    }

    private void refresh() {
        bpmLabel.setText(Math.round(engine.bpm) + " BPM");
        boolean p = engine.isPlaying();
        playButton.setText(p ? "Stop" : "Play");
        Ui.setBg(playButton, Ui.pressable(p ? Theme.RED : Theme.GREEN, Ui.darker(p ? Theme.RED : Theme.GREEN), 12));

        StringBuilder sb = new StringBuilder("Music OS · ");
        sb.append(MidiHub.get().isConnected() ? "MIDI connected" : "MIDI off");
        Intent batt = registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        if (batt != null) {
            int level = batt.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = batt.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            if (level >= 0) sb.append(" · Battery ").append(level * 100 / Math.max(1, scale)).append('%');
        }
        status.setText(sb.toString());
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    @Override
    public void onBackPressed() {
        // Home screen: nothing to go back to.
    }
}
