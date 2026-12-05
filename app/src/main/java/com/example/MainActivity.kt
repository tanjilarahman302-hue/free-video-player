package com.example

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.util.Consumer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.model.FolderSummary
import com.example.data.model.LayoutMode
import com.example.data.model.MediaItemModel
import com.example.data.model.MediaType
import com.example.security.BiometricAuthHelper
import com.example.ui.MainViewModel
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.MediaCardAction
import com.example.ui.components.MediaDetailsDialog
import com.example.ui.components.MiniNowPlayingBar
import com.example.ui.components.NetworkStreamDialog
import com.example.ui.components.PlaylistPickerDialog
import com.example.ui.components.RenameDialog
import com.example.ui.screens.AudioPlayerScreen
import com.example.ui.screens.FoldersScreen
import com.example.ui.screens.GlobalSearchScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MusicScreen
import com.example.ui.screens.PlaylistDetailScreen
import com.example.ui.screens.PrivateVaultScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ThemeEditorScreen
import com.example.ui.screens.VideoPlayerScreen
import com.example.ui.screens.VideosScreen
import com.example.ui.theme.FreeVideoTheme
import com.example.ui.theme.GlassNavItem
import com.example.ui.theme.GlassThemePreset
import com.example.ui.theme.LiquidGlassBackdrop
import com.example.ui.theme.LiquidGlassBottomBar
import com.example.ui.theme.LiquidGlassSurface
import com.example.ui.theme.LocalGlassPalette
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable

@Serializable object HomeRoute
@Serializable object VideosRoute
@Serializable object FoldersRoute
@Serializable object MusicRoute
@Serializable object SettingsRoute
@Serializable object VideoPlayerRoute
@Serializable object AudioPlayerRoute
@Serializable object ThemeEditorRoute
@Serializable object PrivateVaultRoute
@Serializable object SearchRoute
@Serializable data class PlaylistDetailRoute(val playlistId: Long)

class MainActivity : AppCompatActivity() {

    private val isInPipModeState = mutableStateOf(false)
    private var viewModelRef: MainViewModel? = null
    @Volatile
    private var suppressNextAutoLock = false

    internal fun suppressAutoLockForExternalFlow() {
        suppressNextAutoLock = true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            addOnPictureInPictureModeChangedListener(Consumer { info ->
                isInPipModeState.value = info.isInPictureInPictureMode
            })
        }

        setContent {
            val viewModel: MainViewModel = viewModel()
            viewModelRef = viewModel
            val preferences by viewModel.preferences.collectAsStateWithLifecycle()
            val isUnlocked by viewModel.isAppUnlocked.collectAsStateWithLifecycle()
            val pinLockoutRemainingSec by viewModel.pinLockoutRemainingSec.collectAsStateWithLifecycle()
            val biometricAvailable = remember { BiometricAuthHelper.canAuthenticate(this@MainActivity) }
            val biometricAllowed = preferences.biometricEnabled && biometricAvailable
            var biometricError by remember { mutableStateOf<String?>(null) }

            LaunchedEffect(intent) {
                handleIncomingIntent(intent, viewModel)
            }

            FreeVideoTheme(themeConfig = preferences.themeConfig) {
                var showSplash by remember {
                    mutableStateOf(intent?.action != Intent.ACTION_VIEW)
                }
                LaunchedEffect(Unit) {
                    if (showSplash) {
                        delay(850L)
                        showSplash = false
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    if (preferences.appLockEnabled && !isUnlocked) {
                        AppLockGateScreen(
                            hasPin = preferences.hasVaultPin,
                            biometricAllowed = biometricAllowed,
                            pinLockoutRemainingSec = pinLockoutRemainingSec,
                            biometricError = biometricError,
                            onVerifyPin = viewModel::verifyAppPinAndUnlock,
                            onBiometricUnlockRequest = {
                                biometricError = null
                                suppressAutoLockForExternalFlow()
                                BiometricAuthHelper.authenticate(
                                    activity = this@MainActivity,
                                    title = "Unlock FREE VIDEO",
                                    subtitle = "Verify identity to open media library",
                                    onSuccess = {
                                        biometricError = null
                                        viewModel.setAppUnlocked(true)
                                    },
                                    onError = { msg ->
                                        biometricError = msg
                                    }
                                )
                            }
                        )
                    } else {
                        FreeVideoAppContent(
                            viewModel = viewModel,
                            isInPipMode = isInPipModeState.value,
                            activity = this@MainActivity
                        )
                    }

                    AnimatedVisibility(
                        visible = showSplash && !isInPipModeState.value,
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        SplashBrandOverlay()
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        suppressNextAutoLock = false
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModelRef?.let { handleIncomingIntent(intent, it) }
    }

    override fun onStop() {
        super.onStop()
        if (!isInPictureInPictureMode && !isChangingConfigurations) {
            viewModelRef?.playerController?.saveCurrentProgress()
            viewModelRef?.playerController?.pauseIfVideoAndBackgroundAudioDisabled()
            if (!suppressNextAutoLock) {
                viewModelRef?.setVaultUnlocked(false)
                if (viewModelRef?.preferences?.value?.appLockEnabled == true) {
                    viewModelRef?.setAppUnlocked(false)
                }
            }
        }
    }

    private fun handleIncomingIntent(intent: Intent?, viewModel: MainViewModel) {
        if (intent?.action == Intent.ACTION_VIEW) {
            intent.data?.let { uri ->
                viewModel.openExternalUriAndPlay(uri, intent.type)
            }
        }
    }
}

@Composable
private fun SplashBrandOverlay() {
    val palette = LocalGlassPalette.current
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { started = true }
    val scale by animateFloatAsState(
        targetValue = if (started) 1f else 0.88f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        label = "splash_scale"
    )

    LiquidGlassBackdrop(showHeroWaveTexture = true) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .scale(scale),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            LiquidGlassSurface(
                modifier = Modifier.size(116.dp),
                shape = RoundedCornerShape(30.dp),
                elevation = 20.dp,
                highlightAccent = true
            ) {
                Image(
                    painter = painterResource(id = R.drawable.free_video_icon),
                    contentDescription = stringResource(R.string.app_name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Bold,
                color = palette.textPrimary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.app_title),
                style = MaterialTheme.typography.labelLarge,
                color = palette.accent
            )
        }
    }
}

@Composable
private fun AppLockGateScreen(
    hasPin: Boolean,
    biometricAllowed: Boolean,
    pinLockoutRemainingSec: Int,
    biometricError: String?,
    onVerifyPin: (String) -> Boolean,
    onBiometricUnlockRequest: () -> Unit
) {
    val palette = LocalGlassPalette.current
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(biometricAllowed) {
        if (biometricAllowed) {
            onBiometricUnlockRequest()
        }
    }

    LiquidGlassBackdrop(showHeroWaveTexture = true) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.Center
        ) {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
                elevation = 16.dp,
                highlightAccent = true
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(38.dp)
                    )
                    Text(
                        text = "FREE VIDEO Locked",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.textPrimary
                    )
                    Text(
                        text = when {
                            hasPin && biometricAllowed -> "Enter your security PIN or authenticate with Biometrics."
                            hasPin -> "Enter your security PIN to open FREE VIDEO."
                            else -> "Authenticate with your device biometric or screen lock credential."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textSecondary
                    )

                    if (hasPin) {
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { next ->
                                if (next.length <= 6 && next.all { it.isDigit() }) {
                                    pinInput = next
                                    pinError = null
                                }
                            },
                            enabled = pinLockoutRemainingSec <= 0,
                            label = { Text("Enter Security PIN") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.accent,
                                focusedLabelColor = palette.accent,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("applock_pin_input")
                        )
                    }

                    if (pinLockoutRemainingSec > 0) {
                        Text(
                            text = "Too many incorrect attempts. Try again in ${pinLockoutRemainingSec}s.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else if (pinError != null) {
                        Text(
                            text = pinError!!,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else if (!biometricError.isNullOrBlank()) {
                        Text(
                            text = biometricError,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textMuted
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (hasPin) {
                            Button(
                                onClick = {
                                    if (!onVerifyPin(pinInput)) {
                                        pinError = "Incorrect PIN. Try again."
                                    } else {
                                        pinInput = ""
                                    }
                                },
                                enabled = pinLockoutRemainingSec <= 0,
                                colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("applock_pin_submit")
                            ) {
                                Text("Unlock", color = Color.White)
                            }
                        }
                        if (biometricAllowed) {
                            OutlinedButton(
                                onClick = onBiometricUnlockRequest,
                                modifier = if (hasPin) {
                                    Modifier.testTag("applock_biometric_button")
                                } else {
                                    Modifier
                                        .fillMaxWidth()
                                        .testTag("applock_biometric_button")
                                }
                            ) {
                                Icon(Icons.Rounded.Fingerprint, contentDescription = null, tint = palette.accent)
                                Spacer(Modifier.width(6.dp))
                                Text("Biometric", color = palette.textPrimary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FreeVideoAppContent(
    viewModel: MainViewModel,
    isInPipMode: Boolean,
    activity: AppCompatActivity
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val mediaController by viewModel.playerController.mediaControllerFlow.collectAsStateWithLifecycle()
    val allMedia by viewModel.allMedia.collectAsStateWithLifecycle()
    val videos by viewModel.videos.collectAsStateWithLifecycle()
    val audioTracks by viewModel.audioTracks.collectAsStateWithLifecycle()
    val continueWatching by viewModel.continueWatching.collectAsStateWithLifecycle()
    val recentlyPlayed by viewModel.recentlyPlayed.collectAsStateWithLifecycle()
    val recentlyAdded by viewModel.recentlyAdded.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val vaultItemCount by viewModel.vaultItemCount.collectAsStateWithLifecycle()
    val decryptedVaultItems by viewModel.decryptedVaultItems.collectAsStateWithLifecycle()
    val isScanning by viewModel.isScanning.collectAsStateWithLifecycle()
    val storageOverview by viewModel.storageOverview.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedUris by viewModel.selectedUris.collectAsStateWithLifecycle()
    val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsStateWithLifecycle()
    val pinLockoutRemainingSec by viewModel.pinLockoutRemainingSec.collectAsStateWithLifecycle()
    val safDirectoryEntries by viewModel.safDirectoryEntries.collectAsStateWithLifecycle()
    val isBrowsingDirectory by viewModel.isBrowsingDirectory.collectAsStateWithLifecycle()

    val biometricAvailable = remember(activity) { BiometricAuthHelper.canAuthenticate(activity) }
    val biometricAllowed = preferences.biometricEnabled && biometricAvailable

    var hasMediaPermission by remember { mutableStateOf(hasMediaReadPermissions(activity)) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasMediaPermission = hasMediaReadPermissions(activity)
                viewModel.refreshLibrary()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var selectedFolder by remember { mutableStateOf<FolderSummary?>(null) }
    var showNetworkDialog by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var showVaultPinDialog by remember { mutableStateOf(false) }
    var pendingEnableAppLockAfterPin by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<MediaItemModel?>(null) }
    var detailsTarget by remember { mutableStateOf<MediaItemModel?>(null) }
    var playlistPickerItems by remember { mutableStateOf<List<MediaItemModel>?>(null) }

    // Runtime media access (Videos & Audio) + Android 13+ notification permissions
    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
        onResult = {
            hasMediaPermission = hasMediaReadPermissions(activity)
            viewModel.refreshLibrary()
        }
    )
    LaunchedEffect(Unit) {
        val missing = requiredStartupPermissions(activity)
        if (missing.isNotEmpty()) {
            (activity as? MainActivity)?.suppressAutoLockForExternalFlow()
            permissionsLauncher.launch(missing.toTypedArray())
        }
    }
    val requestMediaPermission: () -> Unit = {
        (activity as? MainActivity)?.suppressAutoLockForExternalFlow()
        permissionsLauncher.launch(requiredMediaPermissions())
    }

    LaunchedEffect(Unit) {
        viewModel.uiMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // MediaStore delete consent on Android 10 (RecoverableSecurityException) & Android 11+ (createDeleteRequest)
    var remainingSenders by remember { mutableStateOf<List<android.content.IntentSender>>(emptyList()) }
    var launchDeleteIntentSender by remember { mutableStateOf<((IntentSenderRequest) -> Unit)?>(null) }
    val mediaStoreDeleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
        onResult = { result ->
            if (remainingSenders.isNotEmpty()) {
                val next = remainingSenders.first()
                remainingSenders = remainingSenders.drop(1)
                (activity as? MainActivity)?.suppressAutoLockForExternalFlow()
                runCatching {
                    launchDeleteIntentSender?.invoke(IntentSenderRequest.Builder(next).build())
                }
            }
            viewModel.refreshLibrary()
            if (result.resultCode == android.app.Activity.RESULT_OK) {
                viewModel.emitUiMessage("Video locked and hidden from device gallery")
            } else {
                viewModel.emitUiMessage("Hidden inside FREE VIDEO Vault (gallery copy kept)")
            }
        }
    )
    launchDeleteIntentSender = { req -> mediaStoreDeleteLauncher.launch(req) }
    LaunchedEffect(Unit) {
        viewModel.pendingMediaDeleteRequests.collect { payload ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && payload.mediaStoreUris.isNotEmpty()) {
                runCatching {
                    (activity as? MainActivity)?.suppressAutoLockForExternalFlow()
                    val pendingIntent = MediaStore.createDeleteRequest(
                        activity.contentResolver,
                        payload.mediaStoreUris
                    )
                    mediaStoreDeleteLauncher.launch(
                        IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                    )
                }.onFailure {
                    viewModel.emitUiMessage("Hidden inside FREE VIDEO Vault")
                }
            } else if (payload.recoverableSenders.isNotEmpty()) {
                val first = payload.recoverableSenders.first()
                remainingSenders = payload.recoverableSenders.drop(1)
                runCatching {
                    (activity as? MainActivity)?.suppressAutoLockForExternalFlow()
                    mediaStoreDeleteLauncher.launch(
                        IntentSenderRequest.Builder(first).build()
                    )
                }
            }
        }
    }

    // Zero-permission PickVisualMedia for videos (Play Policy compliant)
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(),
        onResult = { uris -> viewModel.importPickedMedia(uris, MediaType.VIDEO) }
    )

    // SAF OpenMultipleDocuments for audio (MP3, AAC, WAV, FLAC, M4A)
    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris -> viewModel.importPickedMedia(uris, MediaType.AUDIO) }
    )

    // SAF OpenDocumentTree for persistent folder browsing
    val folderTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
        onResult = { uri -> uri?.let { viewModel.addSafFolderTree(it) } }
    )

    // SAF OpenDocument for external .srt / .vtt subtitle import
    val subtitlePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
        onResult = { uri -> uri?.let { viewModel.importExternalSubtitle(it) } }
    )

    // SAF OpenMultipleDocuments to encrypt files straight into Private Vault
    val vaultPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
        onResult = { uris -> viewModel.encryptPickedFilesToVault(uris) }
    )

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = navBackStackEntry?.destination
    val showBottomBar = !isInPipMode && currentDest != null && (
        currentDest.hasRoute<HomeRoute>() ||
            currentDest.hasRoute<VideosRoute>() ||
            currentDest.hasRoute<FoldersRoute>() ||
            currentDest.hasRoute<MusicRoute>() ||
            currentDest.hasRoute<SettingsRoute>()
        )

    val navItems = listOf(
        GlassNavItem("home", stringResource(R.string.nav_home), Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
        GlassNavItem("videos", stringResource(R.string.nav_videos), Icons.Rounded.VideoLibrary, Icons.Outlined.VideoLibrary, "nav_videos"),
        GlassNavItem("folders", stringResource(R.string.nav_folders), Icons.Rounded.Folder, Icons.Outlined.Folder, "nav_folders"),
        GlassNavItem("music", stringResource(R.string.nav_music), Icons.Rounded.MusicNote, Icons.Outlined.MusicNote, "nav_music"),
        GlassNavItem("settings", stringResource(R.string.nav_settings), Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
    )

    val selectedTabRoute = when {
        currentDest?.hasRoute<VideosRoute>() == true -> "videos"
        currentDest?.hasRoute<FoldersRoute>() == true -> "folders"
        currentDest?.hasRoute<MusicRoute>() == true -> "music"
        currentDest?.hasRoute<SettingsRoute>() == true -> "settings"
        else -> "home"
    }

    val openVideoPlayer: (MediaItemModel, List<MediaItemModel>) -> Unit = { item, queue ->
        viewModel.playItem(item, queue)
        navController.navigate(VideoPlayerRoute)
    }

    val openAudioPlayer: (MediaItemModel, List<MediaItemModel>) -> Unit = { item, queue ->
        viewModel.playItem(item, queue)
        navController.navigate(AudioPlayerRoute)
    }

    val handleCardMenuAction: (MediaItemModel, MediaCardAction) -> Unit = { item, action ->
        when (action) {
            MediaCardAction.FAVORITE -> viewModel.toggleFavorite(item)
            MediaCardAction.ADD_TO_PLAYLIST -> playlistPickerItems = listOf(item)
            MediaCardAction.DETAILS -> detailsTarget = item
            MediaCardAction.RENAME -> renameTarget = item
            MediaCardAction.SHARE -> {
                viewModel.buildShareIntent(listOf(item))?.let {
                    (activity as? MainActivity)?.suppressAutoLockForExternalFlow()
                    activity.startActivity(Intent.createChooser(it, "Share Media"))
                }
            }
            MediaCardAction.MOVE_TO_VAULT -> viewModel.moveSelectedToVault(listOf(item))
            MediaCardAction.DELETE -> viewModel.deleteMediaItems(listOf(item))
        }
    }

    LiquidGlassBackdrop(showHeroWaveTexture = showBottomBar) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showBottomBar) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        if (playbackState.currentItem != null) {
                            MiniNowPlayingBar(
                                playbackState = playbackState,
                                onOpenPlayer = {
                                    val dest = if (playbackState.currentItem?.mediaType == MediaType.AUDIO) {
                                        AudioPlayerRoute
                                    } else {
                                        VideoPlayerRoute
                                    }
                                    navController.navigate(dest)
                                },
                                onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                                onNext = { viewModel.playerController.skipNext() },
                                onClose = { viewModel.playerController.stopAndClearQueue() }
                            )
                            Spacer(Modifier.height(4.dp))
                        }
                        LiquidGlassBottomBar(
                            items = navItems,
                            selectedRoute = selectedTabRoute,
                            onSelect = { tab ->
                                val routeObj: Any = when (tab.route) {
                                    "home" -> HomeRoute
                                    "videos" -> VideosRoute
                                    "folders" -> FoldersRoute
                                    "music" -> MusicRoute
                                    else -> SettingsRoute
                                }
                                navController.navigate(routeObj) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }
                }
            }
        ) { _ ->
            NavHost(
                navController = navController,
                startDestination = HomeRoute,
                modifier = Modifier.fillMaxSize()
            ) {
                composable<HomeRoute> {
                    HomeScreen(
                        videos = videos,
                        audioTracks = audioTracks,
                        continueWatching = continueWatching,
                        recentlyPlayed = recentlyPlayed,
                        recentlyAdded = recentlyAdded,
                        favorites = favorites,
                        folders = folders,
                        playlists = playlists,
                        hasMediaPermission = hasMediaPermission,
                        onRequestMediaPermission = requestMediaPermission,
                        onOpenSearch = { navController.navigate(SearchRoute) },
                        onOpenSettings = { navController.navigate(SettingsRoute) },
                        onOpenAllVideos = { navController.navigate(VideosRoute) },
                        onOpenFolders = { navController.navigate(FoldersRoute) },
                        onOpenMusic = { navController.navigate(MusicRoute) },
                        onOpenPlaylist = { id -> navController.navigate(PlaylistDetailRoute(id)) },
                        onCreatePlaylist = { showCreatePlaylistDialog = true },
                        onOpenNetworkDialog = { showNetworkDialog = true },
                        onImportVideos = {
                            (activity as? MainActivity)?.suppressAutoLockForExternalFlow()
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        onAddFolder = {
                            (activity as? MainActivity)?.suppressAutoLockForExternalFlow()
                            folderTreeLauncher.launch(null)
                        },
                        onOpenVault = { navController.navigate(PrivateVaultRoute) },
                        onClearHistory = { viewModel.clearWatchHistory() },
                        onPlayVideo = openVideoPlayer,
                        onPlayAudio = openAudioPlayer,
                        onFolderClick = { folder ->
                            selectedFolder = folder
                            navController.navigate(FoldersRoute)
                        }
                    )
                }

                composable<VideosRoute> {
                    VideosScreen(
                        videos = videos,
                        layoutMode = preferences.layoutMode,
                        sortField = preferences.sortField,
                        sortOrder = preferences.sortOrder,
                        searchQuery = searchQuery,
                        selectedUris = selectedUris,
                        isScanning = isScanning,
                        hasMediaPermission = hasMediaPermission,
                        onRequestMediaPermission = requestMediaPermission,
                        onSearchChange = viewModel::updateSearchQuery,
                        onToggleLayout = {
                            val next = if (preferences.layoutMode == LayoutMode.GRID) LayoutMode.LIST else LayoutMode.GRID
                            viewModel.setLayoutMode(next)
                        },
                        onSortChange = viewModel::setSort,
                        onRefresh = viewModel::refreshLibrary,
                        onImportVideos = {
                            (activity as? MainActivity)?.suppressAutoLockForExternalFlow()
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        onOpenNetworkStream = { showNetworkDialog = true },
                        onPlayVideo = openVideoPlayer,
                        onToggleSelect = viewModel::toggleSelection,
                        onSelectAll = viewModel::selectAll,
                        onClearSelection = viewModel::clearSelection,
                        onFavorite = viewModel::toggleFavorite,
                        onBulkFavorite = viewModel::addFavoritesForSelection,
                        onBulkPlaylist = { playlistPickerItems = it },
                        onBulkShare = { items ->
                            viewModel.buildShareIntent(items)?.let {
                                (activity as? MainActivity)?.suppressAutoLockForExternalFlow()
                                activity.startActivity(Intent.createChooser(it, "Share Videos"))
                            }
                        },
                        onBulkVault = viewModel::moveSelectedToVault,
                        onBulkDelete = viewModel::deleteMediaItems,
                        onSingleMenuAction = handleCardMenuAction
                    )
                }

                composable<FoldersRoute> {
                    FoldersScreen(
                        folders = folders,
                        allMedia = allMedia,
                        selectedFolder = selectedFolder,
                        safEntries = safDirectoryEntries,
                        isBrowsingDirectory = isBrowsingDirectory,
                        sortField = preferences.sortField,
                        sortOrder = preferences.sortOrder,
                        onSelectFolder = { selectedFolder = it },
                        onBrowseSafDirectory = viewModel::loadSafDirectory,
                        onSortChange = viewModel::setSort,
                        onAddSafFolder = {
                            (activity as? MainActivity)?.suppressAutoLockForExternalFlow()
                            folderTreeLauncher.launch(null)
                        },
                        onRemoveSafFolder = viewModel::removeSafFolderTree,
                        onPlayMedia = { item, queue ->
                            if (item.mediaType == MediaType.AUDIO) openAudioPlayer(item, queue)
                            else openVideoPlayer(item, queue)
                        },
                        onOpenSubtitleFile = { subUri ->
                            viewModel.importExternalSubtitle(subUri)
                        },
                        onMenuAction = handleCardMenuAction
                    )
                }

                composable<MusicRoute> {
                    MusicScreen(
                        tracks = audioTracks,
                        currentPlayingUri = playbackState.currentItem?.uri,
                        hasMediaPermission = hasMediaPermission,
                        onRequestMediaPermission = requestMediaPermission,
                        onImportAudio = {
                            (activity as? MainActivity)?.suppressAutoLockForExternalFlow()
                            audioPickerLauncher.launch(arrayOf("audio/*"))
                        },
                        onPlayTrack = openAudioPlayer,
                        onShufflePlay = { list ->
                            if (list.isNotEmpty()) {
                                val shuffled = list.shuffled()
                                openAudioPlayer(shuffled.first(), shuffled)
                            }
                        },
                        onToggleFavorite = viewModel::toggleFavorite,
                        onMenuAction = handleCardMenuAction,
                        onOpenEqualizer = { navController.navigate(AudioPlayerRoute) }
                    )
                }

                composable<SettingsRoute> {
                    SettingsScreen(
                        preferences = preferences,
                        storageOverview = storageOverview,
                        lockedVideoCount = vaultItemCount,
                        biometricAvailable = biometricAvailable,
                        onQuickSelectTheme = { preset ->
                            viewModel.saveThemeConfig(preferences.themeConfig.copy(preset = preset, customAccentArgb = null))
                        },
                        onOpenThemeEditor = { navController.navigate(ThemeEditorRoute) },
                        onUpdatePlayerSettings = viewModel::updatePlayerSettings,
                        onUpdateGestureSettings = viewModel::updateGestureSettings,
                        onUpdateSubtitleEnabled = { enabled ->
                            viewModel.updateSubtitleSettings(enabled = enabled)
                        },
                        onChangeLanguage = viewModel::setAppLanguage,
                        onToggleAppLock = { enable ->
                            if (enable) {
                                when {
                                    biometricAllowed -> {
                                        (activity as? MainActivity)?.suppressAutoLockForExternalFlow()
                                        BiometricAuthHelper.authenticate(
                                            activity = activity,
                                            title = "Enable App Lock",
                                            subtitle = "Confirm device authentication to enable App Lock",
                                            onSuccess = {
                                                viewModel.setAppUnlocked(true)
                                                viewModel.setAppLockEnabled(true)
                                            },
                                            onError = { msg -> viewModel.emitUiMessage(msg) }
                                        )
                                    }
                                    preferences.hasVaultPin -> {
                                        viewModel.setAppUnlocked(true)
                                        viewModel.setAppLockEnabled(true)
                                        viewModel.emitUiMessage("App Lock enabled with your security PIN")
                                    }
                                    else -> {
                                        pendingEnableAppLockAfterPin = true
                                        showVaultPinDialog = true
                                    }
                                }
                            } else {
                                viewModel.setAppLockEnabled(false)
                            }
                        },
                        onToggleBiometric = { enable ->
                            viewModel.setBiometricEnabled(enable)
                            if (!enable && !preferences.hasVaultPin && preferences.appLockEnabled) {
                                viewModel.setAppLockEnabled(false)
                                viewModel.emitUiMessage("Set a PIN before re-enabling App Lock")
                            }
                        },
                        onOpenVault = { navController.navigate(PrivateVaultRoute) },
                        onConfigureVaultPin = {
                            pendingEnableAppLockAfterPin = false
                            showVaultPinDialog = true
                        },
                        onClearHistory = viewModel::clearWatchHistory,
                        onClearCache = viewModel::clearAppCache,
                        onOpenEqualizer = { navController.navigate(AudioPlayerRoute) }
                    )
                }

                composable<VideoPlayerRoute> {
                    VideoPlayerScreen(
                        mediaController = mediaController,
                        playbackState = playbackState,
                        preferences = preferences,
                        isInPipMode = isInPipMode,
                        onBack = {
                            viewModel.playerController.saveCurrentProgress()
                            navController.popBackStack()
                        },
                        onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                        onSeekTo = { viewModel.playerController.seekTo(it) },
                        onSeekBy = { viewModel.playerController.seekBy(it) },
                        onNext = { viewModel.playerController.skipNext() },
                        onPrevious = { viewModel.playerController.skipPrevious() },
                        onSpeedChange = { viewModel.playerController.setPlaybackSpeed(it) },
                        onCycleRepeat = { viewModel.playerController.cycleRepeatMode() },
                        onToggleShuffle = { viewModel.playerController.toggleShuffle() },
                        onRetry = { viewModel.playerController.retryCurrent() },
                        onImportSubtitle = {
                            (activity as? MainActivity)?.suppressAutoLockForExternalFlow()
                            subtitlePickerLauncher.launch(arrayOf("*/*"))
                        },
                        onSelectAudioTrack = viewModel::selectAudioTrack,
                        onSelectSubtitleTrack = viewModel::selectSubtitleTrack,
                        onSelectVideoQuality = viewModel::selectVideoQuality,
                        onUpdateSubtitlePrefs = { en, sz, col, pad, del ->
                            viewModel.updateSubtitleSettings(en, sz, col, pad, del)
                        },
                        onStartSleepTimer = { viewModel.playerController.startSleepTimer(it) },
                        onUpdateAspectRatio = { mode ->
                            viewModel.updatePlayerSettings(aspect = mode)
                        }
                    )
                }

                composable<AudioPlayerRoute> {
                    AudioPlayerScreen(
                        playbackState = playbackState,
                        onBack = { navController.popBackStack() },
                        onTogglePlayPause = { viewModel.playerController.togglePlayPause() },
                        onSeekTo = { viewModel.playerController.seekTo(it) },
                        onNext = { viewModel.playerController.skipNext() },
                        onPrevious = { viewModel.playerController.skipPrevious() },
                        onCycleRepeat = { viewModel.playerController.cycleRepeatMode() },
                        onToggleShuffle = { viewModel.playerController.toggleShuffle() },
                        onSpeedChange = { viewModel.playerController.setPlaybackSpeed(it) },
                        onToggleFavorite = viewModel::toggleFavorite,
                        onStartSleepTimer = { viewModel.playerController.startSleepTimer(it) },
                        onPlayQueueItem = openAudioPlayer,
                        onSetEqualizerEnabled = { viewModel.playerController.setEqualizerEnabled(it) },
                        onSelectEqualizerPreset = { viewModel.playerController.selectEqualizerPreset(it) },
                        onSetEqualizerBand = { b, lvl -> viewModel.playerController.setEqualizerBandLevel(b, lvl) }
                    )
                }

                composable<ThemeEditorRoute> {
                    ThemeEditorScreen(
                        currentConfig = preferences.themeConfig,
                        onSaveTheme = viewModel::saveThemeConfig,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable<PrivateVaultRoute> {
                    val triggerBiometric = {
                        (activity as? MainActivity)?.suppressAutoLockForExternalFlow()
                        BiometricAuthHelper.authenticate(
                            activity = activity,
                            title = "Unlock Private Vault",
                            subtitle = "Authenticate to view encrypted videos",
                            onSuccess = { viewModel.setVaultUnlocked(true) },
                            onError = { msg -> viewModel.emitUiMessage(msg) }
                        )
                    }
                    LaunchedEffect(isVaultUnlocked, biometricAllowed) {
                        if (!isVaultUnlocked && biometricAllowed && !preferences.hasVaultPin) {
                            triggerBiometric()
                        }
                    }
                    PrivateVaultScreen(
                        isUnlocked = isVaultUnlocked,
                        hasVaultPin = preferences.hasVaultPin,
                        biometricAllowed = biometricAllowed,
                        pinLockoutRemainingSec = pinLockoutRemainingSec,
                        vaultItems = decryptedVaultItems,
                        onBack = {
                            viewModel.setVaultUnlocked(false)
                            navController.popBackStack()
                        },
                        onUnlockBiometricClick = triggerBiometric,
                        onVerifyPin = viewModel::verifyVaultPinAndUnlock,
                        onSetPin = viewModel::setVaultPin,
                        onLockVault = { viewModel.setVaultUnlocked(false) },
                        onImportToVault = {
                            (activity as? MainActivity)?.suppressAutoLockForExternalFlow()
                            vaultPickerLauncher.launch(arrayOf("video/*", "audio/*"))
                        },
                        onPlayVaultItem = { item ->
                            viewModel.playVaultItem(item) {
                                val dest = if (item.mediaType == MediaType.AUDIO) AudioPlayerRoute else VideoPlayerRoute
                                navController.navigate(dest)
                            }
                        },
                        onRestoreVaultItem = viewModel::restoreFromVault,
                        onDeleteVaultItem = viewModel::removeFromVault
                    )
                }

                composable<SearchRoute> {
                    GlobalSearchScreen(
                        allMedia = allMedia,
                        folders = folders,
                        onBack = { navController.popBackStack() },
                        onPlayItem = { item, queue ->
                            if (item.mediaType == MediaType.AUDIO) openAudioPlayer(item, queue)
                            else openVideoPlayer(item, queue)
                        },
                        onSelectFolder = { folder ->
                            selectedFolder = folder
                            navController.navigate(FoldersRoute)
                        }
                    )
                }

                composable<PlaylistDetailRoute> { entry ->
                    val route = entry.toRoute<PlaylistDetailRoute>()
                    val playlist = playlists.firstOrNull { it.id == route.playlistId }
                    val items by viewModel.observePlaylistItems(route.playlistId).collectAsStateWithLifecycle(emptyList())
                    PlaylistDetailScreen(
                        playlist = playlist,
                        items = items,
                        onBack = { navController.popBackStack() },
                        onPlayAll = {
                            if (items.isNotEmpty()) {
                                viewModel.playPlaylist(route.playlistId, items)
                                val firstType = items.first().mediaType
                                navController.navigate(if (firstType == "AUDIO") AudioPlayerRoute else VideoPlayerRoute)
                            }
                        },
                        onPlayItem = { startIndex ->
                            if (items.isNotEmpty()) {
                                viewModel.playPlaylist(route.playlistId, items, startIndex)
                                val itemType = items.getOrNull(startIndex)?.mediaType ?: items.first().mediaType
                                navController.navigate(if (itemType == "AUDIO") AudioPlayerRoute else VideoPlayerRoute)
                            }
                        },
                        onRenamePlaylist = { viewModel.renamePlaylist(route.playlistId, it) },
                        onDeletePlaylist = { viewModel.deletePlaylist(route.playlistId) },
                        onMoveItem = { from, to -> viewModel.movePlaylistItem(route.playlistId, items, from, to) },
                        onRemoveItem = viewModel::removePlaylistItem
                    )
                }
            }
        }
    }

    // Dialogs
    if (showNetworkDialog) {
        NetworkStreamDialog(
            onDismiss = { showNetworkDialog = false },
            onPlayUrl = { url, title ->
                showNetworkDialog = false
                viewModel.playNetworkStream(url, title) {
                    navController.navigate(VideoPlayerRoute)
                }
            }
        )
    }

    if (showCreatePlaylistDialog) {
        val palette = LocalGlassPalette.current
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            containerColor = palette.backgroundMid,
            titleContentColor = palette.textPrimary,
            title = { Text("Create Playlist") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Playlist Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.createPlaylist(name)
                        showCreatePlaylistDialog = false
                    },
                    enabled = name.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
                ) { Text("Create", color = Color.White) }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) { Text("Cancel") }
            }
        )
    }

    renameTarget?.let { target ->
        RenameDialog(
            currentName = target.displayName,
            onDismiss = { renameTarget = null },
            onConfirm = { newName ->
                viewModel.renameMedia(target, newName)
                renameTarget = null
            }
        )
    }

    detailsTarget?.let { target ->
        MediaDetailsDialog(item = target, onDismiss = { detailsTarget = null })
    }

    playlistPickerItems?.let { itemsToAdd ->
        PlaylistPickerDialog(
            playlists = playlists.filterNot { it.id == com.example.data.repository.MediaRepository.AUTO_AUDIO_PLAYLIST_ID },
            onDismiss = { playlistPickerItems = null },
            onSelectPlaylist = { plId ->
                viewModel.addItemsToPlaylist(plId, itemsToAdd)
                playlistPickerItems = null
            },
            onCreatePlaylist = { newName ->
                viewModel.createPlaylist(newName, itemsToAdd)
                playlistPickerItems = null
            }
        )
    }

    if (showVaultPinDialog) {
        val palette = LocalGlassPalette.current
        var currentPin by remember { mutableStateOf("") }
        var newPin by remember { mutableStateOf("") }
        var pinDialogError by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = {
                pendingEnableAppLockAfterPin = false
                showVaultPinDialog = false
            },
            containerColor = palette.backgroundMid,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            title = { Text(if (preferences.hasVaultPin) "Change Security PIN" else "Set Security PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        if (preferences.hasVaultPin) {
                            "Verify your current PIN to set a new 4–6 digit PIN or remove PIN protection."
                        } else {
                            "Choose a 4–6 digit PIN to protect App Lock & Private Videos Vault."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (preferences.hasVaultPin) {
                        OutlinedTextField(
                            value = currentPin,
                            onValueChange = { next ->
                                if (next.length <= 6 && next.all { it.isDigit() }) {
                                    currentPin = next
                                    pinDialogError = null
                                }
                            },
                            enabled = pinLockoutRemainingSec <= 0,
                            label = { Text("Current PIN") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = palette.accent,
                                focusedTextColor = palette.textPrimary,
                                unfocusedTextColor = palette.textPrimary
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = newPin,
                        onValueChange = { next ->
                            if (next.length <= 6 && next.all { it.isDigit() }) {
                                newPin = next
                                pinDialogError = null
                            }
                        },
                        enabled = pinLockoutRemainingSec <= 0,
                        label = { Text(if (preferences.hasVaultPin) "New 4–6 Digit PIN" else "4–6 Digit PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = palette.accent,
                            focusedTextColor = palette.textPrimary,
                            unfocusedTextColor = palette.textPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (pinLockoutRemainingSec > 0) {
                        Text(
                            text = "Too many incorrect attempts. Try again in ${pinLockoutRemainingSec}s.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else if (pinDialogError != null) {
                        Text(
                            text = pinDialogError!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (preferences.hasVaultPin && !viewModel.verifyCurrentPin(currentPin)) {
                            pinDialogError = "Current PIN is incorrect."
                            return@Button
                        }
                        viewModel.setVaultPin(newPin)
                        if (pendingEnableAppLockAfterPin) {
                            viewModel.setAppUnlocked(true)
                            viewModel.setAppLockEnabled(true)
                            pendingEnableAppLockAfterPin = false
                        }
                        showVaultPinDialog = false
                    },
                    enabled = newPin.length in 4..6 && pinLockoutRemainingSec <= 0,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent)
                ) { Text("Save PIN", color = Color.White) }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (preferences.hasVaultPin) {
                        TextButton(
                            onClick = {
                                if (!viewModel.verifyCurrentPin(currentPin)) {
                                    pinDialogError = "Enter current PIN to remove it."
                                    return@TextButton
                                }
                                if (preferences.appLockEnabled && !biometricAllowed) {
                                    pinDialogError = "Disable App Lock first or enable Biometrics before removing PIN."
                                    return@TextButton
                                }
                                viewModel.clearVaultPin()
                                showVaultPinDialog = false
                            },
                            enabled = pinLockoutRemainingSec <= 0
                        ) {
                            Text("Remove PIN", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    TextButton(onClick = {
                        pendingEnableAppLockAfterPin = false
                        showVaultPinDialog = false
                    }) {
                        Text("Cancel", color = palette.textSecondary)
                    }
                }
            }
        )
    }
}

private fun requiredMediaPermissions(): Array<String> =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_AUDIO
        )
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }

private fun hasMediaReadPermissions(context: Context): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
    } else {
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
    }

private fun requiredStartupPermissions(context: Context): List<String> {
    val permissions = buildList {
        addAll(requiredMediaPermissions())
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            add(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    return permissions.filter { perm ->
        ContextCompat.checkSelfPermission(context, perm) != PackageManager.PERMISSION_GRANTED
    }
}

