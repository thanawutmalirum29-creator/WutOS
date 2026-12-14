package dev.wut.os;

import android.annotation.TargetApi;
import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Intent;
import android.hardware.biometrics.BiometricManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.CancellationSignal;

/** User-initiated system confirmation on an unlocked phone. No credential UI or secrets here. */
final class LockAuth {
    static final int CONFIRM = 372;
    private final Activity activity;
    private final Result result;
    private CancellationSignal cancel;
    private long legacyTicket = -1;

    interface Result { void confirmed(long ticket, boolean success); }

    LockAuth(Activity activity, Result result) {
        this.activity = activity;
        this.result = result;
    }

    @SuppressWarnings("deprecation")
    void test(long ticket) {
        String title = activity.getString(R.string.lock_auth);
        String detail = activity.getString(R.string.lock_auth_detail);
        if (Build.VERSION.SDK_INT >= 30) {
            cancel = new CancellationSignal();
            AndroidR.show(activity, title, detail, cancel, ticket, result);
        } else {
            KeyguardManager manager = activity.getSystemService(KeyguardManager.class);
            Intent intent = manager.createConfirmDeviceCredentialIntent(title, detail);
            if (intent == null) {
                result.confirmed(ticket, false);
                return;
            }
            legacyTicket = ticket;
            activity.startActivityForResult(intent, CONFIRM);
        }
    }

    void onLegacyResult(int code) {
        long ticket = legacyTicket;
        legacyTicket = -1;
        if (ticket >= 0) result.confirmed(ticket, code == Activity.RESULT_OK);
    }

    void cancel() {
        legacyTicket = -1;
        if (cancel != null) cancel.cancel();
        cancel = null;
    }

    @TargetApi(30)
    private static final class AndroidR {
        static void show(Activity activity, String title, String detail, CancellationSignal cancel,
                         long ticket, Result result) {
            int allowed = BiometricManager.Authenticators.BIOMETRIC_STRONG
                    | BiometricManager.Authenticators.DEVICE_CREDENTIAL;
            BiometricPrompt prompt = new BiometricPrompt.Builder(activity)
                    .setTitle(title)
                    .setDescription(detail)
                    .setAllowedAuthenticators(allowed)
                    .build();
            prompt.authenticate(cancel, activity.getMainExecutor(),
                    new BiometricPrompt.AuthenticationCallback() {
                        @Override public void onAuthenticationSucceeded(
                                BiometricPrompt.AuthenticationResult ignored) {
                            result.confirmed(ticket, true);
                        }

                        @Override public void onAuthenticationError(int code, CharSequence message) {
                            result.confirmed(ticket, false);
                        }
                    });
        }
    }
}
