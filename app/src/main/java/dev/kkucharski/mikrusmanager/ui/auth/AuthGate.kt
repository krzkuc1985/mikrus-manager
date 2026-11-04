package dev.kkucharski.mikrusmanager.ui.auth

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.annotation.RequiresApi
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import dev.kkucharski.mikrusmanager.R

/**
 * Zwraca akcję proszącą o uwierzytelnienie urządzenia (odcisk palca lub kod/wzór/hasło).
 * Wynik trafia do [onResult] (true = sukces).
 *
 * Używamy systemowego BiometricPrompt (API 30+) z fallbackiem do ekranu blokady
 * — dzięki temu nie wymagamy FragmentActivity.
 */
@Composable
fun rememberDeviceAuth(onResult: (Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    // Teksty liczone w kompozycji, aby zmiana języka odświeżała je poprawnie
    // (lint: LocalContextGetResourceValueCall).
    val biometricTitle = stringResource(R.string.auth_biometric_title)
    val biometricSubtitle = stringResource(R.string.auth_biometric_subtitle)
    val keyguardLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result -> onResult(result.resultCode == Activity.RESULT_OK) }

    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && tryBiometric(context, onResult)) {
            // obsłużone przez prompt biometryczny
        } else {
            val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            val intent = keyguard?.createConfirmDeviceCredentialIntent(
                biometricTitle,
                biometricSubtitle,
            )
            if (intent != null) keyguardLauncher.launch(intent) else onResult(false)
        }
    }
}

@RequiresApi(Build.VERSION_CODES.R)
private fun tryBiometric(context: Context, onResult: (Boolean) -> Unit): Boolean {
    val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or
        BiometricManager.Authenticators.DEVICE_CREDENTIAL
    return try {
        val prompt = BiometricPrompt.Builder(context)
            .setTitle(context.getString(dev.kkucharski.mikrusmanager.R.string.auth_biometric_title))
            .setSubtitle(context.getString(dev.kkucharski.mikrusmanager.R.string.auth_biometric_desc))
            .setAllowedAuthenticators(authenticators)
            .build()
        prompt.authenticate(
            CancellationSignal(),
            ContextCompat.getMainExecutor(context),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onResult(true)
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onResult(false)
                }
            },
        )
        true
    } catch (e: Exception) {
        false
    }
}
