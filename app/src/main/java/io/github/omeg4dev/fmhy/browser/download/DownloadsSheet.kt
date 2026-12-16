package io.github.omeg4dev.fmhy.browser.download

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.omeg4dev.fmhy.browser.RiskyDownload
import io.github.omeg4dev.fmhy.browser.SiteBarKind
import io.github.omeg4dev.fmhy.browser.statusIconSpec
import io.github.omeg4dev.fmhy.browser.statusToneColor
import io.github.omeg4dev.fmhy.data.CheckPrefs
import io.github.omeg4dev.fmhy.update.ui.InstallPermissionDialog
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsSheet(
    controller: DownloadController,
    isPrivateTab: Boolean,
    onPasteLink: (String) -> Unit,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit,
    installExplained: Boolean = false,
    onInstallExplained: () -> Unit = {},
    checkPrefs: CheckPrefs,
    checks: DownloadChecks,
    onOpenUrl: (String) -> Unit,
    onOpenCheckSettings: (focusSetting: String?) -> Unit,
    onShowInSection: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val nowMs = remember { System.currentTimeMillis() }
    val items by controller.items.collectAsStateWithLifecycle()

    var isSearchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(DownloadSort.NEWEST) }
    var filter by rememberSaveable { mutableStateOf(DownloadFilter.ALL) }

    var sortMenuExpanded by remember { mutableStateOf(false) }
    var headerMenuExpanded by remember { mutableStateOf(false) }
    var showPasteDialog by remember { mutableStateOf(false) }
    var pasteText by remember { mutableStateOf("") }
    var pasteError by remember { mutableStateOf<String?>(null) }

    var pendingDeleteItem by remember { mutableStateOf<DownloadItem?>(null) }
    var pendingDiscardItem by remember { mutableStateOf<DownloadItem?>(null) }
    var pendingInstallPermissionItem by remember { mutableStateOf<DownloadItem?>(null) }

    var showSetUpChecksDialog by remember { mutableStateOf(false) }
    var pendingCheckChooserItem by remember { mutableStateOf<Pair<DownloadItem, Boolean>?>(null) }
    var viewingResultItem by remember { mutableStateOf<DownloadItem?>(null) }
    var pendingDangerousOpenItem by remember { mutableStateOf<DownloadItem?>(null) }
    var pendingDangerousInstallItem by remember { mutableStateOf<DownloadItem?>(null) }
    var pendingDangerousKeepItem by remember { mutableStateOf<DownloadItem?>(null) }
    var pendingUploadWarning by remember { mutableStateOf<Pair<ScanService, Long>?>(null) }
    var pendingUploadTooBigService by remember { mutableStateOf<ScanService?>(null) }
    var pendingNoKeyUploadService by remember { mutableStateOf<ScanService?>(null) }

    // Picked phone file state
    var pickedFileUri by remember { mutableStateOf<Uri?>(null) }
    var pickedFileName by remember { mutableStateOf("") }
    var pickedFileSize by remember { mutableStateOf(-1L) }
    var pickedFileCalculating by remember { mutableStateOf(false) }
    var pickedFileProgress by remember { mutableFloatStateOf(0f) }
    var pickedFileChecking by remember { mutableStateOf(false) }
    var pickedFileSha by remember { mutableStateOf<String?>(null) }
    var pickedFileResult by remember { mutableStateOf<ScanResult?>(null) }
    var pickedFileError by remember { mutableStateOf<String?>(null) }
    var pickedFileUploadWarningService by remember { mutableStateOf<ScanService?>(null) }
    var pickedFileUploadTooBigService by remember { mutableStateOf<ScanService?>(null) }

    val pickFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            if (checkPrefs.enabledServices.isEmpty()) {
                showSetUpChecksDialog = true
            } else {
                var name = "File"
                var size = -1L
                try {
                    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (cursor.moveToFirst()) {
                            if (nameIndex != -1) name = cursor.getString(nameIndex) ?: name
                            if (sizeIndex != -1) size = cursor.getLong(sizeIndex)
                        }
                    }
                } catch (_: Exception) {}

                pickedFileUri = uri
                pickedFileName = name
                pickedFileSize = size
                pickedFileCalculating = true
                pickedFileProgress = 0f
                pickedFileChecking = false
                pickedFileSha = null
                pickedFileResult = null
                pickedFileError = null

                scope.launch {
                    try {
                        val source = CheckSource.OfUri(context, uri, name, size)
                        val sha = checks.fingerprint(source) { bytesRead ->
                            if (size > 0) {
                                pickedFileProgress = (bytesRead.toFloat() / size).coerceIn(0f, 1f)
                            }
                        }
                        pickedFileSha = sha
                        pickedFileCalculating = false

                        if (checkPrefs.readyServices.isNotEmpty()) {
                            pickedFileChecking = true
                            val res = checks.checkFile(sha, checkPrefs.readyServices)
                            pickedFileChecking = false
                            pickedFileResult = res
                        } else {
                            onOpenUrl(ScanLinks.fileReport(checkPrefs.enabledServices.first(), sha))
                            pickedFileUri = null
                        }
                    } catch (e: Exception) {
                        pickedFileCalculating = false
                        pickedFileChecking = false
                        pickedFileError = e.message ?: "Failed to check file"
                    }
                }
            }
        }
    }

    fun submitPaste() {
        val trimmed = pasteText.trim()
        if (!DownloadRequest.isHttpUrl(trimmed)) {
            pasteError = "Enter a web address starting with http:// or https://"
        } else {
            pasteError = null
            showPasteDialog = false
            onPasteLink(trimmed)
            pasteText = ""
            onDismiss()
        }
    }

    fun triggerCheck(item: DownloadItem, isHeld: Boolean) {
        when {
            checkPrefs.readyServices.size == 2 -> {
                pendingCheckChooserItem = item to isHeld
            }
            checkPrefs.readyServices.size == 1 -> {
                if (isHeld) {
                    controller.recheckHeld(item.id, checkPrefs.readyServices)
                } else {
                    controller.checkFile(item.id, checkPrefs.readyServices)
                }
            }
            checkPrefs.readyServices.isEmpty() && checkPrefs.enabledServices.isNotEmpty() -> {
                scope.launch {
                    val sha = controller.fingerprintOf(item.id)
                    if (sha != null) {
                        onOpenUrl(ScanLinks.fileReport(checkPrefs.enabledServices.first(), sha))
                    }
                }
            }
            else -> {
                showSetUpChecksDialog = true
            }
        }
    }

    fun requestUpload(item: DownloadItem, service: ScanService) {
        val fileSize = if (item.totalBytes > 0) item.totalBytes else item.downloadedBytes
        val maxBytes = checks.client(service).maxUploadBytes
        if (fileSize > maxBytes) {
            pendingUploadTooBigService = service
        } else {
            pendingUploadWarning = service to item.id
        }
    }

    // "Upload for scan": with a key it uploads (after the warning), without one it offers the key or the website.
    fun offerUpload(item: DownloadItem, service: ScanService) {
        if (service in checkPrefs.readyServices) {
            requestUpload(item, service)
        } else {
            pendingNoKeyUploadService = service
        }
    }

    fun openFile(item: DownloadItem) {
        if (!controller.fileExists(item)) {
            onMessage("File not found")
        } else {
            val intent = controller.openIntent(item)
            try {
                if (intent != null) {
                    context.startActivity(intent)
                } else {
                    onMessage("File not found")
                }
            } catch (_: ActivityNotFoundException) {
                onMessage("No app can open this file")
            }
        }
    }

    fun installFile(item: DownloadItem) {
        if (controller.canRequestInstalls()) {
            val installIntent = controller.installIntent(item)
            try {
                if (installIntent != null) {
                    context.startActivity(installIntent)
                } else {
                    onMessage("File not found")
                }
            } catch (_: Exception) {
                onMessage("Couldn't open the installer")
            }
        } else {
            if (!installExplained) {
                pendingInstallPermissionItem = item
            } else {
                context.startActivity(controller.unknownSourcesIntent())
            }
        }
    }

    val handleDismiss: () -> Unit = {
        if (isSearchOpen) {
            isSearchOpen = false
        } else {
            onDismiss()
        }
    }

    Dialog(
        onDismissRequest = handleDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        BackHandler(enabled = isSearchOpen) {
            isSearchOpen = false
        }

        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize(),
        ) {
            Scaffold(
                contentWindowInsets = WindowInsets.systemBars,
                topBar = {
                    TopAppBar(
                        navigationIcon = {
                            IconButton(onClick = handleDismiss) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                )
                            }
                        },
                        title = {
                            if (isSearchOpen) {
                                val focusRequester = remember { FocusRequester() }
                                LaunchedEffect(Unit) {
                                    focusRequester.requestFocus()
                                }
                                TextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("Search downloads") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(focusRequester),
                                    colors = TextFieldDefaults.colors(
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent,
                                        disabledContainerColor = Color.Transparent,
                                        focusedIndicatorColor = Color.Transparent,
                                        unfocusedIndicatorColor = Color.Transparent,
                                    ),
                                    trailingIcon = {
                                        IconButton(
                                            onClick = {
                                                if (searchQuery.isNotEmpty()) {
                                                    searchQuery = ""
                                                } else {
                                                    isSearchOpen = false
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Clear search",
                                            )
                                        }
                                    },
                                )
                            } else {
                                Text("Downloads")
                            }
                        },
                        actions = {
                            if (!isSearchOpen) {
                                IconButton(onClick = { isSearchOpen = true }) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = "Search",
                                    )
                                }
                            }
                            Box {
                                IconButton(onClick = { sortMenuExpanded = true }) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Sort,
                                        contentDescription = "Sort",
                                    )
                                }
                                DropdownMenu(
                                    expanded = sortMenuExpanded,
                                    onDismissRequest = { sortMenuExpanded = false },
                                ) {
                                    for (sortOption in DownloadSort.entries) {
                                        DropdownMenuItem(
                                            text = { Text(sortOption.label) },
                                            trailingIcon = if (sort == sortOption) {
                                                {
                                                    Icon(
                                                        imageVector = Icons.Default.Check,
                                                        contentDescription = null,
                                                    )
                                                }
                                            } else null,
                                            onClick = {
                                                sort = sortOption
                                                sortMenuExpanded = false
                                            },
                                        )
                                    }
                                }
                            }
                            Box {
                                IconButton(onClick = { headerMenuExpanded = true }) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = "More",
                                    )
                                }
                                DropdownMenu(
                                    expanded = headerMenuExpanded,
                                    onDismissRequest = { headerMenuExpanded = false },
                                ) {
                                    val hasFinishedItems = items.any { it.status == DownloadStatus.FINISHED }
                                    DropdownMenuItem(
                                        text = { Text("Clear finished") },
                                        enabled = hasFinishedItems,
                                        onClick = {
                                            headerMenuExpanded = false
                                            controller.clearFinished()
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Paste a link") },
                                        onClick = {
                                            headerMenuExpanded = false
                                            showPasteDialog = true
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Check a file from the phone") },
                                        onClick = {
                                            headerMenuExpanded = false
                                            pickFileLauncher.launch(arrayOf("*/*"))
                                        },
                                    )
                                }
                            }
                        },
                    )
                },
            ) { innerPadding ->
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding()),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val isTablet = maxWidth >= 840.dp
                    Column(
                        modifier = if (isTablet) {
                            Modifier
                                .widthIn(max = 720.dp)
                                .fillMaxHeight()
                        } else {
                            Modifier.fillMaxSize()
                        },
                    ) {
                        // Filter chips row
                        val counts = remember(items) { DownloadsView.counts(items) }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            for (chipFilter in DownloadFilter.entries) {
                                FilterChip(
                                    selected = filter == chipFilter,
                                    onClick = { filter = chipFilter },
                                    label = { Text("${chipFilter.label} ${counts[chipFilter] ?: 0}") },
                                )
                            }
                        }

                        // Visible items
                        val visibleItems = remember(items, filter, searchQuery, sort) {
                            DownloadsView.apply(items, filter, searchQuery, sort)
                        }

                        if (visibleItems.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    val emptyText = if (items.isEmpty()) "No downloads yet" else "No downloads match"
                                    Text(
                                        text = emptyText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    if (items.isNotEmpty() && searchQuery.isNotBlank()) {
                                        TextButton(onClick = { searchQuery = "" }) {
                                            Text("Clear search")
                                        }
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentPadding = PaddingValues(
                                    start = 0.dp,
                                    end = 0.dp,
                                    top = 0.dp,
                                    bottom = innerPadding.calculateBottomPadding() + 24.dp,
                                ),
                            ) {
                                items(
                                    items = visibleItems,
                                    key = { it.id },
                                    contentType = { "download_row" },
                                ) { item ->
                                    DownloadEntryRow(
                                        item = item,
                                        controller = controller,
                                        checkPrefs = checkPrefs,
                                        nowMs = nowMs,
                                        onOpenUrl = onOpenUrl,
                                        onMessage = onMessage,
                                        onInstallClick = { installFile(item) },
                                        onDeleteClick = { pendingDeleteItem = item },
                                        onCheckFinished = { triggerCheck(it, isHeld = false) },
                                        onKeepClick = { heldItem ->
                                            if (heldItem.check?.verdict == ScanVerdict.DANGEROUS) {
                                                pendingDangerousKeepItem = heldItem
                                            } else {
                                                controller.keep(heldItem.id)
                                            }
                                        },
                                        onDiscardClick = { heldItem ->
                                            pendingDiscardItem = heldItem
                                        },
                                        onCheckHeldClick = { triggerCheck(it, isHeld = true) },
                                        onUploadHeldClick = { heldItem, service ->
                                            offerUpload(heldItem, service)
                                        },
                                        onUploadChip = { downloadItem, service ->
                                            offerUpload(downloadItem, service)
                                        },
                                        onShowResult = { viewingResultItem = it },
                                        onDangerousOpenClick = { pendingDangerousOpenItem = it },
                                        onDangerousInstallClick = { pendingDangerousInstallItem = it },
                                        onShowInSection = onShowInSection,
                                    )
                                    HorizontalDivider(
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPasteDialog) {
        AlertDialog(
            onDismissRequest = {
                showPasteDialog = false
                pasteError = null
            },
            title = { Text("Paste a link") },
            text = {
                OutlinedTextField(
                    value = pasteText,
                    onValueChange = {
                        pasteText = it
                        if (pasteError != null) pasteError = null
                    },
                    placeholder = { Text("Paste a link") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(onGo = { submitPaste() }),
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                                val text = cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()
                                if (!text.isNullOrBlank()) {
                                    pasteText = text
                                    if (pasteError != null) pasteError = null
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentPaste,
                                contentDescription = "Paste",
                            )
                        }
                    },
                    isError = pasteError != null,
                    supportingText = if (pasteError != null) {
                        {
                            Text(
                                text = pasteError!!,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    } else null,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                FilledTonalButton(
                    onClick = { submitPaste() },
                ) {
                    Text("Download")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showPasteDialog = false
                        pasteError = null
                    }
                ) {
                    Text("Cancel")
                }
            },
        )
    }

    if (pendingDeleteItem != null) {
        val toDelete = pendingDeleteItem!!
        AlertDialog(
            onDismissRequest = { pendingDeleteItem = null },
            title = { Text("Delete file?") },
            text = { Text("“${toDelete.fileName}” will be deleted from your phone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        controller.deleteFile(toDelete.id)
                        pendingDeleteItem = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteItem = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (pendingDiscardItem != null) {
        val toDiscard = pendingDiscardItem!!
        AlertDialog(
            onDismissRequest = { pendingDiscardItem = null },
            title = { Text("Delete file?") },
            text = { Text("“${toDiscard.fileName}” will be deleted.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        controller.discard(toDiscard.id)
                        pendingDiscardItem = null
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDiscardItem = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    if (pendingInstallPermissionItem != null) {
        InstallPermissionDialog(
            onConfirm = {
                pendingInstallPermissionItem = null
                onInstallExplained()
                context.startActivity(controller.unknownSourcesIntent())
            },
            onDismiss = {
                pendingInstallPermissionItem = null
            },
        )
    }

    if (showSetUpChecksDialog) {
        SetUpChecksDialog(
            onOpenSettings = {
                showSetUpChecksDialog = false
                onOpenCheckSettings(null)
            },
            onDismiss = { showSetUpChecksDialog = false },
        )
    }

    if (pendingCheckChooserItem != null) {
        val (itemToCheck, isHeld) = pendingCheckChooserItem!!
        CheckChooserDialog(
            onChoose = { services ->
                pendingCheckChooserItem = null
                if (isHeld) {
                    controller.recheckHeld(itemToCheck.id, services)
                } else {
                    controller.checkFile(itemToCheck.id, services)
                }
            },
            onDismiss = { pendingCheckChooserItem = null },
        )
    }

    if (pendingDangerousOpenItem != null) {
        val dangerousItem = pendingDangerousOpenItem!!
        DangerousActionConfirmDialog(
            isInstall = false,
            onConfirm = {
                pendingDangerousOpenItem = null
                openFile(dangerousItem)
            },
            onDismiss = { pendingDangerousOpenItem = null },
        )
    }

    if (pendingDangerousInstallItem != null) {
        val dangerousItem = pendingDangerousInstallItem!!
        DangerousActionConfirmDialog(
            isInstall = true,
            onConfirm = {
                pendingDangerousInstallItem = null
                installFile(dangerousItem)
            },
            onDismiss = { pendingDangerousInstallItem = null },
        )
    }

    if (pendingDangerousKeepItem != null) {
        val dangerousItem = pendingDangerousKeepItem!!
        DangerousKeepConfirmDialog(
            onConfirm = {
                pendingDangerousKeepItem = null
                controller.keep(dangerousItem.id)
            },
            onDismiss = { pendingDangerousKeepItem = null },
        )
    }

    if (pendingUploadWarning != null) {
        val (service, itemId) = pendingUploadWarning!!
        UploadWarningDialog(
            service = service,
            onUpload = {
                pendingUploadWarning = null
                controller.upload(itemId, service)
            },
            onDismiss = { pendingUploadWarning = null },
        )
    }

    pendingNoKeyUploadService?.let { service ->
        UploadNeedsKeyDialog(
            service = service,
            onAddKey = {
                onOpenCheckSettings(
                    when (service) {
                        ScanService.VIRUSTOTAL -> "downloads.virustotal_key"
                        ScanService.HYBRID_ANALYSIS -> "downloads.hybrid_analysis_key"
                    },
                )
            },
            onOpenUploadPage = { onOpenUrl(ScanLinks.uploadPage(service)) },
            onDismiss = { pendingNoKeyUploadService = null },
        )
    }

    if (pendingUploadTooBigService != null) {
        val service = pendingUploadTooBigService!!
        UploadTooBigDialog(
            service = service,
            onOpenWebsite = {
                pendingUploadTooBigService = null
                onOpenUrl(ScanLinks.uploadPage(service))
            },
            onDismiss = { pendingUploadTooBigService = null },
        )
    }

    if (viewingResultItem != null) {
        val item = items.firstOrNull { it.id == viewingResultItem!!.id } ?: viewingResultItem!!
        val result = item.check
        if (result != null) {
            val uploadableServices = result.services
                .filter { sr ->
                    sr.verdict == ScanVerdict.UNKNOWN &&
                        sr.error == null &&
                        result.pending.none { it.service == sr.service }
                }
                .map { it.service }
            val canRetry = result.services.any { it.error == ScanError.OFFLINE || it.error == ScanError.OTHER }
            val isHeld = item.status == DownloadStatus.AWAITING_DECISION || item.status == DownloadStatus.CHECKING

            AlertDialog(
                onDismissRequest = { viewingResultItem = null },
                title = { Text("File check") },
                text = {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = CheckUiText.checkedLine(result, nowMs),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        ScanResultView(
                            result = result,
                            onOpenReport = onOpenUrl,
                            isLink = false,
                        )
                        if (uploadableServices.isNotEmpty() || canRetry) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                for (service in uploadableServices) {
                                    TextButton(
                                        onClick = { offerUpload(item, service) },
                                    ) {
                                        Text("Upload to ${service.label}")
                                    }
                                }
                                if (canRetry) {
                                    TextButton(
                                        onClick = {
                                            viewingResultItem = null
                                            triggerCheck(item, isHeld = isHeld)
                                        },
                                    ) {
                                        Text("Retry")
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    Row(
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        for (serviceRes in result.services) {
                            if (serviceRes.error in setOf(ScanError.BAD_KEY, ScanError.LIMIT, ScanError.TOO_BIG, ScanError.OFFLINE)) {
                                TextButton(
                                    onClick = {
                                        if (serviceRes.error == ScanError.TOO_BIG) {
                                            onOpenUrl(ScanLinks.uploadPage(serviceRes.service))
                                        } else {
                                            val sha = result.sha256
                                            if (sha != null) {
                                                onOpenUrl(ScanLinks.fileReport(serviceRes.service, sha))
                                            } else {
                                                onOpenUrl(ScanLinks.uploadPage(serviceRes.service))
                                            }
                                        }
                                    }
                                ) {
                                    Text("Open website")
                                }
                            }
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewingResultItem = null }) {
                        Text("Close")
                    }
                },
            )
        }
    }

    if (pickedFileUri != null) {
        AlertDialog(
            onDismissRequest = { pickedFileUri = null },
            title = { Text("Check a file") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = pickedFileName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (pickedFileSize > 0) {
                        Text(
                            text = "Size: ${DownloadPolicy.formatBytes(pickedFileSize)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (pickedFileCalculating) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Calculating fingerprint…",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            if (pickedFileSize > 0) {
                                LinearProgressIndicator(
                                    progress = { pickedFileProgress },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                        }
                    }

                    if (pickedFileChecking) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 4.dp),
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Checking…",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }

                    if (pickedFileResult != null) {
                        ScanResultView(
                            result = pickedFileResult!!,
                            onOpenReport = onOpenUrl,
                            isLink = false,
                        )
                    }

                    if (pickedFileError != null) {
                        Text(
                            text = pickedFileError!!,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                Row(
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    pickedFileResult?.let { res ->
                        for (serviceRes in res.services) {
                            if (serviceRes.error in setOf(ScanError.BAD_KEY, ScanError.LIMIT, ScanError.TOO_BIG, ScanError.OFFLINE)) {
                                TextButton(
                                    onClick = {
                                        if (serviceRes.error == ScanError.TOO_BIG) {
                                            onOpenUrl(ScanLinks.uploadPage(serviceRes.service))
                                        } else {
                                            val sha = res.sha256
                                            if (sha != null) {
                                                onOpenUrl(ScanLinks.fileReport(serviceRes.service, sha))
                                            } else {
                                                onOpenUrl(ScanLinks.uploadPage(serviceRes.service))
                                            }
                                        }
                                    }
                                ) {
                                    Text("Open website")
                                }
                            }
                        }

                        val unknownReadyService = checkPrefs.readyServices.firstOrNull { ready ->
                            val sr = res.services.firstOrNull { it.service == ready }
                            sr?.verdict == ScanVerdict.UNKNOWN && sr?.error == null
                        }
                        if (unknownReadyService != null) {
                            TextButton(
                                onClick = {
                                    val maxBytes = checks.client(unknownReadyService).maxUploadBytes
                                    if (pickedFileSize > maxBytes) {
                                        pickedFileUploadTooBigService = unknownReadyService
                                    } else {
                                        pickedFileUploadWarningService = unknownReadyService
                                    }
                                }
                            ) {
                                Text("Upload for scan")
                            }
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { pickedFileUri = null }) {
                    Text("Close")
                }
            },
        )
    }

    if (pickedFileUploadWarningService != null) {
        val service = pickedFileUploadWarningService!!
        val uri = pickedFileUri
        val sha = pickedFileSha
        val name = pickedFileName
        val size = pickedFileSize
        UploadWarningDialog(
            service = service,
            onUpload = {
                pickedFileUploadWarningService = null
                if (uri != null && sha != null) {
                    scope.launch {
                        val source = CheckSource.OfUri(context, uri, name, size)
                        val uploadRes = checks.upload(source, sha, service, pickedFileResult)
                        pickedFileResult = uploadRes
                        if (uploadRes.isRunning) {
                            val notifyName = if (isPrivateTab) null else name
                            checks.trackInBackground(uploadRes, notifyName)
                        }
                    }
                }
            },
            onDismiss = { pickedFileUploadWarningService = null },
        )
    }

    if (pickedFileUploadTooBigService != null) {
        val service = pickedFileUploadTooBigService!!
        UploadTooBigDialog(
            service = service,
            onOpenWebsite = {
                pickedFileUploadTooBigService = null
                onOpenUrl(ScanLinks.uploadPage(service))
            },
            onDismiss = { pickedFileUploadTooBigService = null },
        )
    }
}

@Composable
private fun DownloadEntryRow(
    item: DownloadItem,
    controller: DownloadController,
    checkPrefs: CheckPrefs,
    nowMs: Long,
    onOpenUrl: (String) -> Unit,
    onMessage: (String) -> Unit,
    onInstallClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onCheckFinished: (DownloadItem) -> Unit,
    onKeepClick: (DownloadItem) -> Unit,
    onDiscardClick: (DownloadItem) -> Unit,
    onCheckHeldClick: (DownloadItem) -> Unit,
    onUploadHeldClick: (DownloadItem, ScanService) -> Unit,
    onUploadChip: (DownloadItem, ScanService) -> Unit,
    onShowResult: (DownloadItem) -> Unit,
    onDangerousOpenClick: (DownloadItem) -> Unit,
    onDangerousInstallClick: (DownloadItem) -> Unit,
    onShowInSection: (String) -> Unit = {},
) {
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }
    var showFmhyStatusDialog by remember { mutableStateOf(false) }

    val isFinished = item.status == DownloadStatus.FINISHED
    var baseModifier = Modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 72.dp)
    if (item.check?.verdict == ScanVerdict.DANGEROUS) {
        baseModifier = baseModifier.background(MaterialTheme.colorScheme.error.copy(alpha = 0.08f))
    }
    val rowModifier = if (isFinished) {
        baseModifier
            .clickable {
                if (CheckPolicy.needsExtraConfirm(item)) {
                    onDangerousOpenClick(item)
                } else if (!controller.fileExists(item)) {
                    onMessage("File not found")
                } else {
                    val intent = controller.openIntent(item)
                    try {
                        if (intent != null) {
                            context.startActivity(intent)
                        } else {
                            onMessage("File not found")
                        }
                    } catch (_: ActivityNotFoundException) {
                        onMessage("No app can open this file")
                    }
                }
            }
            .padding(horizontal = 16.dp, vertical = 12.dp)
    } else {
        baseModifier.padding(horizontal = 16.dp, vertical = 12.dp)
    }

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val isFailed = item.status == DownloadStatus.FAILED
        val iconContainerColor = if (isFailed) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.secondaryContainer
        }
        val iconContentColor = if (isFailed) {
            MaterialTheme.colorScheme.onErrorContainer
        } else {
            MaterialTheme.colorScheme.onSecondaryContainer
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = iconContainerColor,
            modifier = Modifier.size(40.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize(),
            ) {
                Icon(
                    imageVector = itemIcon(item),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = iconContentColor,
                )
            }
        }

        Spacer(modifier = Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.fileName,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            val sizeKnown = when {
                item.totalBytes > 0 -> DownloadPolicy.formatBytes(item.totalBytes)
                item.downloadedBytes > 0 -> DownloadPolicy.formatBytes(item.downloadedBytes)
                else -> null
            }

            val metaLine = when (item.status) {
                DownloadStatus.RUNNING -> {
                    DownloadPolicy.progressLine(
                        downloaded = item.downloadedBytes,
                        total = item.totalBytes,
                        speedBps = item.speedBps,
                        etaSeconds = item.etaSeconds,
                    )
                }
                DownloadStatus.FINISHED -> {
                    listOfNotNull(sizeKnown, item.sourceHost.ifBlank { null }).joinToString(" · ")
                }
                DownloadStatus.FAILED -> {
                    if (!item.error.isNullOrBlank()) "Failed: ${item.error}" else "Failed"
                }
                else -> {
                    listOfNotNull(item.status.label, sizeKnown).joinToString(" · ")
                }
            }

            val fmhy = item.fmhy
            val showFmhyBadge = fmhy != null && checkPrefs.fmhyDownloadStatus

            if (metaLine.isNotEmpty() || showFmhyBadge) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (metaLine.isNotEmpty()) {
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (item.status == DownloadStatus.FAILED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (item.status == DownloadStatus.FAILED) 2 else 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = if (showFmhyBadge) Modifier.weight(1f, fill = false) else Modifier,
                        )
                    }
                    if (fmhy != null && checkPrefs.fmhyDownloadStatus) {
                        val siteBarKind = when (fmhy.kind) {
                            SourceKind.STARRED -> SiteBarKind.STARRED
                            SourceKind.LISTED -> SiteBarKind.LISTED
                            SourceKind.NOT_LISTED -> SiteBarKind.NOT_ON_FMHY
                            SourceKind.UNSAFE,
                            SourceKind.LOOKALIKE -> SiteBarKind.UNSAFE
                        }
                        val spec = statusIconSpec(siteBarKind)
                        val toneColor = statusToneColor(spec.tone)

                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = toneColor.copy(alpha = 0.12f),
                            modifier = Modifier.clickable { showFmhyStatusDialog = true },
                        ) {
                            Text(
                                text = DownloadSourceText.badge(fmhy.kind),
                                style = MaterialTheme.typography.labelSmall,
                                color = toneColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
            }

            if (showFmhyStatusDialog && item.fmhy != null) {
                val status = item.fmhy
                val titleWithMirror = DownloadSourceText.title(status.kind, status.lookalikeOf) +
                    if (status.isMirror) DownloadSourceText.mirrorSuffix else ""
                AlertDialog(
                    onDismissRequest = { showFmhyStatusDialog = false },
                    title = { Text("FMHY status") },
                    text = {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = titleWithMirror,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            if (status.differs && status.pageHost != null) {
                                Text(
                                    text = DownloadSourceText.differsLine(status.pageHost, status.fileHost),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Text(
                                text = "Status at download time. " + DownloadSourceText.dateLabel(status.wikiDateMs),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = DownloadSourceText.REMINDER,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    confirmButton = {
                        Row(
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if ((status.kind == SourceKind.STARRED || status.kind == SourceKind.LISTED) && status.entryId != null) {
                                TextButton(
                                    onClick = {
                                        showFmhyStatusDialog = false
                                        onShowInSection(status.entryId)
                                    }
                                ) {
                                    Text("Show in section")
                                }
                            }
                            TextButton(onClick = { showFmhyStatusDialog = false }) {
                                Text("Close")
                            }
                        }
                    },
                )
            }

            // Progress bar (active downloading only)
            if (!isFinished && item.status != DownloadStatus.CHECKING && item.status != DownloadStatus.AWAITING_DECISION) {
                val hideProgress = (item.status == DownloadStatus.WAITING ||
                    item.status == DownloadStatus.WAITING_WIFI ||
                    item.status == DownloadStatus.FAILED) && item.downloadedBytes == 0L

                if (!hideProgress) {
                    val fraction = item.fraction
                    if (fraction != null) {
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            strokeCap = StrokeCap.Round,
                        )
                    } else if (item.status == DownloadStatus.RUNNING) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            strokeCap = StrokeCap.Round,
                        )
                    }
                }
            }

            // Check chips on any entry with check != null
            if (item.check != null) {
                val chips = remember(item.check, checkPrefs.readyServices) {
                    CheckChips.build(
                        result = item.check,
                        readyServices = checkPrefs.readyServices,
                    )
                }
                if (chips.isNotEmpty()) {
                    CheckChipRow(
                        chips = chips,
                        onClick = { chip ->
                            when (chip.action) {
                                CheckChipAction.SHOW_RESULT -> onShowResult(item)
                                CheckChipAction.OPEN_REPORT -> {
                                    val sha = item.check.sha256
                                    val service = chip.service
                                    if (sha != null && service != null) {
                                        onOpenUrl(ScanLinks.fileReport(service, sha))
                                    } else {
                                        onShowResult(item)
                                    }
                                }
                                CheckChipAction.UPLOAD, CheckChipAction.TOO_BIG -> {
                                    val service = chip.service ?: CheckPolicy.uploadService(
                                        check = item.check,
                                        readyServices = checkPrefs.readyServices,
                                        checking = false,
                                        riskyOrUnlisted = false,
                                    )
                                    if (service != null) {
                                        onUploadChip(item, service)
                                    }
                                }
                                CheckChipAction.RETRY -> {
                                    val isHeld = item.status == DownloadStatus.AWAITING_DECISION || item.status == DownloadStatus.CHECKING
                                    if (isHeld) {
                                        onCheckHeldClick(item)
                                    } else {
                                        onCheckFinished(item)
                                    }
                                }
                            }
                        },
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }

            // Checking indicator
            if (item.checking) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(12.dp),
                        strokeWidth = 1.5.dp,
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Checking…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Dangerous finished entry red warning
            if (isFinished && item.check?.verdict == ScanVerdict.DANGEROUS) {
                Text(
                    text = "This file was flagged as dangerous. Delete it unless you are sure.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            // Status notes
            if (item.status == DownloadStatus.RUNNING && item.restartNote) {
                Text(
                    text = "Started again from the beginning",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (item.status == DownloadStatus.WAITING && item.restartNote) {
                Text(
                    text = "Started again from the beginning",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (item.status == DownloadStatus.FAILED && !item.resumable) {
                Text(
                    text = "This site doesn't allow resuming. Retry starts again.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (item.status == DownloadStatus.AWAITING_DECISION && item.check == null && !item.checking) {
                Text(
                    text = "Not checked yet",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Buttons row for AWAITING_DECISION
            if (item.status == DownloadStatus.AWAITING_DECISION) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val isDangerous = item.check?.verdict == ScanVerdict.DANGEROUS

                    @Composable
                    fun DeleteButton() {
                        TextButton(
                            onClick = { onDiscardClick(item) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                            colors = if (isDangerous) {
                                ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                            } else {
                                ButtonDefaults.textButtonColors()
                            },
                        ) {
                            Text("Delete")
                        }
                    }

                    @Composable
                    fun KeepButton() {
                        TextButton(
                            onClick = { onKeepClick(item) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Keep")
                        }
                    }

                    if (isDangerous) {
                        DeleteButton()
                        KeepButton()
                    } else {
                        KeepButton()
                        DeleteButton()
                    }

                    if (item.check == null && !item.checking) {
                        TextButton(
                            onClick = { onCheckHeldClick(item) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Check")
                        }
                    }

                    val heldUploadService = CheckPolicy.uploadService(
                        check = item.check,
                        readyServices = checkPrefs.readyServices,
                        checking = item.checking,
                        riskyOrUnlisted = false,
                    )
                    if (heldUploadService != null) {
                        TextButton(
                            onClick = { onUploadHeldClick(item, heldUploadService) },
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        ) {
                            Text("Upload for scan")
                        }
                    }
                }
            }

            // Buttons row for CHECKING
            if (item.status == DownloadStatus.CHECKING) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.Start,
                ) {
                    TextButton(
                        onClick = { onDiscardClick(item) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                    ) {
                        Text("Delete")
                    }
                }
            }

            // Suggestion: Check file on Finished rows
            val isUnlistedOrUnsafeSource = item.fmhy?.kind in setOf(SourceKind.NOT_LISTED, SourceKind.UNSAFE, SourceKind.LOOKALIKE)
            val isRiskyFile = RiskyDownload.isRiskyExtension(item.fileName)
            if (isFinished && item.check == null && !item.checking && (isUnlistedOrUnsafeSource || isRiskyFile) && checkPrefs.readyServices.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    horizontalArrangement = Arrangement.Start,
                ) {
                    TextButton(
                        onClick = { onCheckFinished(item) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp),
                        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                    ) {
                        Text("Check file")
                    }
                }
            }

            // Nobody has scanned this file: the upload stays visible as a button, not only inside the chip.
            val finishedUploadService = if (isFinished) {
                CheckPolicy.uploadService(
                    check = item.check,
                    readyServices = checkPrefs.readyServices,
                    checking = item.checking,
                    riskyOrUnlisted = isUnlistedOrUnsafeSource || isRiskyFile,
                )
            } else {
                null
            }
            if (finishedUploadService != null) {
                TextButton(
                    onClick = { onUploadChip(item, finishedUploadService) },
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .defaultMinSize(minHeight = 48.dp),
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                ) {
                    Text("Upload for scan")
                }
            }
        }

        Spacer(modifier = Modifier.width(8.dp))

        // Trailing action buttons
        if (!isFinished && item.status != DownloadStatus.CHECKING && item.status != DownloadStatus.AWAITING_DECISION) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                when (item.status) {
                    DownloadStatus.RUNNING, DownloadStatus.WAITING, DownloadStatus.WAITING_WIFI -> {
                        IconButton(onClick = { controller.pause(item.id) }) {
                            Icon(Icons.Default.Pause, contentDescription = "Pause")
                        }
                    }
                    DownloadStatus.PAUSED -> {
                        IconButton(onClick = { controller.resume(item.id) }) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Resume")
                        }
                    }
                    DownloadStatus.FAILED -> {
                        IconButton(onClick = { controller.retry(item.id) }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Retry")
                        }
                    }
                    DownloadStatus.CHECKING, DownloadStatus.AWAITING_DECISION, DownloadStatus.FINISHED -> {}
                }
                IconButton(onClick = { controller.cancel(item.id) }) {
                    Icon(Icons.Default.Close, contentDescription = "Cancel")
                }
            }
        } else if (isFinished) {
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More")
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    val isDangerous = item.check?.verdict == ScanVerdict.DANGEROUS
                    val checkLabel = if (item.check != null) "Check again" else "Check file"

                    @Composable
                    fun ShareMenuItem() {
                        DropdownMenuItem(
                            text = { Text("Share") },
                            onClick = {
                                menuExpanded = false
                                val shareIntent = controller.shareIntent(item)
                                if (shareIntent != null) {
                                    try {
                                        context.startActivity(shareIntent)
                                    } catch (_: Exception) {}
                                }
                            },
                        )
                    }

                    @Composable
                    fun CheckMenuItem() {
                        DropdownMenuItem(
                            text = { Text(checkLabel) },
                            onClick = {
                                menuExpanded = false
                                onCheckFinished(item)
                            },
                        )
                    }

                    @Composable
                    fun InstallMenuItem() {
                        if (item.isApk) {
                            DropdownMenuItem(
                                text = { Text("Install") },
                                onClick = {
                                    menuExpanded = false
                                    if (CheckPolicy.needsExtraConfirm(item)) {
                                        onDangerousInstallClick(item)
                                    } else {
                                        onInstallClick()
                                    }
                                },
                            )
                        }
                    }

                    @Composable
                    fun DeleteMenuItem() {
                        DropdownMenuItem(
                            text = { Text("Delete file") },
                            onClick = {
                                menuExpanded = false
                                onDeleteClick()
                            },
                        )
                    }

                    @Composable
                    fun RemoveMenuItem() {
                        DropdownMenuItem(
                            text = { Text("Remove from list") },
                            onClick = {
                                menuExpanded = false
                                controller.removeFromList(item.id)
                            },
                        )
                    }

                    if (isDangerous) {
                        DeleteMenuItem()
                        ShareMenuItem()
                        CheckMenuItem()
                        InstallMenuItem()
                        RemoveMenuItem()
                    } else {
                        ShareMenuItem()
                        CheckMenuItem()
                        InstallMenuItem()
                        DeleteMenuItem()
                        RemoveMenuItem()
                    }
                }
            }
        }
    }
}

private fun itemIcon(item: DownloadItem): ImageVector {
    if (item.isApk) return Icons.Default.Android
    val ext = item.fileName.substringAfterLast('.', "").lowercase()
    if (item.mimeType.startsWith("video/", ignoreCase = true) || ext in setOf("mp4", "mkv", "webm", "avi", "mov", "flv", "wmv", "m4v")) {
        return Icons.Default.Movie
    }
    if (ext in setOf("zip", "7z", "rar", "tar", "gz", "bz2", "xz") ||
        item.mimeType.contains("zip") || item.mimeType.contains("compressed") || item.mimeType.contains("tar")
    ) {
        return Icons.Default.FolderZip
    }
    return Icons.AutoMirrored.Filled.InsertDriveFile
}
