package com.gamaltankcalc.android.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gamaltankcalc.core.auth.domain.AuthState
import com.gamaltankcalc.core.designsystem.tr

/**
 * The single authentication boundary for the app.
 *
 * [protectedContent] is composed ONLY in the two authenticated states. Because the
 * engineering shell is not composed at all while unauthenticated, no back stack entry,
 * deep link or restored navigation state can reach project data: the gate is
 * structural rather than a redirect that could be raced or skipped.
 *
 * This matters more than usual here: the app has one activity and a `when(screen)`
 * shell with no NavHost, so a redirect-based guard would have nowhere to live.
 */
@Composable
fun AuthGate(
    state: AuthState,
    onLogin: suspend (String, String) -> Unit,
    onRetryRestore: () -> Unit,
    onRetryVerify: () -> Unit,
    protectedContent: @Composable () -> Unit
) {
    when (state) {
        AuthState.Initializing,
        AuthState.LoadingStoredSession ->
            SplashScreen(tr("Starting up…", "جارٍ بدء التشغيل…"))

        AuthState.VerifyingSession ->
            SplashScreen(tr("Verifying your session…", "جارٍ التحقق من جلستك…"))

        is AuthState.Unauthenticated,
        AuthState.Authenticating ->
            LoginScreen(state = state, onSubmit = onLogin)

        is AuthState.SecureStorageFailure ->
            StorageFailureScreen(onRetry = onRetryRestore)

        is AuthState.AuthenticatedOnline -> protectedContent()

        is AuthState.AuthenticatedOffline -> Column(Modifier.fillMaxSize()) {
            OfflineBanner(onRetryVerify = onRetryVerify)
            Box(Modifier.weight(1f)) { protectedContent() }
        }

        AuthState.LoggingOut ->
            SplashScreen(tr("Signing out…", "جارٍ تسجيل الخروج…"))
    }
}

@Composable
private fun SplashScreen(label: String) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            CircularProgressIndicator(modifier = Modifier.size(40.dp), strokeWidth = 3.dp)
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 20.dp)
            )
        }
    }
}

/**
 * A storage failure is not "not logged in": retrying is meaningful, because a Keystore
 * key can become available once the device is unlocked. Showing the login form instead
 * would invite the user to retype a password that could not be saved anyway.
 */
@Composable
private fun StorageFailureScreen(onRetry: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = tr("Secure storage unavailable", "التخزين الآمن غير متاح"),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center
            )
            Text(
                text = tr(
                    "GamalTankCalc could not open its encrypted session store on this device. " +
                        "Unlock your device and try again.",
                    "تعذّر على التطبيق فتح مخزن الجلسات المشفّر على هذا الجهاز. " +
                        "افتح قفل الجهاز وأعد المحاولة."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 12.dp)
            )
            Button(onClick = onRetry, modifier = Modifier.padding(top = 24.dp)) {
                Text(tr("Try again", "إعادة المحاولة"))
            }
        }
    }
}

/**
 * Offline is a degraded but authorised state: the stored session is still within its
 * server-issued expiry, so engineering work continues. Server authority is explicitly
 * NOT claimed, and the banner says so rather than pretending the app is fully online.
 */
@Composable
private fun OfflineBanner(onRetryVerify: () -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = tr(
                    "Offline — session not verified with the server.",
                    "غير متصل — لم يتم التحقق من الجلسة مع الخادم."
                ),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = onRetryVerify, modifier = Modifier.padding(start = 12.dp)) {
                Text(tr("Retry", "إعادة المحاولة"))
            }
        }
    }
}
