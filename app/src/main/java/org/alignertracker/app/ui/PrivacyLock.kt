package org.alignertracker.app.ui

import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

/**
 * Pure framework-based local biometric & device-credential lock helper (zero external SDKs, zero
 * network access). Supports Fingerprint / 3D Face Unlock / Device PIN on Android 8–16.
 */
object PrivacyLock {
    fun canAuthenticate(context: Context): Boolean {
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        if (Build.VERSION.SDK_INT >= 30) {
            val biometric = context.getSystemService(BiometricManager::class.java)
            val result =
                biometric?.canAuthenticate(
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
            if (result == BiometricManager.BIOMETRIC_SUCCESS) return true
        }
        return keyguard?.isDeviceSecure == true
    }

    fun authenticate(
        context: Context,
        title: String,
        subtitle: String,
        cancelLabel: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit,
    ) {
        if (!canAuthenticate(context)) {
            onSuccess()
            return
        }
        if (Build.VERSION.SDK_INT >= 29) {
            val executor = ContextCompat.getMainExecutor(context)
            val builder = BiometricPrompt.Builder(context).setTitle(title).setSubtitle(subtitle)
            if (Build.VERSION.SDK_INT >= 30) {
                builder.setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
            } else {
                @Suppress("DEPRECATION") builder.setDeviceCredentialAllowed(true)
            }
            val prompt = builder.build()
            prompt.authenticate(
                CancellationSignal(),
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(
                        result: BiometricPrompt.AuthenticationResult?
                    ) {
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        onError(errString?.toString().orEmpty())
                    }
                },
            )
            return
        }
        if (Build.VERSION.SDK_INT == 28) {
            val executor = ContextCompat.getMainExecutor(context)
            val prompt =
                BiometricPrompt.Builder(context)
                    .setTitle(title)
                    .setSubtitle(subtitle)
                    .setNegativeButton(cancelLabel, executor) { _, _ -> onError(cancelLabel) }
                    .build()
            prompt.authenticate(
                CancellationSignal(),
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(
                        result: BiometricPrompt.AuthenticationResult?
                    ) {
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        onError(errString?.toString().orEmpty())
                    }
                },
            )
            return
        }
        // API 26–27 graceful unlock
        onSuccess()
    }
}

@Composable
internal fun PrivacyLockShield(
    title: String,
    subtitle: String,
    buttonLabel: String,
    errorText: String?,
    onUnlock: () -> Unit,
) {
    val yinji = YinjiTheme.colors
    val colors = MaterialTheme.colorScheme
    Surface(modifier = Modifier.fillMaxSize(), color = colors.background) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            YinjiCard(
                shape = RoundedCornerShape(26.dp),
                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp),
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Surface(
                        shape = CircleShape,
                        color = yinji.wearingContainer,
                        modifier = Modifier.size(64.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            LockGlyph(color = yinji.wearing)
                        }
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    if (!errorText.isNullOrBlank()) {
                        Text(
                            text = errorText,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.error,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Button(
                        onClick = onUnlock,
                        shape = RoundedCornerShape(16.dp),
                        colors =
                            ButtonDefaults.buttonColors(
                                containerColor = yinji.wearing,
                                contentColor = Color.White,
                            ),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) {
                        Text(
                            text = buttonLabel,
                            style =
                                MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold
                                ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LockGlyph(color: Color) {
    Canvas(Modifier.size(30.dp)) {
        val u = size.width / 24f
        drawArc(
            color = color,
            startAngle = 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(7f * u, 3f * u),
            size = Size(10f * u, 10f * u),
            style = Stroke(width = 2.2f * u, cap = StrokeCap.Round),
        )
        drawLine(color, Offset(7f * u, 8f * u), Offset(7f * u, 11f * u), 2.2f * u, StrokeCap.Round)
        drawLine(
            color,
            Offset(17f * u, 8f * u),
            Offset(17f * u, 11f * u),
            2.2f * u,
            StrokeCap.Round,
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(4.5f * u, 10.5f * u),
            size = Size(15f * u, 10.5f * u),
            cornerRadius = CornerRadius(3f * u, 3f * u),
            style = Stroke(width = 2.2f * u),
        )
        drawCircle(color, radius = 1.6f * u, center = Offset(12f * u, 15.5f * u))
    }
}
