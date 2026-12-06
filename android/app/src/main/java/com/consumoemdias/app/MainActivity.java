package com.consumoemdias.app;

import android.graphics.Color;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import android.view.View;
import android.view.Window;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.content.Intent;
import android.content.SharedPreferences;

import androidx.biometric.BiometricManager;
import androidx.biometric.BiometricPrompt;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.FragmentActivity;

import org.json.JSONObject;

import java.security.KeyStore;
import java.security.SecureRandom;
import java.util.concurrent.Executor;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public class MainActivity extends FragmentActivity {
    private static final String APP_URL =
        "https://script.google.com/macros/s/AKfycbx_j1aSiIxxZqy7qq4JHvso6mY3Xcpa9laHcyzeQ49N6GYQgY1iCXxPzS4TE7jBEm3U/exec";
    private static final String KEY_ALIAS = "MeuConsumoBiometricKeyV1";
    private static final String PREFS_NAME = "meuconsumo_biometric_secure";
    private static final int AUTHENTICATORS = BiometricManager.Authenticators.BIOMETRIC_STRONG;

    private WebView webView;
    private ProgressBar progressBar;
    private TextView errorView;
    private SharedPreferences biometricPrefs;
    private boolean biometricPromptRunning = false;
    private BiometricPrompt activeBiometricPrompt;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        biometricPrefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        Window window = getWindow();
        window.setStatusBarColor(Color.rgb(5, 5, 5));
        window.setNavigationBarColor(Color.rgb(5, 5, 5));

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.rgb(5, 5, 5));

        webView = new WebView(this);
        webView.setBackgroundColor(Color.rgb(5, 5, 5));

        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setLoadsImagesAutomatically(true);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        settings.setSupportMultipleWindows(false);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setBuiltInZoomControls(false);
        settings.setDisplayZoomControls(false);
        settings.setSupportZoom(false);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);

        CookieManager cookies = CookieManager.getInstance();
        cookies.setAcceptCookie(true);
        cookies.setAcceptThirdPartyCookies(webView, true);

        webView.addJavascriptInterface(new BiometricBridge(), "MeuConsumoNative");

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setIndeterminate(false);
        progressBar.setProgressTintList(android.content.res.ColorStateList.valueOf(Color.rgb(241, 45, 53)));
        progressBar.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(Color.DKGRAY));

        errorView = new TextView(this);
        errorView.setTextColor(Color.WHITE);
        errorView.setTextSize(16);
        errorView.setText("Não foi possível carregar o MeuConsumo. Verifique sua internet e toque para tentar novamente.");
        errorView.setGravity(android.view.Gravity.CENTER);
        errorView.setPadding(32, 32, 32, 32);
        errorView.setVisibility(View.GONE);
        errorView.setOnClickListener(v -> loadApp());

        root.addView(webView, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ));
        FrameLayout.LayoutParams progressParams = new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT, 6
        );
        root.addView(progressBar, progressParams);
        root.addView(errorView, new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.MATCH_PARENT
        ));
        setContentView(root);

        webView.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView view, int newProgress) {
                progressBar.setProgress(newProgress);
                progressBar.setVisibility(newProgress >= 100 ? View.GONE : View.VISIBLE);
            }
        });

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                Uri uri = request.getUrl();
                String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase();
                if (host.equals("script.google.com")
                    || host.equals("script.googleusercontent.com")
                    || host.equals("accounts.google.com")) {
                    return false;
                }
                if ("https".equalsIgnoreCase(uri.getScheme())) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, uri));
                    } catch (Exception ignored) { }
                    return true;
                }
                return true;
            }

            @Override
            public void onPageStarted(WebView view, String url, Bitmap favicon) {
                errorView.setVisibility(View.GONE);
                progressBar.setVisibility(View.VISIBLE);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                progressBar.setVisibility(View.GONE);
                CookieManager.getInstance().flush();
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request,
                                        android.webkit.WebResourceError error) {
                if (request.isForMainFrame()) {
                    progressBar.setVisibility(View.GONE);
                    errorView.setVisibility(View.VISIBLE);
                }
            }
        });

        loadApp();
    }

    private void loadApp() {
        errorView.setVisibility(View.GONE);
        progressBar.setVisibility(View.VISIBLE);
        webView.loadUrl(APP_URL);
    }

    private int biometricStatus() {
        return BiometricManager.from(this).canAuthenticate(AUTHENTICATORS);
    }

    private boolean isBiometricAvailable() {
        return biometricStatus() == BiometricManager.BIOMETRIC_SUCCESS;
    }

    private String biometricAvailabilityMessage() {
        int status = biometricStatus();
        if (status == BiometricManager.BIOMETRIC_SUCCESS) {
            return "Leitor de impressão digital pronto para uso.";
        }
        if (status == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED) {
            return "Nenhuma digital está cadastrada no celular. Cadastre uma em Configurações > Segurança > Impressão digital e tente novamente.";
        }
        if (status == BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE) {
            return "Este celular não possui um leitor de impressão digital compatível.";
        }
        if (status == BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE) {
            return "O leitor de impressão digital está temporariamente indisponível. Tente novamente.";
        }
        return "A impressão digital não está disponível neste aparelho.";
    }

    private SecretKey getOrCreateBiometricKey() throws Exception {
        KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
        keyStore.load(null);
        if (keyStore.containsAlias(KEY_ALIAS)) {
            return (SecretKey) keyStore.getKey(KEY_ALIAS, null);
        }

        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        KeyGenParameterSpec.Builder builder = new KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setUserAuthenticationRequired(true)
            .setUserAuthenticationValidityDurationSeconds(-1);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            builder.setInvalidatedByBiometricEnrollment(true);
        }
        generator.init(builder.build());
        return generator.generateKey();
    }

    private Cipher newCipher(int mode, byte[] iv) throws Exception {
        SecretKey key = getOrCreateBiometricKey();
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        if (mode == Cipher.ENCRYPT_MODE) {
            cipher.init(Cipher.ENCRYPT_MODE, key);
        } else {
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(128, iv));
        }
        return cipher;
    }

    private void createAndShowPrompt(String title, Cipher cipher, BiometricPrompt.AuthenticationCallback callback) {
        Executor executor = ContextCompat.getMainExecutor(this);
        activeBiometricPrompt = new BiometricPrompt(this, executor, callback);
        BiometricPrompt.PromptInfo info = new BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle("Confirme usando a impressão digital cadastrada neste celular.")
            .setNegativeButtonText("Usar senha do aplicativo")
            .setAllowedAuthenticators(AUTHENTICATORS)
            .build();
        activeBiometricPrompt.authenticate(info, new BiometricPrompt.CryptoObject(cipher));
    }

    private void beginBiometricEnrollment() {
        if (biometricPromptRunning) return;
        if (!isBiometricAvailable()) {
            notifyJavascript("onNativeBiometricError", biometricAvailabilityMessage());
            return;
        }

        try {
            byte[] secret = new byte[32];
            new SecureRandom().nextBytes(secret);
            final String secretText = Base64.encodeToString(secret, Base64.NO_WRAP);
            final Cipher cipher = newCipher(Cipher.ENCRYPT_MODE, null);
            biometricPromptRunning = true;

            createAndShowPrompt("Ativar impressão digital", cipher, new BiometricPrompt.AuthenticationCallback() {
                @Override
                public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                    biometricPromptRunning = false;
                    activeBiometricPrompt = null;
                    try {
                        Cipher authenticatedCipher = result.getCryptoObject().getCipher();
                        byte[] encrypted = authenticatedCipher.doFinal(secret);
                        biometricPrefs.edit()
                            .putString("secret_iv", Base64.encodeToString(authenticatedCipher.getIV(), Base64.NO_WRAP))
                            .putString("secret_data", Base64.encodeToString(encrypted, Base64.NO_WRAP))
                            .putBoolean("enabled", true)
                            .apply();
                        notifyJavascript("onNativeBiometricSecretCreated", secretText);
                    } catch (Exception e) {
                        clearLocalBiometric();
                        notifyJavascript("onNativeBiometricError", "Não foi possível proteger a autorização biométrica. Tente novamente.");
                    }
                }

                @Override
                public void onAuthenticationError(int errorCode, CharSequence errString) {
                    biometricPromptRunning = false;
                    activeBiometricPrompt = null;
                    notifyJavascript("onNativeBiometricError", errString == null ? "Autenticação cancelada." : errString.toString());
                }
            });
        } catch (Exception e) {
            biometricPromptRunning = false;
            activeBiometricPrompt = null;
            notifyJavascript("onNativeBiometricError", "Não foi possível preparar a impressão digital neste aparelho.");
        }
    }

    private void beginBiometricUnlock() {
        if (biometricPromptRunning) return;
        if (!isBiometricAvailable()) {
            notifyJavascript("onNativeBiometricError", biometricAvailabilityMessage());
            return;
        }

        String ivText = biometricPrefs.getString("secret_iv", "");
        String dataText = biometricPrefs.getString("secret_data", "");
        if (!biometricPrefs.getBoolean("enabled", false) || ivText.isEmpty() || dataText.isEmpty()) {
            notifyJavascript("onNativeBiometricError", "A digital ainda não foi ativada. Entre com sua senha e cadastre-a em Segurança.");
            return;
        }

        try {
            final byte[] iv = Base64.decode(ivText, Base64.NO_WRAP);
            final byte[] encrypted = Base64.decode(dataText, Base64.NO_WRAP);
            final Cipher cipher = newCipher(Cipher.DECRYPT_MODE, iv);
            biometricPromptRunning = true;

            createAndShowPrompt("Desbloquear MeuConsumo", cipher, new BiometricPrompt.AuthenticationCallback() {
                @Override
                public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                    biometricPromptRunning = false;
                    activeBiometricPrompt = null;
                    try {
                        Cipher authenticatedCipher = result.getCryptoObject().getCipher();
                        byte[] secret = authenticatedCipher.doFinal(encrypted);
                        notifyJavascript("onNativeBiometricSecret", Base64.encodeToString(secret, Base64.NO_WRAP));
                    } catch (Exception e) {
                        clearLocalBiometric();
                        notifyJavascript("onNativeBiometricError", "A digital cadastrada foi alterada. Entre com sua senha e ative a digital novamente.");
                    }
                }

                @Override
                public void onAuthenticationError(int errorCode, CharSequence errString) {
                    biometricPromptRunning = false;
                    activeBiometricPrompt = null;
                    notifyJavascript("onNativeBiometricError", errString == null ? "Autenticação cancelada." : errString.toString());
                }
            });
        } catch (android.security.keystore.KeyPermanentlyInvalidatedException e) {
            clearLocalBiometric();
            notifyJavascript("onNativeBiometricError", "A digital cadastrada no celular foi alterada. Entre com sua senha e ative-a novamente.");
        } catch (Exception e) {
            clearLocalBiometric();
            notifyJavascript("onNativeBiometricError", "Não foi possível usar a digital. Entre com sua senha e cadastre-a novamente.");
        }
    }

    private void clearLocalBiometric() {
        biometricPrefs.edit().clear().apply();
        try {
            KeyStore keyStore = KeyStore.getInstance("AndroidKeyStore");
            keyStore.load(null);
            if (keyStore.containsAlias(KEY_ALIAS)) keyStore.deleteEntry(KEY_ALIAS);
        } catch (Exception ignored) { }
    }

    private void notifyJavascript(String callback, String value) {
        runOnUiThread(() -> {
            if (webView == null) return;
            String quoted = JSONObject.quote(value == null ? "" : value);
            webView.evaluateJavascript(
                "if (typeof window." + callback + " === 'function') window." + callback + "(" + quoted + ");",
                null
            );
        });
    }

    private final class BiometricBridge {
        @JavascriptInterface
        public boolean isAvailable() {
            return isBiometricAvailable();
        }

        @JavascriptInterface
        public boolean isEnabled() {
            return biometricPrefs != null
                && biometricPrefs.getBoolean("enabled", false)
                && !biometricPrefs.getString("secret_data", "").isEmpty();
        }

        @JavascriptInterface
        public String availabilityMessage() {
            return biometricAvailabilityMessage();
        }

        @JavascriptInterface
        public void enableBiometric() {
            runOnUiThread(() -> beginBiometricEnrollment());
        }

        @JavascriptInterface
        public void authenticateBiometric() {
            runOnUiThread(() -> beginBiometricUnlock());
        }

        @JavascriptInterface
        public void clearBiometric() {
            runOnUiThread(() -> clearLocalBiometric());
        }
    }

    @Override
    public void onBackPressed() {
        if (webView != null && webView.canGoBack()) {
            webView.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (webView != null) {
            webView.stopLoading();
            webView.removeJavascriptInterface("MeuConsumoNative");
            webView.setWebViewClient(null);
            webView.destroy();
            webView = null;
        }
        activeBiometricPrompt = null;
        super.onDestroy();
    }
}
