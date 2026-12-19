package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Silent auto-sign-in using GetGoogleIdOption (one credential option per request).
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager?,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit
) {
    if (credentialManager == null) {
        onUnauthenticated()
        return
    }
    val alreadySignedIn = try {
        Firebase.auth.currentUser != null
    } catch (_: Throwable) {
        false
    }
    if (alreadySignedIn) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    if (clientId.isBlank()) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            onUnauthenticated()
        }
    }
}

/**
 * Interactive Google Sign-In using GetSignInWithGoogleOption (one credential option per request).
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager?,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthCancelled: () -> Unit,
    onAuthError: (String) -> Unit
) {
    if (credentialManager == null) {
        onAuthError("Serviço de login do Google indisponível neste dispositivo. Verifique se o Google Play Services está atualizado.")
        return
    }
    val activity = context.findActivity() ?: run {
        onAuthError("Não foi possível abrir o login do Google neste contexto.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Configuração de login ausente. Verifique o Firebase do aplicativo.")
        return
    }
    if (clientId.isBlank()) {
        onAuthError("Este APK foi compilado sem o google-services.json. Adicione o secret GOOGLE_SERVICES_JSON no GitHub para ativar o login com Google.")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Credencial inesperada retornada pelo Google.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Log.e("Auth", "Google Sign-In failed", e)
            val raw = e.message.orEmpty()
            val friendly = when {
                raw.contains("NoCredential", ignoreCase = true) ||
                    e.javaClass.simpleName.contains("NoCredential") ->
                    "Nenhuma conta Google encontrada ou a assinatura (SHA-1) deste APK não está autorizada no Firebase."
                raw.contains("10:", ignoreCase = true) ||
                    raw.contains("DEVELOPER_ERROR", ignoreCase = true) ||
                    raw.contains("28444", ignoreCase = true) ->
                    "Erro de configuração SHA-1 no Firebase. Verifique o secret DEBUG_KEYSTORE_BASE64 no GitHub."
                raw.contains("network", ignoreCase = true) ->
                    "Sem conexão com a internet. Verifique o Wi-Fi ou dados móveis."
                else -> e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Falha ao entrar com o Google (${e.javaClass.simpleName})."
            }
            onAuthError(friendly)
        }
    }
}

/**
 * Sign-out wrapped in NonCancellable so UI unmount does not interrupt Credential Manager cleanup.
 */
fun signOutSafely(
    credentialManager: CredentialManager?,
    scope: CoroutineScope,
    onComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager?.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Throwable) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                try {
                    Firebase.auth.signOut()
                } catch (_: Throwable) {
                    // ignore if auth is unavailable
                }
                onComplete()
            }
        }
    }
}
