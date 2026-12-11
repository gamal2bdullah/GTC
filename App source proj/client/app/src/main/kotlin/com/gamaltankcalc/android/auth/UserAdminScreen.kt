package com.gamaltankcalc.android.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.gamaltankcalc.core.auth.domain.AuthErrorCode
import com.gamaltankcalc.core.auth.domain.AuthResult
import com.gamaltankcalc.core.auth.domain.ManagedUser
import com.gamaltankcalc.core.auth.domain.UserAdminRepository
import com.gamaltankcalc.core.designsystem.tr
import kotlinx.coroutines.launch

/**
 * User management, for administrators only.
 *
 * Two independent gates protect this screen:
 *  1. This composable is only ever pushed with an admin identity (see the caller),
 *     and it refuses to render its own content if that identity is not an admin.
 *  2. Every action it performs is re-authorized by the server from the session
 *     token. Losing the UI gate would not grant any capability.
 *
 * The second gate is the real one. The first exists so a normal user is never
 * shown a button that would only fail.
 */
@Composable
fun UserAdminScreen(
    repository: UserAdminRepository,
    /** True only when the signed-in account is an administrator. */
    callerIsAdmin: Boolean,
    onBack: () -> Unit
) {
    // Gate 1a: a non-admin never sees the management surface at all.
    if (!callerIsAdmin) {
        NotAuthorizedScreen(onBack = onBack)
        return
    }

    val scope = rememberCoroutineScope()
    var users by remember { mutableStateOf<List<ManagedUser>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<AuthErrorCode?>(null) }
    var actionMessage by remember { mutableStateOf<String?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var targetForPassword by remember { mutableStateOf<ManagedUser?>(null) }
    var targetForStatus by remember { mutableStateOf<ManagedUser?>(null) }
    var targetForRelease by remember { mutableStateOf<ManagedUser?>(null) }

    suspend fun refresh() {
        loading = true
        when (val result = repository.listUsers()) {
            is AuthResult.Success -> {
                users = result.value
                error = null
            }
            is AuthResult.Failure -> error = result.code
        }
        loading = false
    }

    val confirmLabel = tr("Confirm", "تأكيد")
    val cancelLabel = tr("Cancel", "إلغاء")

    // tr() is @Composable (it reads LocalAppLanguage), so it cannot be called from a
    // coroutine body OR from a plain lambda. Resolve the TEMPLATE here, in composition,
    // and substitute the varying part later.
    val createdTemplate = tr("Account \"%s\" created.", "تم إنشاء الحساب \"%s\".")
    val passwordChangedTemplate = tr(
        "Password for \"%s\" was changed and their sessions were signed out.",
        "تم تغيير كلمة مرور \"%s\" وإنهاء جلساته."
    )
    val statusUpdatedMessage = tr("Status updated.", "تم تحديث الحالة.")
    val freedTemplate = tr("Freed %d slot(s).", "تم تحرير %d مقعد.")

    val createdMessage: (String) -> String = { name -> createdTemplate.replace("%s", name) }
    val passwordChangedMessage: (String) -> String = { name ->
        passwordChangedTemplate.replace("%s", name)
    }
    val freedMessage: (Int) -> String = { n -> freedTemplate.replace("%d", n.toString()) }

    LaunchedEffect(Unit) { refresh() }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = tr("User management", "إدارة المستخدمين"),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = tr(
                            "${users.size} account(s)",
                            "${users.size} حساب"
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onBack, modifier = Modifier.testTag("useradmin_back")) {
                    Text(tr("Back", "رجوع"))
                }
            }

            Spacer(Modifier.height(12.dp))

            Button(
                onClick = { showCreate = true },
                modifier = Modifier.fillMaxWidth().testTag("useradmin_create_open")
            ) {
                Text(tr("New account", "حساب جديد"))
            }

            Spacer(Modifier.height(12.dp))

            if (actionMessage != null) {
                Text(
                    text = actionMessage!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 8.dp).testTag("useradmin_message")
                )
            }

            if (error != null) {
                Text(
                    text = describeAdminError(error!!),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(bottom = 8.dp).testTag("useradmin_error")
                )
            }

            Box(modifier = Modifier.fillMaxSize()) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                } else if (users.isEmpty() && error == null) {
                    Text(
                        text = tr("No accounts to show.", "لا توجد حسابات لعرضها."),
                        modifier = Modifier.align(Alignment.Center),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize().testTag("useradmin_list")
                    ) {
                        items(users, key = { it.userId.ifEmpty { it.username } }) { user ->
                            UserRow(
                                user = user,
                                onResetPassword = { targetForPassword = user },
                                onChangeStatus = { targetForStatus = user },
                                onReleaseDevices = { targetForRelease = user }
                            )
                        }
                    }
                }
            }
        }
    }

    // ---- create account ----------------------------------------------------

    if (showCreate) {
        CreateUserDialog(
            onDismiss = { showCreate = false },
            onConfirm = { username, password, displayName, role, maxDevices ->
                scope.launch {
                    when (val r = repository.createUser(username, password, displayName, role, maxDevices)) {
                        is AuthResult.Success -> {
                            showCreate = false
                            actionMessage = createdMessage(username)
                            refresh()
                        }
                        is AuthResult.Failure -> {
                            error = r.code
                            showCreate = false
                        }
                    }
                }
            }
        )
    }

    // ---- reset password ----------------------------------------------------

    targetForPassword?.let { target ->
        PasswordResetDialog(
            username = target.username,
            onDismiss = { targetForPassword = null },
            onConfirm = { newPassword ->
                scope.launch {
                    when (val r = repository.setPassword(target.username, newPassword)) {
                        is AuthResult.Success -> {
                            targetForPassword = null
                            actionMessage = passwordChangedMessage(target.username)
                            refresh()
                        }
                        is AuthResult.Failure -> {
                            error = r.code
                            targetForPassword = null
                        }
                    }
                }
            }
        )
    }

    // ---- change status -----------------------------------------------------

    targetForStatus?.let { target ->
        val nextStatus = if (target.isActive) ManagedUser.STATUS_DISABLED else ManagedUser.STATUS_ACTIVE
        // tr() reads LocalAppLanguage, so every string must be resolved in
        // composition scope — the AlertDialog slot lambdas are not composable.
        val statusTitle = if (target.isActive) {
            tr("Disable account?", "تعطيل الحساب؟")
        } else {
            tr("Enable account?", "تفعيل الحساب؟")
        }
        val statusBody = if (target.isActive) {
            tr(
                "\"${target.username}\" will be signed out everywhere and cannot sign in until re-enabled.",
                "سيتم إنهاء جلسات \"${target.username}\" في كل مكان، ولن يستطيع الدخول حتى يُفعَّل."
            )
        } else {
            tr(
                "\"${target.username}\" will be able to sign in again.",
                "سيستطيع \"${target.username}\" تسجيل الدخول مجدداً."
            )
        }
        AlertDialog(
            onDismissRequest = { targetForStatus = null },
            title = { Text(statusTitle) },
            text = { Text(statusBody) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        when (val r = repository.setStatus(target.username, nextStatus)) {
                            is AuthResult.Success -> {
                                actionMessage = statusUpdatedMessage
                                refresh()
                            }
                            is AuthResult.Failure -> error = r.code
                        }
                        targetForStatus = null
                    }
                }) { Text(confirmLabel) }
            },
            dismissButton = {
                TextButton(onClick = { targetForStatus = null }) { Text(cancelLabel) }
            }
        )
    }

    // ---- release devices ---------------------------------------------------

    targetForRelease?.let { target ->
        val releaseTitle = tr("Free device slots?", "تحرير مقاعد الأجهزة؟")
        val releaseBody = tr(
            "\"${target.username}\" holds ${target.activeDevices} of ${target.maxDevices} slots. " +
                "Freeing them signs the account out on those devices.",
            "\"${target.username}\" يشغل ${target.activeDevices} من ${target.maxDevices} مقاعد. " +
                "تحريرها سينهي الجلسات على تلك الأجهزة."
        )
        val releaseConfirm = tr("Free them", "حرّرها")
        AlertDialog(
            onDismissRequest = { targetForRelease = null },
            title = { Text(releaseTitle) },
            text = { Text(releaseBody) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        when (val r = repository.releaseDevices(target.username)) {
                            is AuthResult.Success -> {
                                actionMessage = freedMessage(r.value)
                                refresh()
                            }
                            is AuthResult.Failure -> error = r.code
                        }
                        targetForRelease = null
                    }
                }) { Text(releaseConfirm) }
            },
            dismissButton = {
                TextButton(onClick = { targetForRelease = null }) { Text(cancelLabel) }
            }
        )
    }
}

@Composable
private fun UserRow(
    user: ManagedUser,
    onResetPassword: () -> Unit,
    onChangeStatus: () -> Unit,
    onReleaseDevices: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("useradmin_row_${user.username}"),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.username,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (user.displayName.isNotBlank() && user.displayName != user.username) {
                        Text(
                            text = user.displayName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Badge(
                        text = if (user.isActiveAdmin) {
                            tr("Admin", "مسؤول")
                        } else {
                            tr("User", "مستخدم")
                        },
                        emphasized = user.isActiveAdmin
                    )
                    Badge(
                        text = when (user.status.lowercase()) {
                            ManagedUser.STATUS_ACTIVE -> tr("Active", "نشط")
                            ManagedUser.STATUS_DISABLED -> tr("Disabled", "معطّل")
                            ManagedUser.STATUS_SUSPENDED -> tr("Suspended", "موقوف")
                            else -> user.status
                        },
                        emphasized = !user.isActive
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            Text(
                text = tr(
                    "Devices ${user.activeDevices}/${user.maxDevices}",
                    "الأجهزة ${user.activeDevices}/${user.maxDevices}"
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(4.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            Spacer(Modifier.height(4.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(
                    onClick = onResetPassword,
                    modifier = Modifier.testTag("useradmin_reset_${user.username}")
                ) { Text(tr("Password", "كلمة المرور"), style = MaterialTheme.typography.labelMedium) }
                TextButton(
                    onClick = onChangeStatus,
                    modifier = Modifier.testTag("useradmin_status_${user.username}")
                ) {
                    Text(
                        if (user.isActive) tr("Disable", "تعطيل") else tr("Enable", "تفعيل"),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                TextButton(
                    onClick = onReleaseDevices,
                    modifier = Modifier.testTag("useradmin_release_${user.username}")
                ) { Text(tr("Free slots", "تحرير المقاعد"), style = MaterialTheme.typography.labelMedium) }
            }
        }
    }
}

@Composable
private fun Badge(text: String, emphasized: Boolean) {
    Box(
        modifier = Modifier
            .background(
                color = if (emphasized) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHighest
                },
                shape = RoundedCornerShape(7.dp)
            )
            .padding(horizontal = 8.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (emphasized) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun CreateUserDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, String, String, Int) -> Unit
) {
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(ManagedUser.ROLE_USER) }
    var maxDevices by remember { mutableStateOf("2") }

    val usernameValid = username.trim().length >= 3 && username.trim().matches(USERNAME_PATTERN)
    val passwordValid = password.length >= MIN_PASSWORD_LENGTH
    val devicesValid = maxDevices.toIntOrNull()?.let { it in 1..10 } == true
    val canSubmit = usernameValid && passwordValid && devicesValid

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("New account", "حساب جديد")) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text(tr("Username", "اسم المستخدم")) },
                    singleLine = true,
                    isError = username.isNotEmpty() && !usernameValid,
                    supportingText = {
                        Text(tr("3+ letters, digits, . _ -", "٣+ حروف أو أرقام أو . _ -"))
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth().testTag("useradmin_new_username")
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text(tr("Display name (optional)", "الاسم الظاهر (اختياري)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("useradmin_new_displayname")
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(tr("Password", "كلمة المرور")) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    isError = password.isNotEmpty() && !passwordValid,
                    supportingText = {
                        Text(
                            tr(
                                "At least $MIN_PASSWORD_LENGTH characters",
                                "١٠ أحرف على الأقل"
                            )
                        )
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("useradmin_new_password")
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = maxDevices,
                    onValueChange = { maxDevices = it.filter { c -> c.isDigit() }.take(2) },
                    label = { Text(tr("Device limit", "حد الأجهزة")) },
                    singleLine = true,
                    isError = maxDevices.isNotEmpty() && !devicesValid,
                    supportingText = { Text(tr("1 to 10", "من ١ إلى ١٠")) },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("useradmin_new_maxdevices")
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RoleChip(
                        label = tr("User", "مستخدم"),
                        selected = role == ManagedUser.ROLE_USER,
                        onClick = { role = ManagedUser.ROLE_USER },
                        modifier = Modifier.weight(1f).testTag("useradmin_new_role_user")
                    )
                    RoleChip(
                        label = tr("Administrator", "مسؤول"),
                        selected = role == ManagedUser.ROLE_ADMIN,
                        onClick = { role = ManagedUser.ROLE_ADMIN },
                        modifier = Modifier.weight(1f).testTag("useradmin_new_role_admin")
                    )
                }
                if (role == ManagedUser.ROLE_ADMIN) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = tr(
                            "Administrators can create accounts, reset passwords and disable other users.",
                            "المسؤول يستطيع إنشاء الحسابات وتغيير كلمات المرور وتعطيل المستخدمين."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        username.trim(),
                        password,
                        displayName.trim(),
                        role,
                        maxDevices.toIntOrNull() ?: 2
                    )
                },
                enabled = canSubmit,
                modifier = Modifier.testTag("useradmin_new_submit")
            ) { Text(tr("Create", "إنشاء")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Cancel", "إلغاء")) }
        }
    )
}

@Composable
private fun RoleChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (selected) {
        Button(onClick = onClick, modifier = modifier) { Text(label) }
    } else {
        OutlinedButton(onClick = onClick, modifier = modifier) { Text(label) }
    }
}

@Composable
private fun PasswordResetDialog(
    username: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    val valid = password.length >= MIN_PASSWORD_LENGTH && password == confirm

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("New password for $username", "كلمة مرور جديدة لـ $username")) },
        text = {
            Column {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(tr("New password", "كلمة المرور الجديدة")) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("useradmin_reset_password")
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    label = { Text(tr("Repeat", "التكرار")) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    isError = confirm.isNotEmpty() && password != confirm,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    modifier = Modifier.fillMaxWidth().testTag("useradmin_reset_confirm")
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = tr(
                        "All of this account's sessions will be signed out.",
                        "سيتم إنهاء جميع جلسات هذا الحساب."
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(password) },
                enabled = valid,
                modifier = Modifier.testTag("useradmin_reset_submit")
            ) { Text(tr("Change", "تغيير")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Cancel", "إلغاء")) }
        }
    )
}

@Composable
private fun NotAuthorizedScreen(onBack: () -> Unit) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = tr(
                    "Only administrators can manage accounts.",
                    "إدارة الحسابات متاحة للمسؤولين فقط."
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.testTag("useradmin_denied")
            )
            Spacer(Modifier.height(16.dp))
            OutlinedButton(onClick = onBack) { Text(tr("Back", "رجوع")) }
        }
    }
}

/** Username rule mirrored from the server so the user sees the error before submitting. */
private val USERNAME_PATTERN = Regex("^[A-Za-z0-9._-]+$")

/** Mirrors CONFIG_DEFAULTS.PASSWORD_MIN_LENGTH on the server. */
private const val MIN_PASSWORD_LENGTH = 10

@Composable
private fun describeAdminError(code: AuthErrorCode): String = when (code) {
    AuthErrorCode.UNAUTHORIZED ->
        tr("You are not allowed to do that.", "غير مسموح لك بذلك.")
    AuthErrorCode.SESSION_EXPIRED ->
        tr("Your session expired. Sign in again.", "انتهت جلستك. سجّل الدخول مجدداً.")
    AuthErrorCode.ACCOUNT_DISABLED ->
        tr("This account is disabled.", "هذا الحساب معطّل.")
    AuthErrorCode.NETWORK_ERROR, AuthErrorCode.TRANSPORT_FAILURE ->
        tr("Cannot reach the server.", "تعذّر الوصول إلى الخادم.")
    AuthErrorCode.MALFORMED_RESPONSE ->
        tr("The server response could not be understood.", "تعذّر فهم رد الخادم.")
    AuthErrorCode.DEVICE_MISMATCH, AuthErrorCode.LOCAL_DEVICE_MISMATCH ->
        tr("This session belongs to another device.", "هذه الجلسة تعود لجهاز آخر.")
    AuthErrorCode.ACCESS_REVOKED ->
        tr("Access from this device has been revoked.", "تم إلغاء الوصول من هذا الجهاز.")
    AuthErrorCode.SERVER_ERROR ->
        tr("The server reported an error. Try again shortly.", "أبلغ الخادم عن خطأ. أعد المحاولة بعد قليل.")
    AuthErrorCode.INVALID_CREDENTIALS ->
        tr("Incorrect username or password.", "اسم المستخدم أو كلمة المرور غير صحيحة.")
    AuthErrorCode.DEVICE_LIMIT_REACHED ->
        tr("Device limit reached.", "وصل الحساب إلى حد الأجهزة.")
    AuthErrorCode.MISSING_CONFIGURATION ->
        tr("Authentication is not configured on this build.", "المصادقة غير مهيّأة في هذا الإصدار.")
    AuthErrorCode.SECURE_STORAGE_FAILURE ->
        tr("The secure session store is unavailable.", "مخزن الجلسات الآمن غير متاح.")
    AuthErrorCode.CANCELLED -> tr("Cancelled.", "أُلغي.")
    AuthErrorCode.UNKNOWN -> tr("Something went wrong.", "حدث خطأ.")
}
