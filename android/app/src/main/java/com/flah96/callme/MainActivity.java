package com.flah96.callme;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.webkit.PermissionRequest;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.firebase.messaging.FirebaseMessaging;

public class MainActivity extends AppCompatActivity {

    private WebView webView;
    private static final String APP_URL = "https://flah96.github.io/callme/";
    private String currentFcmToken = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        requestRuntimePermissions();

        webView = findViewById(R.id.webview);
        MyFirebaseMessagingService.targetWebView = webView;

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                sendTokenToWebView();
            }
        });

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onPermissionRequest(final PermissionRequest request) {
                runOnUiThread(() -> request.grant(request.getResources()));
            }
        });

        fetchFcmToken();
        webView.loadUrl(APP_URL);
    }

    private void fetchFcmToken() {
        FirebaseMessaging.getInstance().getToken()
                .addOnCompleteListener(task -> {
                    if (!task.isSuccessful()) {
                        Log.w("FCM", "Fetching FCM registration token failed", task.getException());
                        return;
                    }
                    currentFcmToken = task.getResult();
                    MyFirebaseMessagingService.latestToken = currentFcmToken;
                    sendTokenToWebView();
                });
    }

    private void sendTokenToWebView() {
        String tokenToSend = (currentFcmToken != null && !currentFcmToken.isEmpty())
                ? currentFcmToken
                : MyFirebaseMessagingService.latestToken;

        if (webView != null && tokenToSend != null && !tokenToSend.isEmpty()) {
            String safeToken = tokenToSend.replace("\\", "\\\\").replace("'", "\\'");
            String js = "window.androidFcmToken = '" + safeToken + "';" +
                        "window.__PENDING_FCM_TOKEN__ = '" + safeToken + "';" +
                        "try { localStorage.setItem('fcm_token', '" + safeToken + "'); } catch (e) {}" +
                        "try { localStorage.setItem('callme_fcm_token', '" + safeToken + "'); } catch (e) {}" +
                        "if (typeof window.receiveFcmToken === 'function') { window.receiveFcmToken('" + safeToken + "'); }" +
                        "if (typeof onAndroidFcmToken === 'function') { onAndroidFcmToken('" + safeToken + "'); }";
            webView.post(() -> webView.evaluateJavascript(js, null));
        }
    }

    private void requestRuntimePermissions() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.RECORD_AUDIO}, 101);
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this,
                        new String[]{Manifest.permission.POST_NOTIFICATIONS}, 102);
            }
        }
    }

    @Override
    protected void onDestroy() {
        if (MyFirebaseMessagingService.targetWebView == webView) {
            MyFirebaseMessagingService.targetWebView = null;
        }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }
}
