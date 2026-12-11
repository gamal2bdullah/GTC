package com.gamaltankcalc.android.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gamaltankcalc.core.auth.domain.AuthErrorCode
import com.gamaltankcalc.core.auth.domain.AuthState
import com.gamaltankcalc.core.designsystem.tr
import kotlinx.coroutines.launch

/**
 * The single sign-in surface.
 *
 * Deliberate omissions, each of which would be a product claim the backend cannot honour:
 *  - no "forgot password": there is no recovery endpoint, and inventing one would promise
 *    a flow that does not exist;
 *  - no "register": accounts are created by the sheet owner, not by the app;
 *  - no "remember me": the session is persisted by the repository regardless, and a
 *    checkbox that changed nothing would be a lie.
 *
 * The password field is never saveable: `keyboardType` is Password and autofill is left
 * to the platform, but nothing here writes it anywhere.
 */
@Composable
fun LoginScreen(
    state: AuthState,
    onSubmit: suspend (username: String, password: String) -> Unit
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current

    val busy = state is AuthState.Authenticating
    val unconfigured =
        state is AuthState.Unauthenticated && state.reason == AuthErrorCode.MISSING_CONFIGURATION

    val serverError = (state as? AuthState.Unauthenticated)?.reason

    // tr() is @Composable, so the two validation strings are resolved ONCE here, in
    // composition scope, and captured by the lambda. Calling tr() inside a plain
    // nested function is a compile error — correctly, since the language cannot go
    // and read a CompositionLocal from a non-composable frame.
    val usernameRequired = tr("Enter your username.", "أدخل اسم المستخدم.")
    val passwordRequired = tr("Enter your password.", "أدخل كلمة المرور.")

    val submit: () -> Unit = {
        if (!busy) {
            localError = when {
                username.isBlank() -> usernameRequired
                password.isBlank() -> passwordRequired
                else -> null
            }
            if (localError == null) {
                focus.clearFocus()
                scope.launch { onSubmit(username.trim(), password) }
            }
        }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = tr("GamalTankCalc", "جمال تانك كالك"),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = tr("Sign in to continue", "سجّل الدخول للمتابعة"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp, bottom = 28.dp)
            )

            OutlinedTextField(
                value = username,
                onValueChange = { username = it; localError = null },
                label = { Text(tr("Username", "اسم المستخدم")) },
                singleLine = true,
                enabled = !busy && !unconfigured,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Text,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login_username")
            )

            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = password,
                onValueChange = { password = it; localError = null },
                label = { Text(tr("Password", "كلمة المرور")) },
                singleLine = true,
                enabled = !busy && !unconfigured,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("login_password")
            )

            // MISSING_CONFIGURATION has its own dedicated explanation under the button,
            // so it must not also appear in the error slot — two identical sentences
            // read like two different problems.
            val message = localError ?: serverError
                ?.takeIf { it != AuthErrorCode.MISSING_CONFIGURATION }
                ?.let { describe(it) }
            if (message != null) {
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 16.dp)
                        .testTag("login_error")
                )
            }

            Button(
                onClick = submit,
                enabled = !busy && !unconfigured,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp)
                    .height(52.dp)
                    .testTag("login_submit")
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(tr("Sign in", "تسجيل الدخول"))
                }
            }

            if (unconfigured) {
                Text(
                    text = tr(
                        "Authentication is not configured on this build.",
                        "المصادقة غير مهيّأة في هذا الإصدار."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 16.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 28.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = tr(
                        "Accounts are created by the administrator.",
                        "الحسابات تُنشأ من قبل المسؤول."
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * One place that turns a wire code into a sentence. Every branch states what the user
 * can actually do next; none of them promise a capability the backend lacks.
 */
@Composable
private fun describe(code: AuthErrorCode): String = when (code) {
    AuthErrorCode.INVALID_CREDENTIALS ->
        tr("Incorrect username or password.", "اسم المستخدم أو كلمة المرور غير صحيحة.")

    AuthErrorCode.ACCOUNT_DISABLED ->
        tr("This account is disabled. Contact the administrator.",
            "هذا الحساب معطّل. تواصل مع المسؤول.")

    AuthErrorCode.DEVICE_LIMIT_REACHED ->
        tr("This account has reached its device limit. Sign out on another device, then try again.",
            "هذا الحساب وصل إلى الحد الأقصى للأجهزة. سجّل الخروج من جهاز آخر ثم أعد المحاولة.")

    AuthErrorCode.SESSION_EXPIRED ->
        tr("Your session has expired. Sign in again.", "انتهت جلستك. سجّل الدخول مجدداً.")

    AuthErrorCode.DEVICE_MISMATCH ->
        tr("This session belongs to a different device. Sign in again.",
            "هذه الجلسة تعود لجهاز آخر. سجّل الدخول مجدداً.")

    AuthErrorCode.ACCESS_REVOKED ->
        tr("Access from this device has been revoked. Contact the administrator.",
            "تم إلغاء الوصول من هذا الجهاز. تواصل مع المسؤول.")

    AuthErrorCode.UNAUTHORIZED ->
        tr("Sign-in was refused. Sign in again.", "تم رفض تسجيل الدخول. أعد المحاولة.")

    AuthErrorCode.NETWORK_ERROR ->
        tr("Cannot reach the server. Check your connection.",
            "تعذّر الوصول إلى الخادم. تحقّق من اتصالك.")

    AuthErrorCode.SERVER_ERROR ->
        tr("The server reported an error. Try again shortly.",
            "أبلغ الخادم عن خطأ. أعد المحاولة بعد قليل.")

    AuthErrorCode.MISSING_CONFIGURATION ->
        tr("Authentication is not configured on this build.",
            "المصادقة غير مهيّأة في هذا الإصدار.")

    AuthErrorCode.MALFORMED_RESPONSE ->
        tr("The server response could not be understood. Try again.",
            "تعذّر فهم رد الخادم. أعد المحاولة.")

    AuthErrorCode.TRANSPORT_FAILURE ->
        tr("Cannot reach the server. Check your connection.",
            "تعذّر الوصول إلى الخادم. تحقّق من اتصالك.")

    AuthErrorCode.LOCAL_DEVICE_MISMATCH ->
        tr("This session belongs to another device. Sign in again.",
            "هذه الجلسة تعود لجهاز آخر. سجّل الدخول مجدداً.")

    AuthErrorCode.SECURE_STORAGE_FAILURE ->
        tr("The secure session store is unavailable on this device.",
            "مخزن الجلسات الآمن غير متاح على هذا الجهاز.")

    AuthErrorCode.CANCELLED ->
        tr("Sign-in was cancelled.", "أُلغي تسجيل الدخول.")

    AuthErrorCode.UNKNOWN ->
        tr("Sign-in failed. Try again.", "فشل تسجيل الدخول. أعد المحاولة.")
}
