package com.toolbox.utilities.tools.security

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.toolbox.utilities.ui.components.GreenHeader

/**
 * Asks for fingerprint / face / screen lock before showing [content], and locks again when the app
 * goes to the background. If the phone has no screen lock at all, the content opens normally.
 */
@Composable
fun BiometricGate(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val activity = ctx as? FragmentActivity
    var unlocked by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }

    val authenticators = if (Build.VERSION.SDK_INT >= 30) BIOMETRIC_WEAK or DEVICE_CREDENTIAL else BIOMETRIC_WEAK
    val canBiometric = remember { BiometricManager.from(ctx).canAuthenticate(authenticators) == BiometricManager.BIOMETRIC_SUCCESS }
    val keyguard = remember { ctx.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager }
    val useKeyguardFallback = !canBiometric && Build.VERSION.SDK_INT < 30 && keyguard.isDeviceSecure
    val noLockAtAll = !canBiometric && !useKeyguardFallback

    val credentialLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) unlocked = true else message = "Unlock cancelled"
    }

    // Re-lock whenever the app leaves the foreground.
    DisposableEffect(activity) {
        val observer = object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) { unlocked = false }
        }
        activity?.lifecycle?.addObserver(observer)
        onDispose { activity?.lifecycle?.removeObserver(observer) }
    }

    fun prompt() {
        val act = activity ?: run { unlocked = true; return }
        when {
            canBiometric -> {
                val info = BiometricPrompt.PromptInfo.Builder()
                    .setTitle("Unlock secure notes")
                    .setSubtitle("Confirm it's you")
                    .apply { if (Build.VERSION.SDK_INT >= 30) setAllowedAuthenticators(authenticators) else setNegativeButtonText("Cancel") }
                    .build()
                BiometricPrompt(act, ContextCompat.getMainExecutor(act), object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { unlocked = true; message = null }
                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence) { message = errString.toString() }
                }).authenticate(info)
            }
            useKeyguardFallback -> {
                @Suppress("DEPRECATION")
                val intent = keyguard.createConfirmDeviceCredentialIntent("Secure notes", "Confirm your screen lock")
                if (intent != null) credentialLauncher.launch(intent) else unlocked = true
            }
            else -> unlocked = true
        }
    }

    LaunchedEffect(attempt, unlocked) { if (!unlocked && !noLockAtAll) prompt() }

    if (unlocked || noLockAtAll) {
        content()
    } else {
        Column(Modifier.fillMaxSize()) {
            GreenHeader(title = title, onBack = onBack)
            Column(
                Modifier.fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
                Spacer(Modifier.height(12.dp))
                Text("Your notes are locked", style = MaterialTheme.typography.titleMedium)
                Text(message ?: "Use your fingerprint, face or screen lock to open them.", textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(20.dp))
                Button(onClick = { attempt++ }) { Text("Unlock") }
            }
        }
    }
}
