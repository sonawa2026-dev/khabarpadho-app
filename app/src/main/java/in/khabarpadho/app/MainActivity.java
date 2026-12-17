package in.khabarpadho.app;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build; 
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.ValueCallback;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;
import androidx.webkit.WebViewAssetLoader;
import com.google.firebase.messaging.FirebaseMessaging;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONObject;

public class MainActivity extends Activity {
    static final String HOME = "https://appassets.androidplatform.net/assets/index.html";
    static final String ASSET_HOST = "appassets.androidplatform.net";
    static final String SITE = "khabarpadho.in"; // sirf isi website se khabarein layi ja sakti hain
    static final int MAX_BYTES = 4000000;
    WebView w;

    static boolean siteHost(String h) {
        return h != null && (h.equals(SITE) || h.endsWith("." + SITE));
    }

    class Bridge {
        @JavascriptInterface
        public void get(final String u, final String cb) {
            // callback ka naam sirf akshar/ank/underscore ho sakta hai (code ghusane se bachav)
            if (u == null || cb == null || !cb.matches("[A-Za-z0-9_]{1,64}")) return;
            new Thread(new Runnable() {
                public void run() {
                    String r = "";
                    HttpURLConnection c = null;
                    try {
                        Uri p = Uri.parse(u);
                        if ("https".equals(p.getScheme()) && siteHost(p.getHost())) {
                            c = (HttpURLConnection) new URL(u).openConnection();
                            c.setConnectTimeout(15000);
                            c.setReadTimeout(25000);
                            c.setRequestProperty("User-Agent", "Mozilla/5.0 KhabarPadhoApp");
                            c.setRequestProperty("Accept", "application/json");
                            if (c.getResponseCode() == 200 && siteHost(c.getURL().getHost())) {
                                InputStream in = c.getInputStream();
                                ByteArrayOutputStream bo = new ByteArrayOutputStream();
                                byte[] buf = new byte[8192];
                                int n;
                                int total = 0;
                                while ((n = in.read(buf)) != -1) {
                                    total += n;
                                    if (total > MAX_BYTES) throw new IOException("too big");
                                    bo.write(buf, 0, n);
                                }
                                r = new String(bo.toByteArray(), "UTF-8");
                            }
                        }
                    } catch (Exception e) {
                        r = "";
                    } finally {
                        if (c != null) c.disconnect();
                    }
                    final String o = JSONObject.quote(r);
                    runOnUiThread(new Runnable() {
                        public void run() {
                            if (w != null && !isFinishing()) w.evaluateJavascript(cb + "(" + o + ")", null);
                        }
                    });
                }
            }).start();
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#101C3A"));
        setContentView(root);
        try {
            w = new WebView(this);
        } catch (Throwable t) {
            // kuch phone par WebView band/adhura hota hai; tab ऐप band hone ke bajay sandesh dikhayein
            w = null;
            showNoWebView(root);
            return;
        }
        w.setBackgroundColor(Color.parseColor("#101C3A"));
        root.addView(w, new FrameLayout.LayoutParams(-1, -1));
        root.setOnApplyWindowInsetsListener(new View.OnApplyWindowInsetsListener() {
            public WindowInsets onApplyWindowInsets(View v, WindowInsets in) {
                int l, t, r, bt;
                if (Build.VERSION.SDK_INT >= 30) {
                    android.graphics.Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
                    l = i.left; t = i.top; r = i.right; bt = i.bottom;
                } else {
                    l = in.getSystemWindowInsetLeft(); t = in.getSystemWindowInsetTop();
                    r = in.getSystemWindowInsetRight(); bt = in.getSystemWindowInsetBottom();
                }
                v.setPadding(l, t, r, bt);
                return in;
            }
        });
        final WebViewAssetLoader loader = new WebViewAssetLoader.Builder()
                .addPathHandler("/assets/", new WebViewAssetLoader.AssetsPathHandler(this)).build();
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        s.setAllowContentAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        w.addJavascriptInterface(new Bridge(), "Android");
        w.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) {
                return loader.shouldInterceptRequest(r.getUrl());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest r) {
                Uri u = r.getUrl();
                if ("https".equals(u.getScheme()) && ASSET_HOST.equals(u.getHost())) return false;
                openOutside(u);
                return true;
            }

            @Override
            public boolean onRenderProcessGone(WebView v, RenderProcessGoneDetail d) {
                // WebView ka process mar jaye to ऐप crash na ho, page dobara bana len
                runOnUiThread(new Runnable() {
                    public void run() {
                        recreate();
                    }
                });
                return true;
            }
        });
        w.loadUrl(HOME);

        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel("news", "ताज़ा खबरें", NotificationManager.IMPORTANCE_HIGH);
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(ch);
        }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
        try {
            FirebaseMessaging.getInstance().subscribeToTopic("news");
        } catch (Throwable e) {
            // google-services.json ke bina Firebase band rehta hai; ऐप phir bhi chalta hai
        }
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_DEFAULT, new OnBackInvokedCallback() {
                public void onBackInvoked() {
                    goBack();
                }
            });
        }
    }

    void showNoWebView(FrameLayout root) {
        TextView t = new TextView(this);
        t.setText("ऐप चलाने के लिए 'Android System WebView' चाहिए।\nकृपया Play Store में उसे अपडेट करें और ऐप दोबारा खोलें।");
        t.setTextColor(Color.WHITE);
        t.setTextSize(18);
        t.setGravity(Gravity.CENTER);
        t.setPadding(48, 48, 48, 48);
        root.addView(t, new FrameLayout.LayoutParams(-1, -1));
    }

    void openOutside(Uri u) {
        String sc = u.getScheme();
        if (sc == null) return;
        if (!(sc.equals("https") || sc.equals("http") || sc.equals("tel") || sc.equals("mailto") || sc.equals("sms") || sc.equals("whatsapp"))) return;
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, u));
        } catch (ActivityNotFoundException e) {
            // koi ऐप ya browser nahi mila; kuch na karein
        }
    }

    void goBack() {
        if (w == null) {
            finish();
            return;
        }
        w.evaluateJavascript("(window.kpBack&&kpBack())?'1':'0'", new ValueCallback<String>() {
            public void onReceiveValue(String v) {
                if (v == null || !v.contains("1")) finish();
            }
        });
    }

    @Override
    public void onBackPressed() {
        goBack();
    }

    @Override
    protected void onPause() {
        if (w != null) w.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (w != null) w.onResume();
    }

    @Override
    protected void onDestroy() {
        if (w != null) {
            ViewGroup p = (ViewGroup) w.getParent();
            if (p != null) p.removeView(w);
            w.destroy();
            w = null;
        }
        super.onDestroy();
    }
}
