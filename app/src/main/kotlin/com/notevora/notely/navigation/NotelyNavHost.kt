package com.notevora.notely.navigation

import android.net.Uri
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.notevora.notely.domain.model.NoteType
import com.notevora.notely.feature.backup.BackupRestoreScreen
import com.notevora.notely.feature.backup.BackupViewModel
import com.notevora.notely.feature.backup.ImportExportScreen
import com.notevora.notely.feature.backup.RecoveryKeyManagerScreen
import com.notevora.notely.feature.editor.NoteEditorScreen
import com.notevora.notely.feature.editor.NoteEditorViewModel
import com.notevora.notely.feature.handwriting.HandwritingDrawingScreen
import com.notevora.notely.feature.handwriting.HandwritingViewModel
import com.notevora.notely.feature.notes.AttachmentsScreen
import com.notevora.notely.feature.notes.CalendarViewScreen
import com.notevora.notely.feature.notes.FoldersScreen
import com.notevora.notely.feature.notes.HomeScreen
import com.notevora.notely.feature.notes.NotesFilterListScreen
import com.notevora.notely.feature.notes.NotesViewModel
import com.notevora.notely.feature.notes.RemindersScreen
import com.notevora.notely.feature.notes.TagsScreen
import com.notevora.notely.feature.notes.TimelineViewScreen
import com.notevora.notely.feature.ocr.OcrResultsScreen
import com.notevora.notely.feature.ocr.OcrScannerScreen
import com.notevora.notely.feature.ocr.OcrViewModel
import com.notevora.notely.feature.search.SearchScreen
import com.notevora.notely.feature.search.SearchViewModel
import com.notevora.notely.feature.security.AppLockSettingsScreen
import com.notevora.notely.feature.security.SecurityEncryptionScreen
import com.notevora.notely.feature.security.SecurityViewModel
import com.notevora.notely.feature.settings.AboutApplicationScreen
import com.notevora.notely.feature.settings.GeneralSettingsScreen
import com.notevora.notely.feature.settings.SettingsViewModel
import com.notevora.notely.feature.settings.StorageDashboardScreen
import com.notevora.notely.feature.settings.ThemeCustomizationScreen
import com.notevora.notely.feature.transcription.SpeechLanguageManagerScreen
import com.notevora.notely.feature.transcription.SynchronizedTranscriptScreen
import com.notevora.notely.feature.transcription.TranscriptionViewModel
import com.notevora.notely.feature.voice.AudioPlayerScreen
import com.notevora.notely.feature.voice.VoiceRecordingScreen
import com.notevora.notely.feature.voice.VoiceViewModel

object Routes {
    const val HOME = "home"
    const val ALL_NOTES = "all_notes"
    const val FOLDERS = "folders"
    const val NESTED_FOLDER = "folders/{folderId}"
    const val TAGS = "tags"
    const val FAVORITES = "favorites"
    const val PINNED = "pinned"
    const val ARCHIVE = "archive"
    const val TRASH = "trash"
    const val SEARCH = "search"
    const val CALENDAR = "calendar"
    const val TIMELINE = "timeline"
    const val REMINDERS = "reminders"
    const val ATTACHMENTS = "attachments"

    const val NOTE_EDITOR = "editor?noteId={noteId}&type={type}&rich={rich}&checklist={checklist}"
    const val VOICE_RECORDER = "voice_recorder?noteId={noteId}"
    const val AUDIO_PLAYER = "audio_player/{recordingId}"
    const val SYNCED_TRANSCRIPT = "synced_transcript/{recordingId}"
    const val LANGUAGE_MANAGER = "language_manager"

    const val DRAWING = "drawing?noteId={noteId}&drawingId={drawingId}&handwriting={handwriting}"
    const val OCR_SCANNER = "ocr_scanner?noteId={noteId}"
    const val OCR_RESULTS = "ocr_results"

    const val BACKUP_RESTORE = "backup_restore"
    const val IMPORT_EXPORT = "import_export?noteIds={noteIds}"
    const val RECOVERY_MANAGER = "recovery_manager"
    const val SECURITY_DASHBOARD = "security_dashboard"
    const val APP_LOCK_SETTINGS = "app_lock_settings"

    const val SETTINGS = "settings"
    const val THEME_CUSTOMIZATION = "theme_customization"
    const val STORAGE_DASHBOARD = "storage_dashboard"
    const val ABOUT = "about"

    fun editor(noteId: String? = null, type: NoteType = NoteType.TEXT, rich: Boolean = false, checklist: Boolean = false): String {
        val nid = Uri.encode(noteId ?: "")
        return "editor?noteId=$nid&type=${type.name}&rich=$rich&checklist=$checklist"
    }

    fun nestedFolder(folderId: String) = "folders/${Uri.encode(folderId)}"
    fun voiceRecorder(noteId: String? = null) = "voice_recorder?noteId=${Uri.encode(noteId ?: "")}"
    fun audioPlayer(recordingId: String) = "audio_player/${Uri.encode(recordingId)}"
    fun syncedTranscript(recordingId: String) = "synced_transcript/${Uri.encode(recordingId)}"
    fun drawing(noteId: String? = null, drawingId: String? = null, handwriting: Boolean = false) =
        "drawing?noteId=${Uri.encode(noteId ?: "")}&drawingId=${Uri.encode(drawingId ?: "")}&handwriting=$handwriting"

    fun ocrScanner(noteId: String? = null) = "ocr_scanner?noteId=${Uri.encode(noteId ?: "")}"
    fun importExport(noteIds: Set<String> = emptySet()) =
        "import_export?noteIds=${Uri.encode(noteIds.joinToString(","))}"
}

@Composable
fun NotelyNavHost(
    isTabletExpanded: Boolean,
    securityViewModel: SecurityViewModel,
    settingsViewModel: SettingsViewModel,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val topLevelRoutes = setOf(Routes.HOME, Routes.FOLDERS, Routes.SEARCH, Routes.FAVORITES, Routes.SETTINGS)
    val showTopLevelNav = currentRoute in topLevelRoutes

    val navItems = listOf(
        Triple(Routes.HOME, "Notes", Icons.Outlined.Home),
        Triple(Routes.FOLDERS, "Folders", Icons.Outlined.Folder),
        Triple(Routes.SEARCH, "Search", Icons.Outlined.Search),
        Triple(Routes.FAVORITES, "Favorites", Icons.Outlined.Favorite),
        Triple(Routes.SETTINGS, "Settings", Icons.Outlined.Settings),
    )

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showTopLevelNav && !isTabletExpanded) {
                NavigationBar {
                    navItems.forEach { (route, label, icon) ->
                        NavigationBarItem(
                            selected = currentRoute == route,
                            onClick = { navigateTopLevel(route) },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) },
                        )
                    }
                }
            }
        },
    ) { outerPadding ->
        val bottomInsets = PaddingValues(bottom = outerPadding.calculateBottomPadding())
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottomInsets)
                .consumeWindowInsets(bottomInsets),
        ) {
            if (showTopLevelNav && isTabletExpanded) {
                NavigationRail {
                    navItems.forEach { (route, label, icon) ->
                        NavigationRailItem(
                            selected = currentRoute == route,
                            onClick = { navigateTopLevel(route) },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label) },
                        )
                    }
                }
            }

            // Shared Scoped ViewModels for cohesive workflows
            val notesViewModel: NotesViewModel = hiltViewModel()
            val ocrViewModel: OcrViewModel = hiltViewModel()

            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                modifier = Modifier.weight(1f).fillMaxSize(),
                enterTransition = { fadeIn(tween(100)) },
                exitTransition = { fadeOut(tween(80)) },
                popEnterTransition = { fadeIn(tween(90)) },
                popExitTransition = { fadeOut(tween(90)) },
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        viewModel = notesViewModel,
                        isTabletExpanded = isTabletExpanded,
                        onOpenNote = { id -> navController.navigate(Routes.editor(noteId = id)) },
                        onCreateNote = { type ->
                            navController.navigate(
                                Routes.editor(
                                    noteId = null,
                                    type = type,
                                    rich = type == NoteType.TEXT,
                                    checklist = type == NoteType.CHECKLIST,
                                ),
                            )
                        },
                        onOpenVoiceRecorder = { navController.navigate(Routes.voiceRecorder()) },
                        onOpenDrawing = { navController.navigate(Routes.drawing()) },
                        onOpenOcrScanner = { navController.navigate(Routes.ocrScanner()) },
                        onOpenSearch = { navigateTopLevel(Routes.SEARCH) },
                        onOpenSettings = { navigateTopLevel(Routes.SETTINGS) },
                        onOpenFolder = { fid -> navController.navigate(Routes.nestedFolder(fid)) },
                        onOpenCalendar = { navController.navigate(Routes.CALENDAR) },
                        onOpenTimeline = { navController.navigate(Routes.TIMELINE) },
                        onOpenReminders = { navController.navigate(Routes.REMINDERS) },
                        onExportSelectedNotes = { ids -> navController.navigate(Routes.importExport(ids)) },
                    )
                }

                composable(Routes.ALL_NOTES) {
                    val state by notesViewModel.uiState.collectAsStateWithLifecycle()
                    NotesFilterListScreen(
                        title = "All Notes",
                        notes = state.activeNotes,
                        emptyTitle = "No notes",
                        emptySubtitle = "Create a note from Home.",
                        viewModel = notesViewModel,
                        isTabletExpanded = isTabletExpanded,
                        onOpenNote = { navController.navigate(Routes.editor(noteId = it)) },
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(Routes.FOLDERS) {
                    FoldersScreen(
                        viewModel = notesViewModel,
                        parentFolderId = null,
                        onOpenNestedFolder = { fid -> navController.navigate(Routes.nestedFolder(fid)) },
                        onOpenNote = { nid -> navController.navigate(Routes.editor(noteId = nid)) },
                    )
                }

                composable(
                    route = Routes.NESTED_FOLDER,
                    arguments = listOf(navArgument("folderId") { type = NavType.StringType }),
                ) { entry ->
                    val folderId = entry.arguments?.getString("folderId")
                    FoldersScreen(
                        viewModel = notesViewModel,
                        parentFolderId = folderId,
                        onOpenNestedFolder = { fid -> navController.navigate(Routes.nestedFolder(fid)) },
                        onOpenNote = { nid -> navController.navigate(Routes.editor(noteId = nid)) },
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(Routes.TAGS) {
                    TagsScreen(
                        viewModel = notesViewModel,
                        onOpenNote = { nid -> navController.navigate(Routes.editor(noteId = nid)) },
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(Routes.FAVORITES) {
                    val state by notesViewModel.uiState.collectAsStateWithLifecycle()
                    NotesFilterListScreen(
                        title = "Favorites",
                        notes = state.favoriteNotes,
                        emptyTitle = "No favorite notes",
                        emptySubtitle = "Mark important notes as favorites to reach them fast.",
                        viewModel = notesViewModel,
                        isTabletExpanded = isTabletExpanded,
                        onOpenNote = { navController.navigate(Routes.editor(noteId = it)) },
                    )
                }

                composable(Routes.PINNED) {
                    val state by notesViewModel.uiState.collectAsStateWithLifecycle()
                    NotesFilterListScreen(
                        title = "Pinned Notes",
                        notes = state.pinnedNotes,
                        emptyTitle = "No pinned notes",
                        emptySubtitle = "Pin notes to keep them anchored at the top.",
                        viewModel = notesViewModel,
                        isTabletExpanded = isTabletExpanded,
                        onOpenNote = { navController.navigate(Routes.editor(noteId = it)) },
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(Routes.ARCHIVE) {
                    val state by notesViewModel.uiState.collectAsStateWithLifecycle()
                    NotesFilterListScreen(
                        title = "Archive",
                        notes = state.archivedNotes,
                        emptyTitle = "Archive is empty",
                        emptySubtitle = "Archived notes remain encrypted and searchable.",
                        isArchiveMode = true,
                        viewModel = notesViewModel,
                        isTabletExpanded = isTabletExpanded,
                        onOpenNote = { navController.navigate(Routes.editor(noteId = it)) },
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(Routes.TRASH) {
                    val state by notesViewModel.uiState.collectAsStateWithLifecycle()
                    NotesFilterListScreen(
                        title = "Trash",
                        notes = state.trashedNotes,
                        emptyTitle = "Trash is empty",
                        emptySubtitle = "Deleted notes appear here until you restore or permanently erase them.",
                        isTrashMode = true,
                        viewModel = notesViewModel,
                        isTabletExpanded = isTabletExpanded,
                        onOpenNote = { navController.navigate(Routes.editor(noteId = it)) },
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(Routes.SEARCH) {
                    val searchVm: SearchViewModel = hiltViewModel()
                    SearchScreen(
                        viewModel = searchVm,
                        onOpenNote = { navController.navigate(Routes.editor(noteId = it)) },
                        onBack = { navigateTopLevel(Routes.HOME) },
                    )
                }

                composable(Routes.CALENDAR) {
                    CalendarViewScreen(
                        viewModel = notesViewModel,
                        onOpenNote = { navController.navigate(Routes.editor(noteId = it)) },
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(Routes.TIMELINE) {
                    TimelineViewScreen(
                        viewModel = notesViewModel,
                        onOpenNote = { navController.navigate(Routes.editor(noteId = it)) },
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(Routes.REMINDERS) {
                    RemindersScreen(
                        viewModel = notesViewModel,
                        onOpenNote = { navController.navigate(Routes.editor(noteId = it)) },
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(Routes.ATTACHMENTS) {
                    AttachmentsScreen(
                        viewModel = notesViewModel,
                        onOpenNote = { navController.navigate(Routes.editor(noteId = it)) },
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(
                    route = Routes.NOTE_EDITOR,
                    arguments = listOf(
                        navArgument("noteId") { type = NavType.StringType; defaultValue = "" },
                        navArgument("type") { type = NavType.StringType; defaultValue = NoteType.TEXT.name },
                        navArgument("rich") { type = NavType.BoolType; defaultValue = false },
                        navArgument("checklist") { type = NavType.BoolType; defaultValue = false },
                    ),
                ) { entry ->
                    val nid = entry.arguments?.getString("noteId")?.takeIf { it.isNotBlank() }
                    val type = runCatching { NoteType.valueOf(entry.arguments?.getString("type") ?: "") }.getOrDefault(NoteType.TEXT)
                    val rich = entry.arguments?.getBoolean("rich") ?: false
                    val checklist = entry.arguments?.getBoolean("checklist") ?: false
                    val editorVm: NoteEditorViewModel = hiltViewModel()
                    NoteEditorScreen(
                        noteId = nid,
                        initialNoteType = type,
                        startInRichTextMode = rich,
                        startInChecklistMode = checklist,
                        viewModel = editorVm,
                        onBack = { navController.popBackStack() },
                        onOpenVoiceRecorder = { noteIdArg -> navController.navigate(Routes.voiceRecorder(noteIdArg)) },
                        onOpenAudioPlayer = { _, recId -> navController.navigate(Routes.audioPlayer(recId)) },
                        onOpenSyncedTranscript = { recId -> navController.navigate(Routes.syncedTranscript(recId)) },
                        onOpenDrawing = { noteIdArg, drwId -> navController.navigate(Routes.drawing(noteIdArg, drwId)) },
                        onOpenOcrScanner = { noteIdArg -> navController.navigate(Routes.ocrScanner(noteIdArg)) },
                        onOpenExport = { ids -> navController.navigate(Routes.importExport(ids)) },
                        onOpenDuplicatedNote = { dupId -> navController.navigate(Routes.editor(noteId = dupId)) },
                    )
                }

                composable(
                    route = Routes.VOICE_RECORDER,
                    arguments = listOf(navArgument("noteId") { type = NavType.StringType; defaultValue = "" }),
                ) { entry ->
                    val nid = entry.arguments?.getString("noteId")?.takeIf { it.isNotBlank() }
                    val voiceVm: VoiceViewModel = hiltViewModel()
                    VoiceRecordingScreen(
                        noteId = nid,
                        viewModel = voiceVm,
                        onBack = { navController.popBackStack() },
                        onOpenAudioPlayer = { recId -> navController.navigate(Routes.audioPlayer(recId)) },
                        onOpenTranscription = { recId -> navController.navigate(Routes.syncedTranscript(recId)) },
                    )
                }

                composable(
                    route = Routes.AUDIO_PLAYER,
                    arguments = listOf(navArgument("recordingId") { type = NavType.StringType }),
                ) { entry ->
                    val recId = entry.arguments?.getString("recordingId").orEmpty()
                    val voiceVm: VoiceViewModel = hiltViewModel()
                    AudioPlayerScreen(
                        recordingId = recId,
                        viewModel = voiceVm,
                        onBack = { navController.popBackStack() },
                        onOpenSyncedTranscript = { id -> navController.navigate(Routes.syncedTranscript(id)) },
                    )
                }

                composable(
                    route = Routes.SYNCED_TRANSCRIPT,
                    arguments = listOf(navArgument("recordingId") { type = NavType.StringType }),
                ) { entry ->
                    val recId = entry.arguments?.getString("recordingId").orEmpty()
                    val transVm: TranscriptionViewModel = hiltViewModel()
                    SynchronizedTranscriptScreen(
                        recordingId = recId,
                        viewModel = transVm,
                        onBack = { navController.popBackStack() },
                        onOpenLanguageManager = { navController.navigate(Routes.LANGUAGE_MANAGER) },
                        onOpenNote = { noteId ->
                            val popped = navController.popBackStack(Routes.NOTE_EDITOR, inclusive = false)
                            if (!popped) {
                                navController.navigate(Routes.editor(noteId = noteId))
                            }
                        },
                    )
                }

                composable(Routes.LANGUAGE_MANAGER) {
                    val transVm: TranscriptionViewModel = hiltViewModel()
                    SpeechLanguageManagerScreen(
                        viewModel = transVm,
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(
                    route = Routes.DRAWING,
                    arguments = listOf(
                        navArgument("noteId") { type = NavType.StringType; defaultValue = "" },
                        navArgument("drawingId") { type = NavType.StringType; defaultValue = "" },
                        navArgument("handwriting") { type = NavType.BoolType; defaultValue = false },
                    ),
                ) { entry ->
                    val nid = entry.arguments?.getString("noteId")?.takeIf { it.isNotBlank() }
                    val did = entry.arguments?.getString("drawingId")?.takeIf { it.isNotBlank() }
                    val hw = entry.arguments?.getBoolean("handwriting") ?: false
                    val hwVm: HandwritingViewModel = hiltViewModel()
                    HandwritingDrawingScreen(
                        noteId = nid,
                        drawingId = did,
                        isHandwritingMode = hw,
                        viewModel = hwVm,
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(
                    route = Routes.OCR_SCANNER,
                    arguments = listOf(navArgument("noteId") { type = NavType.StringType; defaultValue = "" }),
                ) { entry ->
                    val nid = entry.arguments?.getString("noteId")?.takeIf { it.isNotBlank() }
                    OcrScannerScreen(
                        noteId = nid,
                        viewModel = ocrViewModel,
                        onBack = { navController.popBackStack() },
                        onOpenResults = { navController.navigate(Routes.OCR_RESULTS) },
                    )
                }

                composable(Routes.OCR_RESULTS) {
                    OcrResultsScreen(
                        viewModel = ocrViewModel,
                        onBack = { navController.popBackStack() },
                        onOpenNote = { noteId -> navController.navigate(Routes.editor(noteId = noteId)) },
                    )
                }

                composable(Routes.BACKUP_RESTORE) {
                    val backupVm: BackupViewModel = hiltViewModel()
                    BackupRestoreScreen(
                        viewModel = backupVm,
                        onBack = { navController.popBackStack() },
                        onOpenRecoveryManager = { navController.navigate(Routes.RECOVERY_MANAGER) },
                    )
                }

                composable(
                    route = Routes.IMPORT_EXPORT,
                    arguments = listOf(navArgument("noteIds") { type = NavType.StringType; defaultValue = "" }),
                ) { entry ->
                    val raw = entry.arguments?.getString("noteIds").orEmpty()
                    val ids = raw.split(',').filter { it.isNotBlank() }.toSet()
                    val backupVm: BackupViewModel = hiltViewModel()
                    ImportExportScreen(
                        preselectedNoteIds = ids,
                        viewModel = backupVm,
                        onBack = { navController.popBackStack() },
                        onOpenBackupRestore = { navController.navigate(Routes.BACKUP_RESTORE) },
                    )
                }

                composable(Routes.RECOVERY_MANAGER) {
                    val backupVm: BackupViewModel = hiltViewModel()
                    RecoveryKeyManagerScreen(
                        viewModel = backupVm,
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(Routes.SECURITY_DASHBOARD) {
                    SecurityEncryptionScreen(
                        viewModel = securityViewModel,
                        onBack = { navController.popBackStack() },
                        onOpenAppLockSettings = { navController.navigate(Routes.APP_LOCK_SETTINGS) },
                        onOpenRecoveryManager = { navController.navigate(Routes.RECOVERY_MANAGER) },
                    )
                }

                composable(Routes.APP_LOCK_SETTINGS) {
                    AppLockSettingsScreen(
                        viewModel = securityViewModel,
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(Routes.SETTINGS) {
                    GeneralSettingsScreen(
                        viewModel = settingsViewModel,
                        onBack = { navigateTopLevel(Routes.HOME) },
                        onOpenTheme = { navController.navigate(Routes.THEME_CUSTOMIZATION) },
                        onOpenSecurity = { navController.navigate(Routes.SECURITY_DASHBOARD) },
                        onOpenAppLock = { navController.navigate(Routes.APP_LOCK_SETTINGS) },
                        onOpenRecovery = { navController.navigate(Routes.RECOVERY_MANAGER) },
                        onOpenBackup = { navController.navigate(Routes.BACKUP_RESTORE) },
                        onOpenImportExport = { navController.navigate(Routes.importExport()) },
                        onOpenStorage = { navController.navigate(Routes.STORAGE_DASHBOARD) },
                        onOpenLanguageManager = { navController.navigate(Routes.LANGUAGE_MANAGER) },
                        onOpenFolders = { navigateTopLevel(Routes.FOLDERS) },
                        onOpenTags = { navController.navigate(Routes.TAGS) },
                        onOpenArchive = { navController.navigate(Routes.ARCHIVE) },
                        onOpenTrash = { navController.navigate(Routes.TRASH) },
                        onOpenAttachments = { navController.navigate(Routes.ATTACHMENTS) },
                        onOpenAbout = { navController.navigate(Routes.ABOUT) },
                    )
                }

                composable(Routes.THEME_CUSTOMIZATION) {
                    ThemeCustomizationScreen(
                        viewModel = settingsViewModel,
                        onBack = { navController.popBackStack() },
                    )
                }

                composable(Routes.STORAGE_DASHBOARD) {
                    StorageDashboardScreen(
                        viewModel = settingsViewModel,
                        onBack = { navController.popBackStack() },
                        onOpenLanguageManager = { navController.navigate(Routes.LANGUAGE_MANAGER) },
                        onOpenBackupRestore = { navController.navigate(Routes.BACKUP_RESTORE) },
                    )
                }

                composable(Routes.ABOUT) {
                    AboutApplicationScreen(
                        viewModel = settingsViewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }
    }
}
