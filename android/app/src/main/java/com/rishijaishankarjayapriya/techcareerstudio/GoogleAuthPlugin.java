package com.rishijaishankarjayapriya.techcareerstudio;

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
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import java.util.concurrent.Executors;

/**
 * Native Google Sign-In via Android Credential Manager (button flow).
 * serverClientId MUST be the Web OAuth client ID. An Android OAuth client
 * (package + Play App Signing SHA-1) must also exist in the same Google
 * Cloud project, one per app, or Google returns "[16] Account reauth
 * failed" (UNREGISTERED_ON_API_CONSOLE in Play services logs).
 * On a reauth failure we clear credential state and retry once, which
 * recovers stale cached-account state; a persistent failure is reported
 * with a plain message, never a silent browser fallback.
 */
@CapacitorPlugin(name = "GoogleAuth")
public class GoogleAuthPlugin extends Plugin {

    @PluginMethod
    public void signIn(PluginCall call) {
        String serverClientId = call.getString("serverClientId");
        String nonceHash = call.getString("nonceHash");
        if (serverClientId == null || serverClientId.isEmpty()
                || serverClientId.contains("REPLACE")) {
            call.reject("Google sign-in is not configured in this build.");
            return;
        }
        attempt(call, serverClientId, nonceHash, false);
    }

    private void attempt(PluginCall call, String serverClientId,
                         String nonceHash, boolean isRetry) {
        GetSignInWithGoogleOption option =
                new GetSignInWithGoogleOption.Builder(serverClientId)
                        .setNonce(nonceHash)
                        .build();
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build();
        CredentialManager manager = CredentialManager.create(getContext());
        manager.getCredentialAsync(
                getActivity(), request, null, Executors.newSingleThreadExecutor(),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse result) {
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
                                call.resolve(ret);
                            } catch (Exception e) {
                                call.reject("Google sign-in failed. Please try again.", e);
                            }
                        } else {
                            call.reject("Google sign-in failed. Please try again.");
                        }
                    }

                    @Override
                    public void onError(GetCredentialException e) {
                        String msg = e.getMessage() == null ? "" : e.getMessage();
                        boolean reauth = msg.contains("reauth") || msg.contains("[16]");
                        if (reauth && !isRetry) {
                            // Stale cached account state: clear and retry once.
                            manager.clearCredentialStateAsync(
                                    new ClearCredentialStateRequest(), null,
                                    Executors.newSingleThreadExecutor(),
                                    new CredentialManagerCallback<Void, ClearCredentialException>() {
                                        @Override
                                        public void onResult(Void r) {
                                            attempt(call, serverClientId, nonceHash, true);
                                        }
                                        @Override
                                        public void onError(ClearCredentialException ce) {
                                            attempt(call, serverClientId, nonceHash, true);
                                        }
                                    });
                            return;
                        }
                        if (reauth || msg.toLowerCase().contains("cancel")) {
                            call.reject("Google sign-in could not verify this account. "
                                    + "Tap Continue with Google again and choose your account.", e);
                        } else if (msg.toLowerCase().contains("no credential")) {
                            call.reject("No Google account found on this phone. "
                                    + "Add a Google account in phone Settings, then try again.", e);
                        } else {
                            call.reject("Google sign-in failed. Check internet and try again.", e);
                        }
                    }
                });
    }
}
