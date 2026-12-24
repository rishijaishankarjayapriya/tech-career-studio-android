package com.rishijaishankarjayapriya.techcareerstudio;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.IntentSender;
import android.util.Log;
import androidx.core.content.ContextCompat;
import androidx.credentials.ClearCredentialStateRequest;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.ClearCredentialException;
import androidx.credentials.exceptions.GetCredentialException;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.google.android.gms.auth.api.identity.AuthorizationClient;
import com.google.android.gms.auth.api.identity.AuthorizationRequest;
import com.google.android.gms.auth.api.identity.AuthorizationResult;
import com.google.android.gms.auth.api.identity.Identity;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.common.api.Scope;
import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import java.util.Arrays;
import java.util.concurrent.Executor;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Native Google Sign-In via Android Credential Manager, with an
 * AuthorizationClient reauthorization fallback. Virelion Technologies only.
 *
 * serverClientId MUST be the Web OAuth client ID. An Android OAuth client
 * (package + Play App Signing SHA-1) must also exist in the same Google
 * Cloud project. Both were verified for this app, and the consent screen
 * is in production, yet other apps on the same phone still fail with
 * [16] / NoCredential -- so this build treats the failure as a device /
 * account-state problem to recover from, not a config problem to assume.
 *
 * Stage chain (each stage runs ONLY if the previous one failed; a true
 * user cancel stops the chain immediately, no picker nagging):
 *   A. GetSignInWithGoogleOption -- Android's documented explicit
 *      "Continue with Google" button flow.
 *   B. clearCredentialState once, then GetGoogleIdOption with
 *      filterByAuthorizedAccounts=false.
 *   C. AuthorizationClient.authorize(openid/email/profile). This is
 *      Google's documented authorization API: it can show the account /
 *      consent / reauthentication resolution UI that Credential Manager
 *      failed to show for a stale account. Its access token / auth code
 *      are DISCARDED -- never sent to JS, never stored. Authorization
 *      alone cannot produce the ID token Supabase needs, so it is used
 *      only to repair account state.
 *   D. GetSignInWithGoogleOption once more, same nonceHash, to obtain
 *      the ID token for Supabase signInWithIdToken (raw nonce stays in
 *      JS, unchanged).
 *
 * Root-cause bug fixed here: Play services reports "[16] Account reauth
 * failed" with type TYPE_USER_CANCELED. The previous build checked
 * isCancel() FIRST, so a [16] was misread as "user cancelled" and the
 * fallback never ran. Reauth / NoCredential markers are now checked
 * BEFORE cancel, and only a cancel with no error markers stops the chain.
 *
 * Every failure carries a visible diagnostic chain, e.g.
 * "Google sign-in failed. Code: A=[16]USER_CANCELED B=NO_CREDENTIAL
 *  C=OK D=[16]USER_CANCELED -- screenshot this code and send it to support."
 * The web layer shows the reject message verbatim under the button.
 * Never a silent browser fallback. Staff login and payment untouched.
 */
@CapacitorPlugin(name = "GoogleAuth", requestCodes = {GoogleAuthPlugin.AUTH_REQUEST_CODE})
public class GoogleAuthPlugin extends Plugin {

    static final int AUTH_REQUEST_CODE = 49321;
    private static final String TAG = "VirelionGoogleAuth";
    private static final Pattern BRACKET_CODE = Pattern.compile("\\[(\\d+)\\]");

    /** One in-flight sign-in attempt; guards against double resolve/reject. */
    private static final class Attempt {
        final PluginCall call;
        final String serverClientId;
        final String nonceHash;
        final StringBuilder diag = new StringBuilder();
        boolean finished;

        Attempt(PluginCall call, String serverClientId, String nonceHash) {
            this.call = call;
            this.serverClientId = serverClientId;
            this.nonceHash = nonceHash;
        }

        void note(String stage, String detail) {
            if (diag.length() > 0) diag.append(' ');
            diag.append(stage).append('=').append(detail);
            Log.w(TAG, "stage " + stage + ": " + detail);
        }

        String diagText() {
            return diag.length() == 0 ? "none" : diag.toString();
        }
    }

    private Attempt pendingAuthorization;

    @PluginMethod
    public void signIn(PluginCall call) {
        String serverClientId = call.getString("serverClientId");
        String nonceHash = call.getString("nonceHash");
        if (serverClientId == null || serverClientId.isEmpty()
                || serverClientId.contains("REPLACE")) {
            call.reject("Google sign-in is not configured in this build. Code: CONFIG");
            return;
        }
        if (getActivity() == null) {
            call.reject("Google sign-in failed. Code: NO_ACTIVITY");
            return;
        }
        Attempt attempt = new Attempt(call, serverClientId, nonceHash);
        attemptButton(attempt, "A", () -> clearThenGoogleId(attempt));
    }

    private Executor mainExecutor() {
        return ContextCompat.getMainExecutor(getActivity());
    }

    private CredentialManager manager() {
        // Activity context: Android docs warn an app context can give
        // undefined system-UI launching behaviour for Credential Manager.
        return CredentialManager.create(getActivity());
    }

    /** Stage A / D: explicit Sign in with Google button flow. */
    private void attemptButton(Attempt attempt, String stage, Runnable onFailure) {
        GetSignInWithGoogleOption option =
                new GetSignInWithGoogleOption.Builder(attempt.serverClientId)
                        .setNonce(attempt.nonceHash)
                        .build();
        getCredential(attempt, stage, option, onFailure);
    }

    /** Stage B: clear stale credential state, then unfiltered picker. */
    private void clearThenGoogleId(Attempt attempt) {
        manager().clearCredentialStateAsync(
                new ClearCredentialStateRequest(), null, mainExecutor(),
                new CredentialManagerCallback<Void, ClearCredentialException>() {
                    @Override
                    public void onResult(Void r) {
                        attemptGoogleId(attempt);
                    }

                    @Override
                    public void onError(ClearCredentialException ce) {
                        attempt.note("B-clear", shortType(ce.getType()));
                        attemptGoogleId(attempt);
                    }
                });
    }

    private void attemptGoogleId(Attempt attempt) {
        GetGoogleIdOption option = new GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(attempt.serverClientId)
                .setAutoSelectEnabled(false)
                .setNonce(attempt.nonceHash)
                .build();
        getCredential(attempt, "B", option, () -> attemptAuthorization(attempt));
    }

    private void getCredential(Attempt attempt, String stage, Object option,
                               Runnable onFailure) {
        GetCredentialRequest.Builder builder = new GetCredentialRequest.Builder();
        if (option instanceof GetSignInWithGoogleOption) {
            builder.addCredentialOption((GetSignInWithGoogleOption) option);
        } else {
            builder.addCredentialOption((GetGoogleIdOption) option);
        }
        manager().getCredentialAsync(
                getActivity(), builder.build(), null, mainExecutor(),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse result) {
                        resolveToken(attempt, result);
                    }

                    @Override
                    public void onError(GetCredentialException e) {
                        attempt.note(stage, describe(e));
                        if (isTrueCancel(e)) {
                            rejectCancelled(attempt);
                        } else if (onFailure != null) {
                            onFailure.run();
                        } else {
                            rejectFinal(attempt, e);
                        }
                    }
                });
    }

    /**
     * Stage C: AuthorizationClient. Forces Google's own account /
     * consent / reauth resolution for the minimal sign-in scopes, then
     * stage D retries Credential Manager for the actual ID token.
     */
    private void attemptAuthorization(Attempt attempt) {
        AuthorizationRequest request = AuthorizationRequest.builder()
                .setRequestedScopes(Arrays.asList(
                        new Scope("openid"),
                        new Scope("https://www.googleapis.com/auth/userinfo.email"),
                        new Scope("https://www.googleapis.com/auth/userinfo.profile")))
                .build();
        AuthorizationClient client = Identity.getAuthorizationClient(getActivity());
        client.authorize(request)
                .addOnSuccessListener(result -> {
                    if (result.hasResolution() && result.getPendingIntent() != null) {
                        launchAuthorizationResolution(attempt, result.getPendingIntent());
                    } else {
                        // Already authorized; token/code intentionally discarded.
                        attempt.note("C", "OK");
                        attemptButton(attempt, "D", null);
                    }
                })
                .addOnFailureListener(e -> {
                    attempt.note("C", describeApi(e));
                    // Still try the button once: authorize can fail for
                    // reasons the button flow does not share.
                    attemptButton(attempt, "D", null);
                });
    }

    private void launchAuthorizationResolution(Attempt attempt, PendingIntent pendingIntent) {
        pendingAuthorization = attempt;
        try {
            getActivity().startIntentSenderForResult(
                    pendingIntent.getIntentSender(), AUTH_REQUEST_CODE, null, 0, 0, 0);
        } catch (IntentSender.SendIntentException e) {
            pendingAuthorization = null;
            attempt.note("C", "SEND_INTENT_FAILED");
            attemptButton(attempt, "D", null);
        }
    }

    @Override
    @SuppressWarnings("deprecation") // Capacitor legacy request-code routing
    protected void handleOnActivityResult(int requestCode, int resultCode, Intent data) {
        super.handleOnActivityResult(requestCode, resultCode, data);
        if (requestCode != AUTH_REQUEST_CODE || pendingAuthorization == null) return;
        Attempt attempt = pendingAuthorization;
        pendingAuthorization = null;
        if (attempt.finished) return;
        if (resultCode == Activity.RESULT_OK) {
            try {
                // Parse only to confirm success; discard token/code.
                AuthorizationResult result = Identity
                        .getAuthorizationClient(getActivity())
                        .getAuthorizationResultFromIntent(data);
                attempt.note("C", result.hasResolution() ? "RESOLUTION_AGAIN" : "OK");
            } catch (ApiException e) {
                attempt.note("C", describeApi(e));
            }
            attemptButton(attempt, "D", null);
        } else {
            // User backed out of Google's consent/account UI: respect it.
            attempt.note("C", "CANCELLED");
            rejectCancelled(attempt);
        }
    }

    private void resolveToken(Attempt attempt, GetCredentialResponse result) {
        if (attempt.finished) return;
        Credential credential = result.getCredential();
        if (credential instanceof CustomCredential
                && GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                        .equals(credential.getType())) {
            try {
                GoogleIdTokenCredential token =
                        GoogleIdTokenCredential.createFrom(credential.getData());
                JSObject ret = new JSObject();
                ret.put("idToken", token.getIdToken());
                ret.put("email", token.getId());
                ret.put("displayName", token.getDisplayName());
                attempt.finished = true;
                attempt.call.resolve(ret);
            } catch (Exception e) {
                attempt.note("TOKEN", e.getClass().getSimpleName());
                rejectFinal(attempt, e);
            }
        } else {
            attempt.note("TOKEN", "UNEXPECTED_CREDENTIAL");
            rejectFinal(attempt, null);
        }
    }

    private void rejectCancelled(Attempt attempt) {
        if (attempt.finished) return;
        attempt.finished = true;
        attempt.call.reject("Google sign-in cancelled. Code: " + attempt.diagText());
    }

    private void rejectFinal(Attempt attempt, Exception cause) {
        if (attempt.finished) return;
        attempt.finished = true;
        String message = "Google sign-in failed. Check internet and the Google "
                + "account in phone Settings, then tap Continue with Google again. "
                + "Code: " + attempt.diagText()
                + " -- screenshot this code and send it to support.";
        if (cause != null) {
            attempt.call.reject(message, cause);
        } else {
            attempt.call.reject(message);
        }
    }

    // --- error classification: reauth/NoCredential BEFORE cancel ---

    private boolean isReauth(GetCredentialException e) {
        String msg = e.getMessage() == null ? "" : e.getMessage().toLowerCase();
        return msg.contains("reauth") || msg.contains("[16]");
    }

    private boolean isNoCredential(GetCredentialException e) {
        String msg = e.getMessage() == null ? "" : e.getMessage().toLowerCase();
        String type = e.getType() == null ? "" : e.getType();
        return type.contains("NO_CREDENTIAL") || msg.contains("no credential")
                || msg.contains("no credentials");
    }

    /**
     * True only for a genuine user cancel. "[16] Account reauth failed"
     * arrives typed as USER_CANCELED and must NOT count as a cancel,
     * otherwise the fallback chain never runs (the previous bug).
     */
    private boolean isTrueCancel(GetCredentialException e) {
        if (isReauth(e) || isNoCredential(e)) return false;
        String type = e.getType() == null ? "" : e.getType();
        return type.contains("USER_CANCELED");
    }

    private String describe(GetCredentialException e) {
        StringBuilder sb = new StringBuilder();
        String msg = e.getMessage() == null ? "" : e.getMessage();
        Matcher m = BRACKET_CODE.matcher(msg);
        if (m.find()) sb.append('[').append(m.group(1)).append(']');
        sb.append(shortType(e.getType()));
        if (isNoCredential(e) && !sb.toString().contains("NO_CREDENTIAL")) {
            sb.append("/NO_CREDENTIAL");
        }
        return sb.toString();
    }

    private String describeApi(Exception e) {
        if (e instanceof ApiException) {
            return "API_" + ((ApiException) e).getStatusCode();
        }
        return e.getClass().getSimpleName();
    }

    private String shortType(String type) {
        if (type == null || type.isEmpty()) return "UNKNOWN";
        int dot = type.lastIndexOf('.');
        String tail = dot >= 0 ? type.substring(dot + 1) : type;
        return tail.replace("TYPE_", "").replace("ERROR_TYPE_", "");
    }
}
