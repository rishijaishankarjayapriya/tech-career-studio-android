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
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import java.util.concurrent.Executors;

/**
 * Native Google Sign-In via Android Credential Manager.
 * serverClientId MUST be the Web OAuth client ID. An Android OAuth client
 * (package + Play App Signing SHA-1) must also exist in the same Google
 * Cloud project, one per app.
 *
 * Robust explicit-button flow (2026-12-24, after two phone failures):
 * 1. Primary: GetSignInWithGoogleOption — Android's documented option for
 *    an explicit "Continue with Google" button. It shows the account
 *    picker and can add/reauthenticate an account. Do NOT clear state
 *    first and do NOT use the bottom-sheet GetGoogleIdOption as primary:
 *    on Rishi's phone that returned NoCredentialException ("No Google
 *    account found") even though Google accounts exist on the device.
 * 2. Fallback ONLY on error (never on success, never on user cancel):
 *    if the button flow fails with reauth/[16] or NoCredential, clear
 *    credential state once, then try GetGoogleIdOption with
 *    filterByAuthorizedAccounts=false once.
 * Normal success therefore shows exactly one picker. A second picker can
 * only appear after the first attempt already failed.
 * Nonce: SHA-256 hash goes to Google, raw nonce to Supabase (unchanged).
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
        attemptButton(manager, call, serverClientId, nonceHash);
    }

    private void attemptButton(CredentialManager manager, PluginCall call,
                               String serverClientId, String nonceHash) {
        GetSignInWithGoogleOption option =
                new GetSignInWithGoogleOption.Builder(serverClientId)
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
                        resolveToken(call, result);
                    }

                    @Override
                    public void onError(GetCredentialException e) {
                        if (isCancel(e)) {
                            call.reject("Google sign-in cancelled.", e);
                        } else if (isReauth(e) || isNoCredential(e)) {
                            clearThenGoogleId(manager, call, serverClientId, nonceHash);
                        } else {
                            rejectFriendly(call, e);
                        }
                    }
                });
    }

    private void clearThenGoogleId(CredentialManager manager, PluginCall call,
                                   String serverClientId, String nonceHash) {
        manager.clearCredentialStateAsync(
                new ClearCredentialStateRequest(), null,
                Executors.newSingleThreadExecutor(),
                new CredentialManagerCallback<Void, ClearCredentialException>() {
                    @Override
                    public void onResult(Void r) {
                        attemptGoogleId(manager, call, serverClientId, nonceHash);
                    }
                    @Override
                    public void onError(ClearCredentialException ce) {
                        attemptGoogleId(manager, call, serverClientId, nonceHash);
                    }
                });
    }

    private void attemptGoogleId(CredentialManager manager, PluginCall call,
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
                        resolveToken(call, result);
                    }

                    @Override
                    public void onError(GetCredentialException e) {
                        if (isCancel(e)) {
                            call.reject("Google sign-in cancelled.", e);
                        } else {
                            rejectFriendly(call, e);
                        }
                    }
                });
    }

    private void resolveToken(PluginCall call, GetCredentialResponse result) {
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

    private boolean isCancel(GetCredentialException e) {
        String msg = e.getMessage() == null ? "" : e.getMessage().toLowerCase();
        String type = e.getType() == null ? "" : e.getType();
        return type.contains("USER_CANCELED") || msg.contains("cancel");
    }

    private boolean isReauth(GetCredentialException e) {
        String msg = e.getMessage() == null ? "" : e.getMessage();
        return msg.contains("reauth") || msg.contains("[16]");
    }

    private boolean isNoCredential(GetCredentialException e) {
        String msg = e.getMessage() == null ? "" : e.getMessage().toLowerCase();
        String type = e.getType() == null ? "" : e.getType();
        return type.contains("NO_CREDENTIAL") || msg.contains("no credential")
                || msg.contains("no credentials");
    }

    private void rejectFriendly(PluginCall call, GetCredentialException e) {
        if (isReauth(e)) {
            call.reject("Google sign-in could not verify this account (16). "
                    + "Check internet, then tap Continue with Google again.", e);
        } else if (isNoCredential(e)) {
            call.reject("Google sign-in could not find a usable Google account. "
                    + "Check the Google account in phone Settings, then try again.", e);
        } else {
            call.reject("Google sign-in failed. Check internet and try again.", e);
        }
    }
}
