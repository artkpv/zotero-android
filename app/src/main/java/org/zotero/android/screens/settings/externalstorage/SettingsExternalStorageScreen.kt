package org.zotero.android.screens.settings.externalstorage

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import org.zotero.android.architecture.Defaults
import org.zotero.android.uicomponents.CustomScaffoldM3
import org.zotero.android.uicomponents.Drawables
import org.zotero.android.uicomponents.themem3.AppThemeM3
import java.io.File
import javax.inject.Inject

/**
 * Fork: settings for reading attachments from an external, desktop-style storage folder
 * (`<KEY>/<filename>`), typically kept in sync by Syncthing. The folder is only ever read.
 */
@HiltViewModel
internal class SettingsExternalStorageViewModel @Inject constructor(
    private val defaults: Defaults,
    @ApplicationContext private val context: Context,
) : ViewModel() {

    data class State(
        val enabled: Boolean = false,
        val path: String = "",
        val hasAllFilesAccess: Boolean = false,
        val status: String = "",
    )

    var state by mutableStateOf(State())
        private set

    init {
        refresh()
    }

    fun refresh() {
        val path = defaults.getExternalStorageRoot() ?: DEFAULT_PATH
        state = State(
            enabled = defaults.isExternalStorageEnabled(),
            path = path,
            hasAllFilesAccess = hasAllFilesAccess(),
            status = describe(path),
        )
    }

    fun setEnabled(enabled: Boolean) {
        defaults.setExternalStorageRoot(state.path.trim())
        defaults.setExternalStorageEnabled(enabled)
        refresh()
    }

    fun setPath(path: String) {
        defaults.setExternalStorageRoot(path.trim())
        state = state.copy(path = path, status = describe(path))
    }

    fun onTreePicked(uri: Uri?) {
        uri ?: return
        val path = treeUriToPath(uri)
        if (path == null) {
            state = state.copy(status = "Can't convert the picked folder to a file path: $uri")
            return
        }
        setPath(path)
    }

    fun openAllFilesAccessSettings() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return
        }
        val intent = Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:${context.packageName}")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    private fun hasAllFilesAccess(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()
    }

    private fun describe(path: String): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return "Requires Android 11 or newer."
        }
        if (!hasAllFilesAccess()) {
            return "All files access is not granted, files can't be read."
        }
        val root = File(path.trim())
        if (!root.isDirectory) {
            return "Folder doesn't exist or isn't readable."
        }
        val keyFolders = root.listFiles()?.count { it.isDirectory && KEY_REGEX.matches(it.name) } ?: 0
        return "$keyFolders attachment folders found."
    }

    companion object {
        private val KEY_REGEX = Regex("^[A-Z0-9]{8}$")
        private val DEFAULT_PATH =
            File(Environment.getExternalStorageDirectory(), "Zotero/storage").absolutePath

        /** Converts an ExternalStorageProvider tree uri ("primary:Zotero/storage") to a path. */
        fun treeUriToPath(uri: Uri): String? {
            if (uri.authority != "com.android.externalstorage.documents") {
                return null
            }
            val documentId = DocumentsContract.getTreeDocumentId(uri)
            val split = documentId.split(":", limit = 2)
            val volume = split[0]
            val relative = split.getOrElse(1) { "" }
            val base = if (volume.equals("primary", ignoreCase = true)) {
                Environment.getExternalStorageDirectory().absolutePath
            } else {
                "/storage/$volume"
            }
            return if (relative.isEmpty()) base else "$base/$relative"
        }
    }
}

@Composable
internal fun SettingsExternalStorageScreen(
    onBack: () -> Unit,
    viewModel: SettingsExternalStorageViewModel = hiltViewModel(),
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val pickFolder = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> viewModel.onTreePicked(uri) }
    val state = viewModel.state

    AppThemeM3 {
        CustomScaffoldM3(
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                    title = {
                        Text(
                            text = "Attachment folder",
                            color = MaterialTheme.colorScheme.onSurface,
                            style = MaterialTheme.typography.titleLarge
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                painter = painterResource(Drawables.arrow_back_24dp),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    },
                )
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    text = "Read PDFs and EPUBs from a folder synced from Zotero desktop's storage " +
                            "(for example with Syncthing), laid out as <KEY>/<filename>. " +
                            "The folder is only read, never changed. Files missing there are not " +
                            "downloaded. Metadata and annotations sync with zotero.org as usual.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Use attachment folder",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Switch(checked = state.enabled, onCheckedChange = viewModel::setEnabled)
                }
                OutlinedTextField(
                    modifier = Modifier.fillMaxWidth(),
                    value = state.path,
                    onValueChange = viewModel::setPath,
                    label = { Text("Folder path") },
                    singleLine = true,
                )
                OutlinedButton(onClick = { pickFolder.launch(null) }) {
                    Text("Pick folder")
                }
                if (!state.hasAllFilesAccess) {
                    Button(onClick = viewModel::openAllFilesAccessSettings) {
                        Text("Grant all files access")
                    }
                }
                Text(
                    text = state.status,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Restart the app after changing these settings.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
