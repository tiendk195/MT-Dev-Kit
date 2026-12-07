package com.jarves.mh.ui

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.hardware.fingerprint.FingerprintManager
import android.os.Build
import android.os.CancellationSignal
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.jarves.mh.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Tracks whether the app must show the unlock gate. Locked on backgrounding. */
object AppLock {
    private val _locked = MutableStateFlow(false)
    val locked: StateFlow<Boolean> = _locked.asStateFlow()

    fun lock() {
        _locked.value = true
    }

    fun unlock() {
        _locked.value = false
    }

    /**
     * Framework biometrics only (API 28+): androidx.biometric would force a
     * FragmentActivity, whose requestCode validation crashes the Compose
     * activity-result launchers (file pickers, camera, …).
     */
    fun isBiometricAvailable(context: Context): Boolean = runCatching {
        when {
            Build.VERSION.SDK_INT >= 29 ->
                context.getSystemService(BiometricManager::class.java)
                    ?.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
            else -> {
                val fingerprint = context.getSystemService(Context.FINGERPRINT_SERVICE) as? FingerprintManager
                fingerprint?.isHardwareDetected == true && fingerprint.hasEnrolledFingerprints()
            }
        }
    }.getOrDefault(false)
}

/** Full-screen gate shown while [AppLock] is locked. */
@Composable
fun AppLockScreen() {
    val context = LocalContext.current
    val available = remember { AppLock.isBiometricAvailable(context) }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Box(
                Modifier
                    .size(64.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Default.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(stringResource(R.string.lock_title), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                stringResource(R.string.lock_subtitle),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
            )
            Spacer(Modifier.height(20.dp))
            if (available) {
                val activity = context as? Activity
                Button(onClick = { activity?.let { runAuthentication(it) } }) {
                    Text(stringResource(R.string.lock_unlock))
                }
                LaunchedEffect(Unit) {
                    activity?.let { runAuthentication(it) }
                }
            } else {
                Text(
                    stringResource(R.string.lock_unavailable),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@SuppressLint("NewApi") // framework BiometricPrompt exists since minSdk 28
private fun runAuthentication(activity: Activity) {
    runCatching {
        val prompt = BiometricPrompt.Builder(activity)
            .setTitle(activity.getString(R.string.lock_prompt_title))
            .setSubtitle(activity.getString(R.string.lock_prompt_subtitle))
            .setDeviceCredentialAllowed(true)
            .build()
        prompt.authenticate(
            CancellationSignal(),
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    AppLock.unlock()
                }
            },
        )
    }
}
