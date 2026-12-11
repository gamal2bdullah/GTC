package com.gamaltankcalc.android

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.gamaltankcalc.android.auth.UserAdminScreen
import com.gamaltankcalc.core.auth.domain.AuthState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gamaltankcalc.android.auth.AuthGate
import com.gamaltankcalc.android.screens.GamalAppShell
import com.gamaltankcalc.core.designsystem.GamalTankCalcTheme
import com.gamaltankcalc.data.repositories.ExportedArtifactOutcome
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as GamalTankCalcApplication
        setContent {
            val vm: GamalMainViewModel = viewModel(
                factory = GamalMainViewModel.Factory(app.repository, app.preferencesStore)
            )
            val prefs by vm.preferences.collectAsState()
            val state by vm.uiState.collectAsState()

            val authState by app.authRepository.state.collectAsState()
            var showUserAdmin by remember { mutableStateOf(false) }
            val authScope = rememberCoroutineScope()

            // Restore exactly once per process entry. The repository is idempotent, so a
            // configuration change re-running this is harmless.
            LaunchedEffect(Unit) { app.authRepository.restoreSession() }

            val exportPackageLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("application/zip")
            ) { uri ->
                val projId = state.pendingExportProjectId
                if (uri != null && projId != null) {
                    vm.exportProjectToUri(this, projId, uri)
                }
            }

            val importPackageLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    vm.inspectPackageFromUri(this, uri)
                }
            }

            // Admin visibility is derived from the live auth state on every
            // recomposition, so signing out or losing the role removes the entry
            // point immediately rather than at the next launch.
            val signedInIdentity = when (val s = authState) {
                is AuthState.AuthenticatedOnline -> s.identity
                is AuthState.AuthenticatedOffline -> s.identity
                else -> null
            }
            val isAdmin = signedInIdentity?.isAdmin == true && app.userAdminRepository != null

            GamalTankCalcTheme(
                language = prefs.language,
                themeMode = prefs.themeMode
            ) {
                AuthGate(
                    state = authState,
                    onLogin = { username, password -> app.authRepository.login(username, password) },
                    onRetryRestore = { authScope.launch { app.authRepository.restoreSession() } },
                    onRetryVerify = { authScope.launch { app.authRepository.verifyCurrentSession() } }
                ) {
                GamalAppShell(
                    vm = vm,
                    prefs = prefs,
                    state = state,
                    onRequestExportProjectPackage = { projectId, suggestedName ->
                        vm.prepareProjectPackageExport(projectId)
                        exportPackageLauncher.launch("$suggestedName.gtcproj")
                    },
                    onRequestImportProjectPackage = {
                        importPackageLauncher.launch(arrayOf("*/*"))
                    },
                    onShareExportedArtifact = { outcome ->
                        shareArtifactSafely(this, outcome)
                    },
                    onCopyPlainText = { label, text ->
                        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText(label, text))
                        Toast.makeText(this, label, Toast.LENGTH_SHORT).show()
                    },
                    onRequestSignOut = { authScope.launch { app.authRepository.logout() } },
                    isAdmin = isAdmin,
                    onOpenUserAdmin = { showUserAdmin = true }
                )
                }

                // Rendered OUTSIDE the shell so it covers the whole screen, and only
                // when the signed-in account really is an administrator RIGHT NOW.
                // Signing out flips isAdmin to false, which closes this instantly —
                // no stale account list is left on screen over the login form.
                val adminRepo = app.userAdminRepository
                if (showUserAdmin && isAdmin && adminRepo != null && signedInIdentity != null) {
                    UserAdminScreen(
                        repository = adminRepo,
                        callerIsAdmin = true,
                        onBack = { showUserAdmin = false }
                    )
                }
            }
        }
    }

    private fun shareArtifactSafely(context: Context, outcome: ExportedArtifactOutcome) {
        runCatching {
            val authority = "${context.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, outcome.primaryFile)
            val mime = when (outcome.entity.format) {
                "PDF" -> "application/pdf"
                "XLSX" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
                else -> "text/csv"
            }
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, contentUri)
                putExtra(Intent.EXTRA_SUBJECT, outcome.entity.reportTitle)
                clipData = ClipData.newRawUri(outcome.entity.reportTitle, contentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(sendIntent, outcome.entity.reportTitle))
        }.onFailure { err ->
            Toast.makeText(context, "Share unavailable: ${err.localizedMessage}", Toast.LENGTH_LONG).show()
        }
    }
}
