package app.oursblanc.ray;

import android.annotation.SuppressLint;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;

import app.oursblanc.ray.ui.Theme;
import app.oursblanc.ray.ui.Ui;

/** Full-screen built-in web view. Back goes back in history, then closes. */
public class WebKioskActivity extends BaseActivity {
    private WebView web;
    private TextView banner;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Theme.BACKGROUND);
        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);
        if (Build.VERSION.SDK_INT >= 17) s.setMediaPlaybackRequiresUserGesture(false);
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                // Tell the user when the page needs Web Audio that this WebView lacks.
                view.loadUrl("javascript:(function(){if(!(window.AudioContext||window.webkitAudioContext))"
                        + "{document.title='__noaudio__';}})()");
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onReceivedTitle(WebView view, String title) {
                if ("__noaudio__".equals(title)) banner.setVisibility(View.VISIBLE);
            }
        });
        root.addView(web, new FrameLayout.LayoutParams(Ui.MATCH, Ui.MATCH));

        banner = Ui.text(this, "This web view has no Web Audio. Install " + (Build.VERSION.SDK_INT >= 16 ? "Firefox 68" : "Firefox 47")
                        + " for sound (Web Apps › Browser).",
                13, Theme.LABEL, false);
        banner.setPadding(Theme.dp(14), Theme.dp(10), Theme.dp(14), Theme.dp(10));
        Ui.setBg(banner, Ui.rounded(Theme.alpha(Theme.ORANGE, 0.92f), 12));
        banner.setVisibility(View.GONE);
        banner.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { banner.setVisibility(View.GONE); }
        });
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Ui.MATCH, Ui.WRAP, Gravity.BOTTOM);
        lp.setMargins(Theme.dp(12), 0, Theme.dp(12), Theme.dp(12));
        root.addView(banner, lp);

        setContentView(root);
        String url = getIntent().getStringExtra("url");
        web.loadUrl(url != null ? url : "https://ours-blanc.app/lab/");
    }

    @Override
    public void onBackPressed() {
        if (web.canGoBack()) web.goBack(); else finish();
    }

    @Override
    protected void onDestroy() {
        // Free the renderer right away; RAM is tight.
        web.stopLoading();
        web.loadUrl("about:blank");
        web.destroy();
        super.onDestroy();
    }
}
