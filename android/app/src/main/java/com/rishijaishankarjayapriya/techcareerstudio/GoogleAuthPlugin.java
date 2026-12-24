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
import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import java.util.concurrent.Executors;

/**
 * Native Google Sign-In via Android Credential Manager.
 * serverClientId MUST be the Web OAuth client ID. An Android OAuth client
 * (package + Play App Signing SHA-1) must also exist in the same Google
 * Cloud project, one per app, or Google returns "[16] Account reauth
 * failed" (UNREGISTERED_ON_API_CONSOLE in Play services logs).
 *
 * Flow (fixed 2026-12-24 after HireSpark phone video showed the account
 * picker opening twice and still failing): clear any stale credential
 * selection state BEFORE the attempt, then make exactly ONE attempt with
 * GetGoogleIdOption (filterByAuthorizedAccounts=false, so every Google
 * account on the phone is offered, not only previously authorized ones).
 * The previous build attempted GetSignInWithGoogleOption first and, on
 * [16], cleared state and retried — the user saw the picker twice and
 * the retry failed the same way. No retry now: one tap, one picker.
 * Never a silent browser fallback.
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
        CredentialManager manager = CredentialManager.create(getContext());
        // Drop stale cached-account selection state first; proceed either way.
        manager.clearCredentialStateAsync(
                new ClearCredentialStateRequest(), null,
                Executors.newSingleThreadExecutor(),
                new CredentialManagerCallback<Void, ClearCredentialException>() {
                    @Override
                    public void onResult(Void r) {
                        attempt(manager, call, serverClientId, nonceHash);
                    }
                    @Override
                    public void onError(ClearCredentialException ce) {
                        attempt(manager, call, serverClientId, nonceHash);
                    }
                });
    }

    private void attempt(CredentialManager manager, PluginCall call,
                         String serverClientId, String nonceHash) {
        GetGoogleIdOption option = new GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(serverClientId)
                .setAutoSelectEnabled(false)
                .setNonce(nonceHash)
                .build();
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build();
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
                        String type = e.getType() == null ? "" : e.getType();
                        boolean reauth = msg.contains("reauth") || msg.contains("[16]");
                        if (reauth) {
                            call.reject("Google sign-in could not verify this account (16). "
                                    + "Check internet, then tap Continue with Google again.", e);
                        } else if (type.contains("USER_CANCELED")
                                || msg.toLowerCase().contains("cancel")) {
                            call.reject("Google sign-in cancelled.", e);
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
