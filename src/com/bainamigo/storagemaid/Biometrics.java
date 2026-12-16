package com.bainamigo.storagemaid;

import android.app.Activity;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.CancellationSignal;

import java.util.concurrent.Executor;

/** Asks for a strong biometric (fingerprint) before a risky action. No PIN fallback. */
public final class Biometrics {
    public interface Callback {
        void onApproved();
        void onDenied(String why);
    }

    private Biometrics() {}

    public static void require(Activity a, String title, String subtitle, final Callback cb) {
        if (Build.VERSION.SDK_INT < 28) {
            cb.onDenied("Biometric approval needs Android 9 or newer.");
            return;
        }
        if (Build.VERSION.SDK_INT >= 30) {
            BiometricManager bm = a.getSystemService(BiometricManager.class);
            int r = bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG);
            if (r == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED) {
                cb.onDenied("No fingerprint is enrolled. Add one in Settings, Biometrics and security.");
                return;
            }
            if (r != BiometricManager.BIOMETRIC_SUCCESS) {
                cb.onDenied("Strong biometrics are not available on this phone right now.");
                return;
            }
        }
        final boolean[] done = {false};
        Executor ex = a.getMainExecutor();
        BiometricPrompt.Builder b = new BiometricPrompt.Builder(a)
                .setTitle(title)
                .setSubtitle(subtitle)
                .setNegativeButton("Cancel", ex, (d, w) -> finish(done, cb, false, "Cancelled."));
        if (Build.VERSION.SDK_INT >= 30) {
            b.setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG);
        }
        b.build().authenticate(new CancellationSignal(), ex, new BiometricPrompt.AuthenticationCallback() {
            @Override
            public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result) {
                finish(done, cb, true, null);
            }

            @Override
            public void onAuthenticationError(int code, CharSequence msg) {
                finish(done, cb, false, String.valueOf(msg));
            }
        });
    }

    private static void finish(boolean[] done, Callback cb, boolean ok, String why) {
        if (done[0]) return;
        done[0] = true;
        if (ok) cb.onApproved(); else cb.onDenied(why);
    }
}
