package com.bgplayer;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

/**
 * Trình duyệt tối giản cho YouTube / TikTok, tiếp tục phát khi tắt màn hình.
 * Không dùng thư viện ngoài -> APK rất nhỏ, ít tốn RAM.
 */
public class MainActivity extends Activity {

    private static final String YT = "https://m.youtube.com/";
    private static final String TT = "https://www.tiktok.com/";

    // Giả lập "trang luôn đang hiển thị" để YouTube/TikTok không tự tạm dừng.
    private static final String JS_FAKE_VISIBLE =
            "(function(){try{if(window.__bgp)return;window.__bgp=1;var d=document;"
            + "['hidden','webkitHidden'].forEach(function(k){Object.defineProperty(d,k,{get:function(){return false},configurable:true})});"
            + "['visibilityState','webkitVisibilityState'].forEach(function(k){Object.defineProperty(d,k,{get:function(){return 'visible'},configurable:true})});"
            + "var st=function(e){e.stopImmediatePropagation()};"
            + "d.addEventListener('visibilitychange',st,true);"
            + "window.addEventListener('visibilitychange',st,true);"
            + "d.addEventListener('webkitvisibilitychange',st,true);"
            + "d.hasFocus=function(){return true};"
            + "}catch(e){}})();";

    // Ghi nhớ video đang phát trước khi tắt màn hình, rồi phát lại nếu hệ thống làm nó dừng.
    private static final String JS_REMEMBER =
            "window.__wv=[].filter.call(document.querySelectorAll('video'),function(v){return !v.paused&&!v.ended})[0]||null;";
    private static final String JS_RESUME =
            "(function(){var v=window.__wv;if(v&&v.paused&&!v.ended){var p=v.play();if(p&&p.catch)p.catch(function(){})}})();";
    private static final String JS_CLEAR = "window.__wv=null;";

    /** WebView luôn báo "đang hiển thị" cho Chromium, kể cả khi màn hình tắt. */
    static class BgWebView extends WebView {
        BgWebView(Context c) {
            super(c);
        }

        @Override
        protected void onWindowVisibilityChanged(int visibility) {
            if (visibility != View.GONE) {
                super.onWindowVisibilityChanged(View.VISIBLE);
            }
        }
    }

    private BgWebView web;
    private FrameLayout root;
    private LinearLayout main;
    private View customView;
    private WebChromeClient.CustomViewCallback customCb;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable resume = () -> web.evaluateJavascript(JS_RESUME, null);

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);

        root = new FrameLayout(this);
        main = new LinearLayout(this);
        main.setOrientation(LinearLayout.VERTICAL);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(0xFF111111);
        bar.addView(button("YouTube", v -> web.loadUrl(YT)), weight());
        bar.addView(button("TikTok", v -> web.loadUrl(TT)), weight());
        bar.addView(button("←", v -> { if (web.canGoBack()) web.goBack(); }), weight());
        bar.addView(button("Thoát", v -> exit()), weight());

        web = new BgWebView(this);
        setupWebView();

        main.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        main.addView(web, new LinearLayout.LayoutParams(-1, 0, 1f));
        root.addView(main, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }

        Intent svc = new Intent(this, KeepAliveService.class);
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(svc);
        else startService(svc);

        web.loadUrl(YT);
    }

    private Button button(String text, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, -2, 1f);
    }

    private void setupWebView() {
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        // Bỏ dấu hiệu "wv" để các trang không coi đây là WebView nhúng
        s.setUserAgentString(s.getUserAgentString().replace("; wv", ""));

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageStarted(WebView v, String url, Bitmap icon) {
                v.evaluateJavascript(JS_FAKE_VISIBLE, null);
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                v.evaluateJavascript(JS_FAKE_VISIBLE, null);
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                String scheme = r.getUrl().getScheme();
                // http/https mở trong app; intent://, market:// ... bỏ qua
                return !("http".equals(scheme) || "https".equals(scheme));
            }
        });

        // Hỗ trợ nút toàn màn hình của video
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onShowCustomView(View view, CustomViewCallback cb) {
                if (customView != null) {
                    cb.onCustomViewHidden();
                    return;
                }
                customView = view;
                customCb = cb;
                main.setVisibility(View.GONE);
                root.addView(view, new FrameLayout.LayoutParams(-1, -1));
                immersive(true);
            }

            @Override
            public void onHideCustomView() {
                closeCustomView();
            }
        });
    }

    private void closeCustomView() {
        if (customView == null) return;
        root.removeView(customView);
        WebChromeClient.CustomViewCallback cb = customCb;
        customView = null;
        customCb = null;
        main.setVisibility(View.VISIBLE);
        immersive(false);
        if (cb != null) cb.onCustomViewHidden();
    }

    @SuppressWarnings("deprecation")
    private void immersive(boolean on) {
        getWindow().getDecorView().setSystemUiVisibility(on
                ? View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                  | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                : View.SYSTEM_UI_FLAG_VISIBLE);
    }

    private void exit() {
        stopService(new Intent(this, KeepAliveService.class));
        finishAndRemoveTask();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent != null && intent.getBooleanExtra("exit", false)) exit();
    }

    // Lưu ý: cố ý KHÔNG gọi web.onPause()/onResume() để âm thanh không bị dừng.

    @Override
    protected void onPause() {
        super.onPause();
        web.evaluateJavascript(JS_REMEMBER, null);
    }

    @Override
    protected void onStop() {
        super.onStop();
        KeepAliveService.hold(true);
        handler.postDelayed(resume, 800);
        handler.postDelayed(resume, 2500);
    }

    @Override
    protected void onStart() {
        super.onStart();
        KeepAliveService.hold(false);
        handler.removeCallbacks(resume);
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.evaluateJavascript(JS_CLEAR, null);
    }

    @Override
    public void onBackPressed() {
        if (customView != null) {
            closeCustomView();
        } else if (web.canGoBack()) {
            web.goBack();
        } else {
            moveTaskToBack(true); // thu nhỏ, nhạc vẫn chạy
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        stopService(new Intent(this, KeepAliveService.class));
        root.removeAllViews();
        web.destroy();
        super.onDestroy();
    }
}
