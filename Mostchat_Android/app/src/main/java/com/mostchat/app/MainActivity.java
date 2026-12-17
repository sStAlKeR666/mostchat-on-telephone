package com.mostchat.app;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.PermissionRequest;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class MainActivity extends Activity {
    static {
        System.loadLibrary("mostchat_native");
    }
    public native String nativeGetVersion();

    private WebView webView;
    private NotifyBridge notifyBridge;
    private DeviceIdBridge deviceIdBridge;
    private ValueCallback<Uri[]> fileUploadCallback;
    private boolean isForeground = false;
    private static final int FILE_CHOOSER_REQ = 1001;
    private static final int PERM_REQ = 1002;

    @SuppressLint("SetJavaScriptEnabled")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Window w = getWindow();
        w.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        w.setFlags(
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
        );
        w.setStatusBarColor(Color.parseColor("#050505"));
        w.setNavigationBarColor(Color.parseColor("#050505"));

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            w.addFlags(
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED |
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON |
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            );
        }

        requestRuntimePermissions();
        notifyBridge = new NotifyBridge(this);
        deviceIdBridge = new DeviceIdBridge(this);

        CookieManager.getInstance().setAcceptCookie(true);
        webView = new WebView(this);
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true);
        webView.setBackgroundColor(Color.parseColor("#050505"));
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);

        WebSettings ws = webView.getSettings();
        ws.setJavaScriptEnabled(true);
        ws.setDomStorageEnabled(true);
        ws.setDatabaseEnabled(true);
        ws.setCacheMode(WebSettings.LOAD_NO_CACHE);
        ws.setMediaPlaybackRequiresUserGesture(false);
        ws.setAllowFileAccess(true);
        ws.setAllowFileAccessFromFileURLs(true);
        ws.setAllowUniversalAccessFromFileURLs(true);
        ws.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        ws.setSupportZoom(false);
        ws.setBuiltInZoomControls(false);
        ws.setDisplayZoomControls(false);
        ws.setUseWideViewPort(false);
        ws.setLoadWithOverviewMode(false);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            ws.setOffscreenPreRaster(true);
        }

        webView.addJavascriptInterface(notifyBridge, "MostchatNotify");
        webView.addJavascriptInterface(deviceIdBridge, "MostchatDevice");

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                handleLaunchIntent(getIntent());
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(() -> request.grant(request.getResources()));
            }

            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> filePathCallback, FileChooserParams fileChooserParams) {
                if (fileUploadCallback != null) fileUploadCallback.onReceiveValue(null);
                fileUploadCallback = filePathCallback;
                Intent intent = fileChooserParams.createIntent();
                try {
                    startActivityForResult(intent, FILE_CHOOSER_REQ);
                } catch (Exception e) {
                    fileUploadCallback = null;
                    Toast.makeText(MainActivity.this, "Не удалось открыть выбор файла", Toast.LENGTH_SHORT).show();
                    return false;
                }
                return true;
            }
        });

        setContentView(webView);
        webView.loadUrl("file:///android_asset/web/index.html");
    }

    private void requestRuntimePermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            List<String> perms = new ArrayList<>();
            perms.add(Manifest.permission.RECORD_AUDIO);
            perms.add(Manifest.permission.CAMERA);
            if (Build.VERSION.SDK_INT >= 33) {
                perms.add("android.permission.POST_NOTIFICATIONS");
            }
            List<String> need = new ArrayList<>();
            for (String p : perms) {
                if (checkSelfPermission(p) != PackageManager.PERMISSION_GRANTED) {
                    need.add(p);
                }
            }
            if (!need.isEmpty()) {
                requestPermissions(need.toArray(new String[0]), PERM_REQ);
            }
        }
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleLaunchIntent(intent);
    }

    private void handleLaunchIntent(Intent intent) {
        if (intent == null || webView == null) return;
        String callUid = intent.getStringExtra("incoming_call_from_uid");
        if (callUid != null && !callUid.isEmpty()) {
            String callRoom = intent.getStringExtra("incoming_call_room");
            String callName = intent.getStringExtra("incoming_call_name");
            intent.removeExtra("incoming_call_from_uid");
            try {
                JSONObject o = new JSONObject();
                o.put("room", callRoom != null ? callRoom : "");
                o.put("from_uid", callUid);
                o.put("from_name", callName != null ? callName : "Собеседник");
                String js = "if(typeof window._mcShowIncomingCall==='function')window._mcShowIncomingCall(" + o.toString() + ");";
                webView.evaluateJavascript(js, null);
            } catch (Exception ignored) {}
            return;
        }
        String openRoom = intent.getStringExtra("open_room");
        if (openRoom != null && !openRoom.isEmpty()) {
            intent.removeExtra("open_room");
            String safeRoom = JSONObject.quote(openRoom);
            String js = "if(typeof window._mcOpenRoomById==='function')window._mcOpenRoomById(" + safeRoom + ");";
            webView.evaluateJavascript(js, null);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        isForeground = true;
        if (webView != null) {
            webView.onResume();
            webView.resumeTimers();
            webView.evaluateJavascript("window._mcAppForeground=true;", null);
        }
    }

    @Override
    protected void onPause() {
        isForeground = false;
        if (webView != null) {
            webView.evaluateJavascript("window._mcAppForeground=false;", null);
            // Keep JS timers alive so incoming messages & calls continue notifying in background
            webView.onResume();
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (notifyBridge != null) {
            notifyBridge.cancelCall();
        }
        if (webView != null) {
            webView.stopLoading();
            webView.destroy();
            webView = null;
        }
        super.onDestroy();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQ && fileUploadCallback != null) {
            Uri[] results = WebChromeClient.FileChooserParams.parseResult(resultCode, data);
            fileUploadCallback.onReceiveValue(results);
            fileUploadCallback = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null) {
            webView.evaluateJavascript(
                    "(function(){ return (typeof window.mcBack === 'function' && window.mcBack()) ? 'handled' : 'exit'; })()",
                    val -> {
                        if (val != null && val.contains("handled")) return;
                        runOnUiThread(MainActivity.super::onBackPressed);
                    }
            );
        } else {
            super.onBackPressed();
        }
    }
}
