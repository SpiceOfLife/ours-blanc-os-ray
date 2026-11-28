package app.oursblanc.ray;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;

import app.oursblanc.ray.ui.Theme;
import app.oursblanc.ray.ui.Toggle;
import app.oursblanc.ray.ui.Ui;

/**
 * ours-blanc.app web apps. Android 4.4's built-in WebView (Chromium 30) cannot run modern
 * JavaScript or Web Audio, so apps open in Firefox 68 ESR (last release for Android 4.1+) when
 * it is installed, and fall back to the built-in kiosk view otherwise.
 */
public class WebAppsActivity extends BaseActivity {
    static final String[][] APPS = {
            {"ours blanc lab", "https://ours-blanc.app/lab/"},
            {"Polygon Metronome", "https://metronome.ours-blanc.app/"},
            {"Tuner", "https://tuner.ours-blanc.app/"},
            {"UNIT-330 Vocoder", "https://vocoder.ours-blanc.app/"},
            {"PB-100 Bass", "https://bass.ours-blanc.app/"},
            {"mimicopi", "https://mimicopi.ours-blanc.app/"},
            {"Arranger", "https://arranger.ours-blanc.app/"},
            {"Drum Kit", "https://ours-blanc.app/lab/drumkit/"},
            {"Control", "https://ours-blanc.app/lab/control/"},
    };

    static final String[] BROWSERS = {"org.mozilla.firefox", "org.mozilla.fennec_fdroid", "org.mozilla.firefox_beta"};

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = page("Web Apps", true, null);
        ScrollView scroll = new ScrollView(this);
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(0, 0, 0, Theme.dp(24));
        scroll.addView(col);
        root.addView(scroll, new LinearLayout.LayoutParams(Ui.MATCH, 0, 1f));

        col.addView(Ui.sectionHeader(this, "Apps"));
        View[] rows = new View[APPS.length];
        for (int i = 0; i < APPS.length; i++) {
            final String url = APPS[i][1];
            rows[i] = Ui.row(this, APPS[i][0], Uri.parse(url).getHost().replace(".ours-blanc.app", ""), true,
                    new View.OnClickListener() { public void onClick(View v) { open(url); } });
        }
        col.addView(Ui.groupOf(this, rows));

        col.addView(Ui.sectionHeader(this, "Browser"));
        LinearLayout ffRow = Ui.row(this, "Open in Firefox", null, false, null);
        ffRow.addView(new Toggle(this, Prefs.useFirefox(), new Toggle.OnToggle() {
            public void onToggle(boolean on) { Prefs.setUseFirefox(on); }
        }));
        String found = installedBrowser();
        col.addView(Ui.groupOf(this, ffRow,
                Ui.row(this, "Firefox", found != null ? "Installed" : "Not installed", false, null)));
        col.addView(Ui.footer(this, firefoxHint()));
    }

    /** Firefox 47 is the last release for Android 2.3, Firefox 68 the last for 4.1–4.4. */
    static String firefoxHint() {
        String ff = android.os.Build.VERSION.SDK_INT >= 16 ? "Firefox 68" : "Firefox 47";
        return "The built-in web view on this Android version can't run modern JavaScript or Web Audio, "
                + "so most apps stay silent there. " + ff + " (the last version for this Android) has Web Audio; "
                + "apps that use very recent JavaScript may still not load. With 512 MB of RAM, close "
                + "other web apps before opening a new one.";
    }

    private String installedBrowser() {
        PackageManager pm = getPackageManager();
        for (String p : BROWSERS) {
            try {
                pm.getPackageInfo(p, 0);
                return p;
            } catch (PackageManager.NameNotFoundException ignored) { }
        }
        return null;
    }

    private void open(String url) {
        String browser = Prefs.useFirefox() ? installedBrowser() : null;
        if (browser != null) {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.setPackage(browser);
            try {
                startActivity(i);
                return;
            } catch (ActivityNotFoundException ignored) { }
        }
        startActivity(new Intent(this, WebKioskActivity.class).putExtra("url", url));
    }
}
