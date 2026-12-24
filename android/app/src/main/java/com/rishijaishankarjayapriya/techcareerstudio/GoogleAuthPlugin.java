package com.rishijaishankarjayapriya.techcareerstudio;

import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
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
 * Native Google Sign-In via Android Credential Manager.
 * Shows the system account bottom-sheet INSIDE the app: no Chrome,
 * no Custom Tab, no address bar, no supabase.co / accounts.google.com page.
 * Returns a Google ID token; web layer exchanges it with Supabase:
 *   supabase.auth.signInWithIdToken({provider:'google', token, nonce: rawNonce})
 * serverClientId MUST be the Web OAuth client ID (same one in Supabase
 * Google provider), NOT an Android client ID. Android OAuth clients
 * (package + Play signing SHA-1) must also exist in the same Google
 * Cloud project, one per app, or Credential Manager returns no credential.
 */
@CapacitorPlugin(name = "GoogleAuth")
public class GoogleAuthPlugin extends Plugin {

    @PluginMethod
    public void signIn(PluginCall call) {
        String serverClientId = call.getString("serverClientId");
        String nonceHash = call.getString("nonceHash"); // SHA-256 hex of raw nonce
        if (serverClientId == null || serverClientId.isEmpty()
                || serverClientId.contains("REPLACE")) {
            call.reject("Google Web client ID not configured");
            return;
        }
        // Explicit "Sign in with Google" button flow (not One Tap):
        // the One Tap option returned NoCredentialException
        // ("No credentials available") on Play-installed builds even
        // with a matching Android OAuth client / signing SHA-1.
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
                                call.reject("Google token parse failed", e);
                            }
                        } else {
                            call.reject("Unexpected credential type");
                        }
                    }

                    @Override
                    public void onError(GetCredentialException e) {
                        // User cancelled / no account / Play services issue.
                        // Web layer must show a plain message, NOT fall back
                        // silently to the browser redirect (that re-creates
                        // the address-bar bug Rishi reported).
                        call.reject(e.getMessage(), e);
                    }
                });
    }
}
