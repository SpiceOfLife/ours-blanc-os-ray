package app.oursblanc.ray;

import android.app.Activity;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;

import app.oursblanc.ray.audio.AudioEngine;
import app.oursblanc.ray.ui.Theme;
import app.oursblanc.ray.ui.Ui;

/** Full-screen, screen-on, volume keys → media volume, ~30 fps refresh hook. */
public abstract class BaseActivity extends Activity {
    protected AudioEngine engine;
    protected final Handler handler = new Handler();
    private boolean ticking;

    private final Runnable frame = new Runnable() {
        public void run() {
            if (!ticking) return;
            onFrame();
            handler.postDelayed(this, 33);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Theme.init(this);
        engine = AudioEngine.get();
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN
                | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Theme.BACKGROUND));
        setVolumeControlStream(AudioManager.STREAM_MUSIC);
    }

    /** Root page: nav bar + returns the content container (vertical, fills the rest). */
    protected LinearLayout page(String title, boolean back, View trailing) {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Theme.BACKGROUND);
        root.addView(Ui.navBar(this, title, back, trailing));
        setContentView(root);
        return root;
    }

    /** Override to animate (called ~30×/s while visible). */
    protected void onFrame() { }

    protected boolean wantsFrames() { return false; }

    @Override
    protected void onResume() {
        super.onResume();
        if (wantsFrames()) {
            ticking = true;
            handler.post(frame);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        ticking = false;
        handler.removeCallbacks(frame);
        Prefs.saveEngine(engine);
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && Build.VERSION.SDK_INT >= 19) {
            // IMMERSIVE_STICKY | HIDE_NAVIGATION | FULLSCREEN | LAYOUT_* (literal values: compiled against API 19 semantics)
            getWindow().getDecorView().setSystemUiVisibility(0x1000 | 0x2 | 0x4 | 0x100 | 0x200 | 0x400);
        }
    }
}
