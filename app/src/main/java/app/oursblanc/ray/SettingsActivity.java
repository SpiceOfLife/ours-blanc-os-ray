package app.oursblanc.ray;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import app.oursblanc.ray.audio.AudioEngine;
import app.oursblanc.ray.ui.Segmented;
import app.oursblanc.ray.ui.Slider;
import app.oursblanc.ray.ui.Theme;
import app.oursblanc.ray.ui.Ui;

public class SettingsActivity extends BaseActivity {
    private TextView latency;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = page("Settings", true, null);
        ScrollView scroll = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, 0, 0, Theme.dp(24));
        scroll.addView(col);
        root.addView(scroll, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f));

        col.addView(Ui.sectionHeader(this, "Audio"));
        LinearLayout bufRow = new LinearLayout(this);
        bufRow.setOrientation(LinearLayout.VERTICAL);
        bufRow.setPadding(Theme.dp(16), Theme.dp(12), Theme.dp(16), Theme.dp(12));
        bufRow.addView(Ui.text(this, "Output buffer", 16, Theme.LABEL, false));
        Segmented buf = new Segmented(this, AudioEngine.BUFFER_NAMES, engine.getBufferMode(), new Segmented.OnSelect() {
            public void onSelect(final int i) {
                Prefs.setBufferMode(i);
                new Thread(new Runnable() { public void run() { engine.setBufferMode(i); } }).start();
                handler.postDelayed(new Runnable() { public void run() { updateLatency(); } }, 600);
            }
        });
        bufRow.addView(buf, Ui.margins(Ui.MATCH, Theme.dp(32), 0, 10, 0, 0));
        LinearLayout volRow = new LinearLayout(this);
        volRow.setPadding(Theme.dp(4), Theme.dp(4), Theme.dp(4), Theme.dp(4));
        volRow.addView(new Slider(this, "Master volume", engine.masterVolume, new Slider.OnChange() {
            public void onChange(float v) { engine.masterVolume = v; }
        }).tint(Theme.GREEN), new LinearLayout.LayoutParams(Ui.MATCH, Ui.WRAP));
        LinearLayout latRow = Ui.row(this, "Output latency", "", false, null);
        latency = (TextView) latRow.getTag();
        col.addView(Ui.groupOf(this, bufRow, volRow, latRow));
        col.addView(Ui.footer(this, "Use Low for playing live; switch to Safe if you hear crackles."));

        col.addView(Ui.sectionHeader(this, "Device"));
        col.addView(Ui.groupOf(this,
                Ui.row(this, "Wi-Fi", null, true, open(Settings.ACTION_WIFI_SETTINGS)),
                Ui.row(this, "Bluetooth", null, true, open(Settings.ACTION_BLUETOOTH_SETTINGS)),
                Ui.row(this, "Sound", null, true, open(Settings.ACTION_SOUND_SETTINGS)),
                Ui.row(this, "Display", null, true, open(Settings.ACTION_DISPLAY_SETTINGS)),
                Ui.row(this, "Date & Time", null, true, open(Settings.ACTION_DATE_SETTINGS)),
                Ui.row(this, "All Android Settings", null, true, open(Settings.ACTION_SETTINGS))));

        col.addView(Ui.sectionHeader(this, "About"));
        String version = "";
        try { version = getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception ignored) { }
        col.addView(Ui.groupOf(this,
                Ui.row(this, "ours blanc OS", version, false, null),
                Ui.row(this, "Device", Build.MODEL + " (" + Build.DEVICE + ")", false, null),
                Ui.row(this, "Android", Build.VERSION.RELEASE, false, null),
                Ui.row(this, "Sample rate", engine.sampleRate + " Hz", false, null)));
        updateLatency();
    }

    private View.OnClickListener open(final String action) {
        return new View.OnClickListener() {
            public void onClick(View v) {
                try { startActivity(new Intent(action)); } catch (ActivityNotFoundException ignored) { }
            }
        };
    }

    private void updateLatency() {
        float ms = engine.getLatencyMs();
        latency.setText(ms <= 0 ? "Starting…" : String.format(java.util.Locale.US, "%.0f ms (%d frames)", ms, engine.getBufferFrames()));
    }
}
