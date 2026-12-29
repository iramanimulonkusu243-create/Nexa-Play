package com.nexaplay

import android.Manifest
import android.app.Activity
import android.app.DownloadManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.database.Cursor
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val AppBackground = Color(0xFF080808)
private val PanelColor = Color(0xFF1C1C1E)
private val MutedText = Color(0xFF929292)
private val Accent = Color(0xFFFF3B0B)
private val SoftWhite = Color(0xFFEDEDED)
private const val SHORT_VIDEO_LIMIT_MS = 6L * 60L * 1000L

data class VideoItem(
    val id: Long,
    val title: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSeconds: Long,
    val folderPath: String,
    val uri: Uri,
    val width: Int,
    val height: Int
)

data class AudioItem(
    val id: Long,
    val title: String,
    val artist: String,
    val durationMs: Long,
    val uri: Uri
)

data class DownloadItem(
    val id: Long,
    val title: String,
    val status: Int,
    val downloadedBytes: Long,
    val totalBytes: Long
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.BLACK
        window.navigationBarColor = android.graphics.Color.BLACK
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Accent,
                    background = AppBackground,
                    surface = PanelColor,
                    onBackground = Color.White,
                    onSurface = Color.White,
                    onSurfaceVariant = MutedText
                )
            ) {
                Surface(Modifier.fillMaxSize(), color = AppBackground) { NexaPlayApp() }
            }
        }
    }
}

@Composable
private fun NexaPlayApp() {
    val context = LocalContext.current
    val activity = context as? Activity
    val preferences = remember {
        context.getSharedPreferences("nexa_play_preferences", Context.MODE_PRIVATE)
    }

    var selectedTab by rememberSaveable { mutableStateOf(0) }
    var profileSection by rememberSaveable { mutableStateOf("profile") }
    var selectedFilter by rememberSaveable { mutableStateOf("Tout") }
    var selectedList by rememberSaveable { mutableStateOf("Toutes") }
    var gridMode by rememberSaveable { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var videos by remember { mutableStateOf(emptyList<VideoItem>()) }
    var audioItems by remember { mutableStateOf(emptyList<AudioItem>()) }
    var selectedVideo by remember { mutableStateOf<VideoItem?>(null) }
    var selectedAudio by remember { mutableStateOf<AudioItem?>(null) }
    var playerExpanded by rememberSaveable { mutableStateOf(false) }
    var hasVideoPermission by remember { mutableStateOf(hasVideoPermission(context)) }
    var hasFullVideoPermission by remember { mutableStateOf(hasFullVideoPermission(context)) }
    var hasAudioPermission by remember { mutableStateOf(hasAudioPermission(context)) }
    var videoLoading by remember { mutableStateOf(false) }
    var audioLoading by remember { mutableStateOf(false) }
    var downloadUrl by rememberSaveable { mutableStateOf("") }
    var downloadItems by remember { mutableStateOf(emptyList<DownloadItem>()) }

    val favoriteIds = remember {
        mutableStateListOf<Long>().apply {
            addAll(
                preferences.getStringSet("favorite_video_ids", emptySet())
                    .orEmpty().mapNotNull { it.toLongOrNull() }
            )
        }
    }
    val historyIds = remember {
        mutableStateListOf<Long>().apply {
            addAll(
                preferences.getString("history_video_ids", "")
                    .orEmpty().split(",").mapNotNull { it.toLongOrNull() }.take(100)
            )
        }
    }
    val downloadIds = remember {
        mutableStateListOf<Long>().apply {
            addAll(
                preferences.getStringSet("download_ids", emptySet())
                    .orEmpty().mapNotNull { it.toLongOrNull() }
            )
        }
    }
    val player = remember(context) { ExoPlayer.Builder(context).build() }
    var playerIsPlaying by remember { mutableStateOf(false) }
    var playerPositionMs by remember { mutableStateOf(0L) }
    var playerDurationMs by remember { mutableStateOf(0L) }
    val resumePositions = remember { mutableStateMapOf<Long, Long>() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(player) {
        while (true) {
            playerIsPlaying = player.isPlaying
            playerPositionMs = player.currentPosition.coerceAtLeast(0L)
            playerDurationMs = player.duration.takeIf { it > 0L } ?: 0L
            selectedVideo?.let { video ->
                val duration = player.duration
                val position = player.currentPosition.coerceAtLeast(0L)
                val savedPosition = if (duration > 0L && position >= duration - 2_000L) 0L else position
                resumePositions[video.id] = savedPosition
                preferences.edit().putLong("playback_position_${video.id}", savedPosition).apply()
            }
            delay(1_500)
        }
    }

    fun refreshVideos() {
        if (!hasVideoPermission(context)) {
            hasVideoPermission = false
            return
        }
        scope.launch {
            videoLoading = true
            val loadedVideos = withContext(Dispatchers.IO) { loadDeviceVideos(context) }
            videos = loadedVideos
            loadedVideos.forEach { video ->
                val saved = preferences.getLong("playback_position_${video.id}", 0L)
                if (saved > 0L) resumePositions[video.id] = saved
            }
            videoLoading = false
        }
    }

    fun refreshAudio() {
        if (!hasAudioPermission(context)) {
            hasAudioPermission = false
            return
        }
        scope.launch {
            audioLoading = true
            audioItems = withContext(Dispatchers.IO) { loadDeviceAudio(context) }
            audioLoading = false
        }
    }

    fun refreshDownloads() {
        scope.launch {
            downloadItems = withContext(Dispatchers.IO) {
                queryDownloads(context, downloadIds.toList())
            }
        }
    }

    fun saveFavorites() {
        preferences.edit()
            .putStringSet("favorite_video_ids", favoriteIds.map { it.toString() }.toSet())
            .apply()
    }

    fun openVideo(video: VideoItem, expand: Boolean = true) {
        historyIds.remove(video.id)
        historyIds.add(0, video.id)
        while (historyIds.size > 100) historyIds.removeAt(historyIds.lastIndex)
        preferences.edit()
            .putString("history_video_ids", historyIds.joinToString(","))
            .apply()
        selectedVideo = video
        selectedAudio = null
        player.setMediaItem(MediaItem.fromUri(video.uri))
        player.prepare()
        val resumeAt = preferences.getLong("playback_position_${video.id}", 0L)
        if (resumeAt > 0L && resumeAt < video.durationMs - 2_000L) player.seekTo(resumeAt)
        else preferences.edit().remove("playback_position_${video.id}").apply()
        player.playWhenReady = true
        playerExpanded = expand
    }

    fun openAudio(audio: AudioItem) {
        selectedAudio = audio
        selectedVideo = null
        player.setMediaItem(MediaItem.fromUri(audio.uri))
        player.prepare()
        player.playWhenReady = true
    }

    fun addDownload() {
        val rawUrl = downloadUrl.trim()
        val uri = runCatching { Uri.parse(rawUrl) }.getOrNull()
        if (uri == null || (uri.scheme != "http" && uri.scheme != "https") || uri.host.isNullOrBlank()) {
            Toast.makeText(context, "Saisis un lien direct HTTP ou HTTPS valide.", Toast.LENGTH_LONG).show()
            return
        }
        try {
            val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val suggestedName = uri.lastPathSegment
                ?.substringAfterLast('/')
                ?.takeIf { it.isNotBlank() }
                ?: "video-\${System.currentTimeMillis()}.mp4"
            val safeName = suggestedName.replace(Regex("[^A-Za-z0-9._-]"), "_").take(100)
            val request = DownloadManager.Request(uri)
                .setTitle(safeName)
                .setDescription("Téléchargement demandé depuis Nexa Play")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                request.setAllowedOverMetered(true)
                request.setAllowedOverRoaming(false)
            }
            request.setDestinationInExternalFilesDir(
                    context,
                    Environment.DIRECTORY_MOVIES,
                    "NexaPlay_\${System.currentTimeMillis()}_$safeName"
                )
            val id = manager.enqueue(request)
            downloadIds.add(id)
            preferences.edit()
                .putStringSet("download_ids", downloadIds.map { it.toString() }.toSet())
                .apply()
            downloadUrl = ""
            refreshDownloads()
            Toast.makeText(context, "Téléchargement ajouté.", Toast.LENGTH_SHORT).show()
        } catch (error: Exception) {
            Toast.makeText(context, "Impossible de démarrer le téléchargement.", Toast.LENGTH_LONG).show()
        }
    }

    val videoPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasVideoPermission = hasVideoPermission(context)
        hasFullVideoPermission = hasFullVideoPermission(context)
        if (hasVideoPermission) refreshVideos()
        else Toast.makeText(context, "Autorise l'accès aux vidéos pour afficher ta bibliothèque.", Toast.LENGTH_LONG).show()
    }
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasAudioPermission = hasAudioPermission(context)
        if (hasAudioPermission) refreshAudio()
        else Toast.makeText(context, "Autorise l'accès aux fichiers audio pour afficher ta musique.", Toast.LENGTH_LONG).show()
    }

    LaunchedEffect(Unit) {
        hasVideoPermission = hasVideoPermission(context)
        hasFullVideoPermission = hasFullVideoPermission(context)
        if (hasVideoPermission) refreshVideos()
    }
    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                refreshVideos()
            }
        }
        context.contentResolver.registerContentObserver(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, observer
        )
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }
    LaunchedEffect(selectedTab, profileSection) {
        if (selectedTab == 4 && profileSection == "music") {
            hasAudioPermission = hasAudioPermission(context)
            if (hasAudioPermission && audioItems.isEmpty()) refreshAudio()
        }
        if (selectedTab == 4 && profileSection == "downloads") refreshDownloads()
    }
    DisposableEffect(player, activity) {
        onDispose {
            player.release()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.let {
                WindowInsetsControllerCompat(it.window, it.window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    BackHandler(enabled = playerExpanded) { playerExpanded = false }
    BackHandler(enabled = !playerExpanded && searchOpen) {
        searchOpen = false
        searchQuery = ""
    }

    if (playerExpanded && selectedVideo != null) {
        ImmersivePlayerScreen(
            video = selectedVideo!!,
            player = player,
            playlist = videos,
            onBack = { playerExpanded = false },
            onOpenVideo = { openVideo(it) }
        )
        return
    }

    Column(Modifier.fillMaxSize().background(AppBackground)) {
        when (selectedTab) {
            0 -> CinematicHomeScreen(
                modifier = Modifier.weight(1f), videos = videos, historyIds = historyIds,
                favoriteIds = favoriteIds, resumePositions = resumePositions, loading = videoLoading,
                hasPermission = hasVideoPermission,
                limitedAccess = hasVideoPermission && !hasFullVideoPermission,
                onRequestPermission = { videoPermissionLauncher.launch(requiredVideoPermissions()) },
                onRefresh = { refreshVideos() }, onOpenVideo = { openVideo(it) },
                onToggleFavorite = { video ->
                    if (favoriteIds.contains(video.id)) favoriteIds.remove(video.id) else favoriteIds.add(video.id)
                    saveFavorites()
                },
                onSearch = { selectedTab = 1; searchOpen = true },
                onCollection = { selectedTab = 3 }, onProfile = { selectedTab = 4 }
            )
            1 -> VideoLibraryScreen(
                modifier = Modifier.weight(1f), videos = videos, currentVideoId = selectedVideo?.id,
                loading = videoLoading, hasPermission = hasVideoPermission,
                limitedAccess = hasVideoPermission && !hasFullVideoPermission,
                selectedFilter = selectedFilter, selectedList = selectedList, gridMode = gridMode,
                searchOpen = searchOpen, searchQuery = searchQuery, favoriteIds = favoriteIds,
                historyIds = historyIds, onSearchQueryChange = { searchQuery = it },
                onRequestPermission = { videoPermissionLauncher.launch(requiredVideoPermissions()) },
                onRefresh = { refreshVideos() },
                onFilterChange = { selectedFilter = it; if (it != "Listes") selectedList = "Toutes" },
                onSelectList = { selectedList = it }, onToggleGrid = { gridMode = !gridMode },
                onToggleSearch = { searchOpen = !searchOpen },
                onOpenHistory = { selectedFilter = "Listes"; selectedList = "Historique" },
                onOpenMusic = { profileSection = "music"; selectedTab = 4 },
                onOpenVideo = { openVideo(it) },
                onToggleFavorite = { video ->
                    if (favoriteIds.contains(video.id)) favoriteIds.remove(video.id) else favoriteIds.add(video.id)
                    saveFavorites()
                },
                onShareVideo = { shareVideo(context, it) }
            )
            2 -> PlayerHubScreen(
                modifier = Modifier.weight(1f), video = selectedVideo, isPlaying = playerIsPlaying,
                positionMs = playerPositionMs, durationMs = playerDurationMs,
                onPlay = { selectedVideo?.let { openVideo(it) } },
                onTogglePlayback = { if (player.isPlaying) player.pause() else player.play() },
                onExplore = { selectedTab = 1 }
            )
            3 -> VideoLibraryScreen(
                modifier = Modifier.weight(1f), videos = videos, currentVideoId = selectedVideo?.id,
                loading = videoLoading, hasPermission = hasVideoPermission,
                limitedAccess = hasVideoPermission && !hasFullVideoPermission,
                selectedFilter = "Listes", selectedList = selectedList, gridMode = false,
                searchOpen = false, searchQuery = "", favoriteIds = favoriteIds, historyIds = historyIds,
                onSearchQueryChange = {},
                onRequestPermission = { videoPermissionLauncher.launch(requiredVideoPermissions()) },
                onRefresh = { refreshVideos() }, onFilterChange = {},
                onSelectList = { selectedList = it }, onToggleGrid = {}, onToggleSearch = {},
                onOpenHistory = { selectedList = "Historique" },
                onOpenMusic = { profileSection = "music"; selectedTab = 4 },
                onOpenVideo = { openVideo(it) },
                onToggleFavorite = { video ->
                    if (favoriteIds.contains(video.id)) favoriteIds.remove(video.id) else favoriteIds.add(video.id)
                    saveFavorites()
                },
                onShareVideo = { shareVideo(context, it) }
            )
            else -> when (profileSection) {
                "music" -> MusicScreen(
                    modifier = Modifier.weight(1f), tracks = audioItems, loading = audioLoading,
                    hasPermission = hasAudioPermission, selectedAudio = selectedAudio, isPlaying = playerIsPlaying,
                    onRequestPermission = { audioPermissionLauncher.launch(requiredAudioPermissions()) },
                    onRefresh = { refreshAudio() }, onOpenAudio = { openAudio(it) },
                    onTogglePlayback = { if (player.isPlaying) player.pause() else player.play() }
                )
                "downloads" -> DownloadScreen(
                    modifier = Modifier.weight(1f), url = downloadUrl, onUrlChange = { downloadUrl = it },
                    downloads = downloadItems, onDownload = { addDownload() },
                    onRefresh = { refreshDownloads() },
                    onOpenDownload = { item -> openDownloadedFile(context, item.id) }
                )
                else -> MoreScreen(
                    modifier = Modifier.weight(1f), videoCount = videos.size,
                    favoriteCount = favoriteIds.size, historyCount = historyIds.size,
                    onFavorites = { selectedTab = 3; selectedList = "Favoris" },
                    onHistory = { selectedTab = 3; selectedList = "Historique" },
                    onFolders = { selectedTab = 1; selectedFilter = "Dossiers" },
                    onMusic = { profileSection = "music"; if (audioItems.isEmpty()) refreshAudio() },
                    onDownloads = { profileSection = "downloads"; refreshDownloads() },
                    onRefresh = {
                        refreshVideos()
                        if (hasAudioPermission) refreshAudio()
                        refreshDownloads()
                    }
                )
            }
        }

        if (selectedVideo != null || selectedAudio != null) {
            MiniPlayer(
                title = selectedVideo?.title ?: selectedAudio?.title.orEmpty(),
                subtitle = if (selectedAudio != null) selectedAudio!!.artist else selectedVideo?.let { formatDuration(it.durationMs) }.orEmpty(),
                thumbnailVideo = selectedVideo,
                isPlaying = playerIsPlaying,
                progress = if (playerDurationMs > 0L) (playerPositionMs.toFloat() / playerDurationMs.toFloat()).coerceIn(0f, 1f) else 0f,
                onExpand = {
                    if (selectedVideo != null) playerExpanded = true
                    else { profileSection = "music"; selectedTab = 4 }
                },
                onPlayPause = { if (player.isPlaying) player.pause() else player.play() },
                onQueue = {
                    if (selectedVideo != null) playerExpanded = true
                    else { profileSection = "music"; selectedTab = 4 }
                }
            )
        }

        BottomNavigation(selectedTab = selectedTab, onSelect = {
            if (it == 2 && selectedVideo != null) playerExpanded = true
            else {
                if (it == 4) profileSection = "profile"
                selectedTab = it
            }
        })
    }
}

@Composable
private fun CinematicHomeScreen(
    modifier: Modifier,
    videos: List<VideoItem>,
    historyIds: List<Long>,
    favoriteIds: List<Long>,
    resumePositions: Map<Long, Long>,
    loading: Boolean,
    hasPermission: Boolean,
    limitedAccess: Boolean,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onOpenVideo: (VideoItem) -> Unit,
    onToggleFavorite: (VideoItem) -> Unit,
    onSearch: () -> Unit,
    onCollection: () -> Unit,
    onProfile: () -> Unit
 ) {
    var category by rememberSaveable { mutableStateOf("Découvrir") }
    var showHeroInfo by rememberSaveable { mutableStateOf(false) }
    val shorts = videos.filter { isShortVideo(it) }
    val films = videos.filterNot { isShortVideo(it) }
    val history = historyIds.mapNotNull { id -> videos.firstOrNull { it.id == id } }
    val hero = when (category) {
        "Films" -> films.firstOrNull()
        "Courtes" -> shorts.firstOrNull()
        "Ma collection" -> videos.firstOrNull { favoriteIds.contains(it.id) }
        else -> films.firstOrNull() ?: shorts.firstOrNull()
    }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().height(58.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("NEXA", fontSize = 29.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.5).sp)
                Text("PLAY", fontSize = 25.sp, fontWeight = FontWeight.Light, letterSpacing = (-1.2).sp)
                Spacer(Modifier.weight(1f))
                HeaderAction(Icons.Default.Search, "Rechercher", onClick = onSearch)
                HeaderAction(Icons.Default.Favorite, "Ma collection", onClick = onCollection)
                HeaderAction(Icons.Default.Settings, "Profil", onClick = onProfile)
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 12.dp, bottom = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                listOf("Découvrir", "Films", "Courtes", "Ma collection").forEach { label ->
                    val active = category == label
                    Surface(
                        modifier = Modifier.clip(CircleShape).clickable {
                            if (label == "Ma collection") onCollection() else category = label
                        },
                        color = if (active) Accent else Color(0xFF1A1A1D),
                        shape = CircleShape
                    ) {
                        Text(
                            label,
                            Modifier.padding(horizontal = 17.dp, vertical = 11.dp),
                            color = if (active) Color.White else Color(0xFFCACACA),
                            fontSize = 13.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }

        if (!hasPermission) {
            item {
                EmptyStateCard(
                    "Votre cinéma commence ici",
                    "Autorise l'accès aux vidéos pour découvrir les contenus enregistrés sur ton téléphone."
                )
                Button(onClick = onRequestPermission, modifier = Modifier.fillMaxWidth()) {
                    Text("Autoriser l'accès aux vidéos")
                }
            }
        } else if (loading) {
            item {
                Box(Modifier.fillMaxWidth().height(270.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Accent)
                }
            }
        } else if (videos.isEmpty()) {
            item {
                Box(
                    Modifier.fillMaxWidth().padding(top = 10.dp).height(350.dp)
                        .clip(RoundedCornerShape(24.dp)).background(Color(0xFF151518)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        Modifier.padding(26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Default.VideoLibrary, null, tint = Accent, modifier = Modifier.size(48.dp))
                        Text("Votre espace cinéma", fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Text(
                            if (limitedAccess) {
                                "Android limite actuellement l'accès aux vidéos sélectionnées. Autorise l'accès à toutes tes vidéos pour afficher toute ta bibliothèque."
                            } else {
                                "Aucune vidéo disponible pour le moment. Ajoute des vidéos sur ton téléphone ou actualise ta bibliothèque."
                            },
                            color = MutedText, fontSize = 14.sp, lineHeight = 20.sp
                        )
                        Button(onClick = { if (limitedAccess) onRequestPermission() else onRefresh() }) {
                            Icon(if (limitedAccess) Icons.Default.Settings else Icons.Default.Refresh, null)
                            Text(if (limitedAccess) "  Gérer l'accès aux vidéos" else "  Actualiser")
                        }
                    }
                }
            }
        } else {
            if (hero != null) {
                item {
                    Box(
                        Modifier.fillMaxWidth().height(350.dp)
                            .clip(RoundedCornerShape(25.dp))
                            .background(Color(0xFF202024))
                    ) {
                        VideoThumbnail(hero, Modifier.fillMaxSize())
                        Box(
                            Modifier.fillMaxSize().background(
                                Brush.verticalGradient(
                                    0f to Color.Black.copy(alpha = 0.02f),
                                    0.36f to Color.Black.copy(alpha = 0.12f),
                                    1f to Color(0xFF080808).copy(alpha = 0.98f)
                                )
                            )
                        )
                        Column(
                            Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp)
                        ) {
                            Surface(color = Accent, shape = RoundedCornerShape(5.dp)) {
                                Text(
                                    "À LA UNE",
                                    Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                    color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 1.1.sp
                                )
                            }
                            Text(
                                hero.title,
                                color = Color.White, fontSize = 25.sp, lineHeight = 29.sp,
                                fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "${if (isShortVideo(hero)) "Format court" else "Dans votre bibliothèque"}  •  ${formatDuration(hero.durationMs)}",
                                color = Color(0xFFD0D0D0), fontSize = 12.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                                Button(
                                    onClick = { onOpenVideo(hero) },
                                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = Accent),
                                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp)
                                ) {
                                    Icon(Icons.Default.PlayArrow, null); Text("  Lecture")
                                }
                                IconButton(
                                    onClick = { onToggleFavorite(hero) },
                                    modifier = Modifier.size(42.dp).background(Color.White.copy(alpha = 0.14f), CircleShape)
                                ) {
                                    Icon(
                                        if (favoriteIds.contains(hero.id)) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        "Ajouter à ma collection", tint = Color.White
                                    )
                                }
                                IconButton(
                                    onClick = { showHeroInfo = true },
                                    modifier = Modifier.size(42.dp).background(Color.White.copy(alpha = 0.14f), CircleShape)
                                ) { Icon(Icons.Default.Info, "Informations sur la vidéo", tint = Color.White) }
                            }
                        }
                    }
                    Spacer(Modifier.height(27.dp))
                }
            }

            val featured = when (category) {
                "Films" -> films
                "Courtes" -> shorts
                "Ma collection" -> videos.filter { favoriteIds.contains(it.id) }
                else -> films
            }
            if (featured.isNotEmpty()) {
                item {
                    HomeSectionHeading(if (category == "Ma collection") "Votre collection" else "Sélection exclusive", featured.size)
                    LazyRow(
                        modifier = Modifier.fillMaxWidth().padding(top = 13.dp, bottom = 25.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(featured.take(12), key = { "featured-${it.id}" }) { video ->
                            Column(Modifier.width(174.dp).clickable { onOpenVideo(video) }) {
                                Box(Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(14.dp))) {
                                    VideoThumbnail(video, Modifier.fillMaxSize())
                                    Surface(
                                        Modifier.align(Alignment.BottomStart).padding(7.dp),
                                        color = Color.Black.copy(alpha = 0.72f), shape = RoundedCornerShape(4.dp)
                                    ) {
                                        Text(formatDuration(video.durationMs), Modifier.padding(horizontal = 6.dp, vertical = 3.dp), color = Color.White, fontSize = 10.sp)
                                    }
                                }
                                Text(video.title, Modifier.padding(top = 8.dp), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(if (isShortVideo(video)) "Format court" else formatSize(video.sizeBytes), color = MutedText, fontSize = 11.sp)
                            }
                        }
                    }
                }
            } else if (category != "Découvrir") {
                item {
                    EmptyStateCard(
                        if (category == "Courtes") "Aucun format court" else if (category == "Films") "Aucun film disponible" else "Votre collection est vide",
                        "Les vidéos correspondantes apparaîtront ici dès qu'elles seront disponibles."
                    )
                }
            }

            if (shorts.isNotEmpty() && category != "Courtes" && category != "Ma collection") {
                item {
                    HomeSectionHeading("Formats courts", shorts.size)
                    LazyRow(
                        modifier = Modifier.fillMaxWidth().padding(top = 13.dp, bottom = 25.dp),
                        horizontalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        items(shorts.take(12), key = { "short-${it.id}" }) { video ->
                            Column(Modifier.width(116.dp).clickable { onOpenVideo(video) }) {
                                Box(Modifier.fillMaxWidth().height(190.dp).clip(RoundedCornerShape(16.dp))) {
                                    VideoThumbnail(video, Modifier.fillMaxSize())
                                    Box(Modifier.fillMaxWidth().height(65.dp).align(Alignment.BottomCenter).background(
                                        Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)))
                                    ))
                                    Text(formatDuration(video.durationMs), Modifier.align(Alignment.BottomStart).padding(9.dp), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                                Text(video.title, Modifier.padding(top = 7.dp), maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }

            if (history.isNotEmpty()) {
                item {
                    HomeSectionHeading("Votre bibliothèque", history.size)
                    Text("Reprendre la lecture", Modifier.padding(top = 5.dp), color = MutedText, fontSize = 12.sp)
                    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        history.take(5).forEach { video ->
                            val position = resumePositions[video.id]
                                ?: 0L
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp))
                                    .background(Color(0xFF151518)).clickable { onOpenVideo(video) }
                                    .padding(9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                VideoThumbnail(video, Modifier.size(112.dp, 70.dp).clip(RoundedCornerShape(9.dp)))
                                Column(Modifier.weight(1f).padding(start = 11.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(video.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                    Text(
                                        if (position > 0L) "Reprendre à ${formatDuration(position)}" else "Récemment consultée",
                                        color = MutedText, fontSize = 11.sp
                                    )
                                    val progress = if (video.durationMs > 0L) (position.toFloat() / video.durationMs).coerceIn(0f, 1f) else 0f
                                    Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(Color(0xFF3B3B3B))) {
                                        Box(Modifier.fillMaxWidth(progress).height(3.dp).background(Accent))
                                    }
                                }
                                Icon(Icons.Default.PlayArrow, "Reprendre la lecture", tint = Accent)
                            }
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                }
            }
        }
    }
    if (showHeroInfo && hero != null) {
        AlertDialog(
            onDismissRequest = { showHeroInfo = false },
            title = { Text(hero.title) },
            text = {
                Text(
                    "Durée : ${formatDuration(hero.durationMs)}\nTaille : ${formatSize(hero.sizeBytes)}\nFormat : ${if (isShortVideo(hero)) "Portrait · court" else "Vidéo classique"}\nDossier : ${folderLabel(hero.folderPath)}"
                )
            },
            confirmButton = {
                Button(onClick = { showHeroInfo = false; onOpenVideo(hero) }) { Text("Lire") }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showHeroInfo = false }) { Text("Fermer") }
            },
            containerColor = PanelColor,
            titleContentColor = Color.White,
            textContentColor = MutedText
        )
    }
}

@Composable
private fun PlayerHubScreen(
    modifier: Modifier, video: VideoItem?, isPlaying: Boolean,
    positionMs: Long, durationMs: Long, onPlay: () -> Unit,
    onTogglePlayback: () -> Unit, onExplore: () -> Unit
) {
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Lecture", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        if (video == null) {
            EmptyStateCard("Aucune lecture en cours", "Choisis une vidéo dans Explorer ou dans ta collection pour commencer.")
            Button(onClick = onExplore, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Search, null); Text("  Explorer les vidéos")
            }
        } else {
            VideoThumbnail(video, Modifier.fillMaxWidth().height(210.dp).clip(RoundedCornerShape(20.dp)))
            Text(video.title, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("${formatDuration(positionMs)} / ${formatDuration(durationMs)}", color = MutedText)
            Button(onClick = onPlay, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.PlayArrow, null); Text("  Ouvrir le lecteur")
            }
            Button(onClick = onTogglePlayback, modifier = Modifier.fillMaxWidth()) {
                Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, null)
                Text(if (isPlaying) "  Mettre en pause" else "  Reprendre")
            }
        }
    }
}

@Composable
private fun HomeSectionHeading(title: String, count: Int) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Spacer(Modifier.weight(1f))
        Text(count.toString(), color = MutedText, fontSize = 12.sp)
    }
}

@Composable
private fun VideoLibraryScreen(
    modifier: Modifier,
    videos: List<VideoItem>,
    currentVideoId: Long?,
    loading: Boolean,
    hasPermission: Boolean,
    limitedAccess: Boolean,
    selectedFilter: String,
    selectedList: String,
    gridMode: Boolean,
    searchOpen: Boolean,
    searchQuery: String,
    favoriteIds: List<Long>,
    historyIds: List<Long>,
    onSearchQueryChange: (String) -> Unit,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onFilterChange: (String) -> Unit,
    onSelectList: (String) -> Unit,
    onToggleGrid: () -> Unit,
    onToggleSearch: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenMusic: () -> Unit,
    onOpenVideo: (VideoItem) -> Unit,
    onToggleFavorite: (VideoItem) -> Unit,
    onShareVideo: (VideoItem) -> Unit
) {
    val filtered = videos.filter { it.title.contains(searchQuery, ignoreCase = true) }
    val favoriteVideos = filtered.filter { favoriteIds.contains(it.id) }
    val historyVideos = historyIds.mapNotNull { id -> filtered.find { it.id == id } }
    val shortVideos = filtered.filter { isShortVideo(it) }
    val longVideos = filtered.filterNot { isShortVideo(it) }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().height(58.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("NEXA", fontSize = 31.sp, fontWeight = FontWeight.Black, letterSpacing = (-1.5).sp)
                    Text("PLAY", fontSize = 26.sp, fontWeight = FontWeight.Light, letterSpacing = (-1.2).sp)
                }
                Spacer(Modifier.weight(1f))
                HeaderAction(Icons.Default.MusicNote, "Musique", highlighted = true, onClick = onOpenMusic)
                HeaderAction(if (gridMode) Icons.Default.List else Icons.Default.ViewAgenda, "Changer l'affichage", onClick = onToggleGrid)
                HeaderAction(Icons.Default.History, "Historique", onClick = onOpenHistory)
                HeaderAction(Icons.Default.Search, "Rechercher", onClick = onToggleSearch)
            }
        }

        if (searchOpen) {
            item {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Rechercher dans les vidéos") },
                    leadingIcon = { Icon(Icons.Default.Search, null) }
                )
            }
        }

        item {
            Spacer(Modifier.height(20.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterPill(Icons.Default.GridView, "Tout", selectedFilter == "Tout") { onFilterChange("Tout") }
                FilterPill(Icons.Default.List, "Listes", selectedFilter == "Listes") { onFilterChange("Listes") }
                FilterPill(Icons.Default.Folder, "Dossiers", selectedFilter == "Dossiers") { onFilterChange("Dossiers") }
                FilterPill(Icons.Default.VideoLibrary, "Vidéos", selectedFilter == "Vidéos") { onFilterChange("Vidéos") }
            }
            Spacer(Modifier.height(25.dp))
        }

        if (!hasPermission) {
            item {
                EmptyStateCard(
                    title = "Accéder à vos vidéos",
                    subtitle = "Autorise Nexa Play à lire les vidéos enregistrées sur ton téléphone."
                )
                Button(onClick = onRequestPermission, modifier = Modifier.fillMaxWidth()) {
                    Text("Autoriser l'accès aux vidéos")
                }
            }
        } else if (loading) {
            item {
                Box(Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Accent)
                }
            }
        } else {
            if (limitedAccess) {
                item {
                    EmptyStateCard(
                        title = "Accès limité aux vidéos",
                        subtitle = "Android autorise Nexa Play à voir uniquement les vidéos que tu as sélectionnées. Appuie ici pour modifier l'accès et autoriser toutes tes vidéos."
                    )
                    Button(onClick = onRequestPermission, modifier = Modifier.fillMaxWidth()) {
                        Text("Gérer l'accès aux vidéos")
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
            when (selectedFilter) {
                "Listes" -> {
                    item {
                        Text("Listes", fontSize = 23.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            PlaylistTile("Favoris", favoriteVideos.size, Icons.Default.Favorite) {
                                onSelectList("Favoris")
                            }
                            PlaylistTile("Historique", historyVideos.size, Icons.Default.History) {
                                onSelectList("Historique")
                            }
                        }
                        Spacer(Modifier.height(20.dp))
                    }
                    val listVideos = when (selectedList) {
                        "Favoris" -> favoriteVideos
                        "Historique" -> historyVideos
                        else -> emptyList()
                    }
                    if (selectedList != "Toutes") {
                        item {
                            Text(selectedList, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(12.dp))
                        }
                        if (listVideos.isEmpty()) {
                            item { Text("Cette liste est encore vide.", color = MutedText) }
                        } else {
                            items(listVideos, key = { "list-\${selectedList}-\${it.id}" }) { video ->
                                VideoListItem(
                                    video, favoriteIds.contains(video.id), video.id == currentVideoId, onOpenVideo,
                                    onToggleFavorite, onShareVideo
                                )
                            }
                        }
                    }
                }
                "Dossiers" -> {
                    val folders = filtered.groupBy { folderLabel(it.folderPath) }.toSortedMap()
                    if (folders.isEmpty()) item { Text("Aucun dossier vidéo trouvé.", color = MutedText) }
                    folders.forEach { (folder, itemsInFolder) ->
                        item(key = "folder-title-$folder") {
                            Row(
                                Modifier.fillMaxWidth().padding(top = 7.dp, bottom = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Folder, null, tint = Accent)
                                Text(folder, Modifier.padding(start = 9.dp), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.weight(1f))
                                Text(itemsInFolder.size.toString(), color = MutedText)
                            }
                        }
                        items(itemsInFolder, key = { "folder-\${folder}-\${it.id}" }) { video ->
                            VideoListItem(
                                video, favoriteIds.contains(video.id), video.id == currentVideoId, onOpenVideo,
                                onToggleFavorite, onShareVideo
                            )
                        }
                    }
                }
                "Vidéos" -> {
                    item { SectionTitle("Vidéos") }
                    if (longVideos.isEmpty()) {
                        item { Text("Aucune vidéo de plus de six minutes.", color = MutedText) }
                    } else {
                        itemsIndexed(longVideos, key = { _, item -> "long-\${item.id}" }) { index, video ->
                            if (index == 0 || dateKey(longVideos[index - 1]) != dateKey(video)) {
                                DateHeading(video.dateAddedSeconds)
                            }
                            VideoListItem(
                                video, favoriteIds.contains(video.id), video.id == currentVideoId, onOpenVideo,
                                onToggleFavorite, onShareVideo
                            )
                        }
                    }
                }
                else -> {
                    item {
                        SectionTitle("Courts métrages")
                        Spacer(Modifier.height(12.dp))
                    }
                    if (shortVideos.isEmpty()) {
                        item {
                            Text(
                                if (videos.isEmpty() && limitedAccess) "Aucune vidéo n'a encore été sélectionnée pour Nexa Play."
                                else if (videos.isEmpty()) "Aucune vidéo trouvée sur cet appareil."
                                else "Aucun court métrage de six minutes ou moins.",
                                color = MutedText
                            )
                            Spacer(Modifier.height(18.dp))
                        }
                    } else {
                        item {
                            Row(
                                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(11.dp)
                            ) {
                                shortVideos.forEach { video ->
                                    ShortVideoCard(
                                        video = video,
                                        isFavorite = favoriteIds.contains(video.id),
                                        onOpen = { onOpenVideo(video) },
                                        onFavorite = { onToggleFavorite(video) },
                                        onShare = { onShareVideo(video) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(25.dp))
                        }
                    }
                    item { SectionTitle("Vidéos") }
                    if (longVideos.isEmpty()) {
                        item {
                            Text("Les vidéos de plus de six minutes apparaîtront ici.", color = MutedText)
                        }
                    } else if (gridMode) {
                        items(longVideos.chunked(2), key = { chunk -> "grid-\${chunk.first().id}" }) { chunk ->
                            Row(
                                Modifier.fillMaxWidth().padding(top = 12.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                chunk.forEach { video ->
                                    GridVideoCard(video, Modifier.weight(1f)) { onOpenVideo(video) }
                                }
                                if (chunk.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    } else {
                        itemsIndexed(longVideos, key = { _, item -> "video-\${item.id}" }) { index, video ->
                            if (index == 0 || dateKey(longVideos[index - 1]) != dateKey(video)) {
                                DateHeading(video.dateAddedSeconds)
                            }
                            VideoListItem(
                                video, favoriteIds.contains(video.id), video.id == currentVideoId, onOpenVideo,
                                onToggleFavorite, onShareVideo
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeaderAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    IconButton(onClick = onClick, modifier = Modifier.size(45.dp)) {
        Box(
            Modifier.size(if (highlighted) 39.dp else 42.dp)
                .clip(CircleShape)
                .background(if (highlighted) Color(0xFFFFD17A) else Color.Transparent),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, description, tint = if (highlighted) Color(0xFF25201A) else Color(0xFFBDBDBD), modifier = Modifier.size(27.dp))
        }
    }
}

@Composable
private fun FilterPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.height(50.dp).clickable(onClick = onClick),
        shape = CircleShape,
        color = if (selected) Accent else PanelColor
    ) {
        Row(
            Modifier.padding(horizontal = if (selected) 17.dp else 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, label, tint = if (selected) Color.Black else Color.LightGray, modifier = Modifier.size(22.dp))
            if (selected) {
                Text(label, Modifier.padding(start = 9.dp), color = Color.Black, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontSize = 21.sp, fontWeight = FontWeight.Bold, color = SoftWhite)
    }
}

@Composable
private fun DateHeading(dateAddedSeconds: Long) {
    if (dateAddedSeconds > 0) {
        Text(
            formatDate(dateAddedSeconds),
            Modifier.fillMaxWidth().padding(top = 9.dp, bottom = 8.dp),
            color = MutedText,
            fontSize = 14.sp
        )
    }
}

@Composable
private fun ShortVideoCard(
    video: VideoItem,
    isFavorite: Boolean,
    onOpen: () -> Unit,
    onFavorite: () -> Unit,
    onShare: () -> Unit
) {
    var menuExpanded by remember(video.id) { mutableStateOf(false) }
    Box(
        Modifier.width(100.dp).height(140.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onOpen)
    ) {
        VideoThumbnail(video, Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxWidth().height(43.dp).align(Alignment.BottomCenter)
                .background(Color.Black.copy(alpha = 0.38f))
        )
        Text(
            formatDuration(video.durationMs),
            Modifier.align(Alignment.BottomStart).padding(start = 10.dp, bottom = 8.dp),
            color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium
        )
        IconButton(
            onClick = { menuExpanded = true },
            modifier = Modifier.align(Alignment.BottomEnd).size(34.dp)
        ) {
            Icon(Icons.Default.MoreVert, "Options de la vidéo", tint = Color.White, modifier = Modifier.size(20.dp))
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(
                    text = { Text(if (isFavorite) "Retirer des favoris" else "Ajouter aux favoris") },
                    onClick = { menuExpanded = false; onFavorite() }
                )
                DropdownMenuItem(
                    text = { Text("Partager") },
                    onClick = { menuExpanded = false; onShare() }
                )
            }
        }
    }
}

@Composable
private fun VideoListItem(
    video: VideoItem,
    isFavorite: Boolean,
    isCurrent: Boolean,
    onOpen: (VideoItem) -> Unit,
    onFavorite: (VideoItem) -> Unit,
    onShare: (VideoItem) -> Unit
) {
    var menuExpanded by remember(video.id) { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().height(100.dp).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(160.dp).height(90.dp).clip(RoundedCornerShape(17.dp)).clickable { onOpen(video) }) {
            VideoThumbnail(video, Modifier.fillMaxSize())
            Box(
                Modifier.fillMaxWidth().height(25.dp).align(Alignment.BottomCenter)
                    .background(Color.Black.copy(alpha = 0.28f))
            )
            Text(
                formatDuration(video.durationMs),
                Modifier.align(Alignment.BottomStart).padding(start = 9.dp, bottom = 5.dp),
                color = Color.White, fontSize = 11.sp
            )
        }
        Column(
            Modifier.weight(1f).padding(start = 10.dp, end = 1.dp).clickable { onOpen(video) },
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                video.title,
                fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold,
                color = if (isCurrent) Accent else SoftWhite,
                maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            Text(formatSize(video.sizeBytes), color = MutedText, fontSize = 12.sp)
        }
        Box {
            IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.MoreVert, "Plus d'options", tint = Color.White)
            }
            DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                DropdownMenuItem(
                    text = { Text("Lire") },
                    onClick = { menuExpanded = false; onOpen(video) }
                )
                DropdownMenuItem(
                    text = { Text(if (isFavorite) "Retirer des favoris" else "Ajouter aux favoris") },
                    onClick = { menuExpanded = false; onFavorite(video) }
                )
                DropdownMenuItem(
                    text = { Text("Partager") },
                    onClick = { menuExpanded = false; onShare(video) }
                )
            }
        }
    }
}

@Composable
private fun GridVideoCard(video: VideoItem, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    Column(modifier.clickable(onClick = onOpen)) {
        VideoThumbnail(video, Modifier.fillMaxWidth().height(105.dp).clip(RoundedCornerShape(14.dp)))
        Text(video.title, Modifier.padding(top = 6.dp), maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Text(formatSize(video.sizeBytes), color = MutedText, fontSize = 11.sp)
    }
}

@Composable
private fun VideoThumbnail(video: VideoItem, modifier: Modifier = Modifier.size(width = 160.dp, height = 90.dp)) {
    val context = LocalContext.current
    val thumbnail by produceState<Bitmap?>(initialValue = null, key1 = video.uri) {
        value = withContext(Dispatchers.IO) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val portrait = video.height > video.width
                    context.contentResolver.loadThumbnail(
                        video.uri,
                        if (portrait) android.util.Size(270, 480) else android.util.Size(480, 270),
                        null
                    )
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Video.Thumbnails.getThumbnail(
                        context.contentResolver, video.id, MediaStore.Video.Thumbnails.MINI_KIND, null
                    )
                }
            } catch (_: Exception) { null }
        }
    }
    if (thumbnail != null) {
        Image(thumbnail!!.asImageBitmap(), "Miniature de \${video.title}", modifier, contentScale = ContentScale.Crop)
    } else {
        Box(modifier.background(Color(0xFF252525)), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.PlayArrow, "Lire", tint = Color.White, modifier = Modifier.size(36.dp))
        }
    }
}

@Composable
private fun PlaylistTile(
    title: String,
    count: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    Card(
        Modifier.width(145.dp).height(94.dp).clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PanelColor)
    ) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Icon(icon, null, tint = Accent)
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text("$count vidéo(s)", color = MutedText, fontSize = 11.sp)
        }
    }
}

@Composable
private fun MusicScreen(
    modifier: Modifier,
    tracks: List<AudioItem>,
    loading: Boolean,
    hasPermission: Boolean,
    selectedAudio: AudioItem?,
    isPlaying: Boolean,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onOpenAudio: (AudioItem) -> Unit,
    onTogglePlayback: () -> Unit
) {
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Musique", fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onRefresh) { Icon(Icons.Default.Refresh, "Actualiser") }
        }
        if (!hasPermission) {
            EmptyStateCard("Accéder à votre musique", "Autorise Nexa Play à afficher les fichiers audio enregistrés sur ton téléphone.")
            Button(onClick = onRequestPermission, modifier = Modifier.fillMaxWidth()) { Text("Autoriser l'accès à la musique") }
        } else if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Accent) }
        } else if (tracks.isEmpty()) {
            EmptyStateCard("Aucun morceau trouvé", "Les fichiers audio compatibles de ton téléphone apparaîtront ici.")
        } else {
            Text("\${tracks.size} morceau(x)", color = MutedText, modifier = Modifier.padding(bottom = 12.dp))
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                items(tracks, key = { it.id }) { track ->
                    Row(
                        Modifier.fillMaxWidth().height(68.dp).clickable { onOpenAudio(track) }.padding(horizontal = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(PanelColor),
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Default.MusicNote, null, tint = Accent) }
                        Column(Modifier.weight(1f).padding(start = 12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                            Text("\${track.artist} • \${formatDuration(track.durationMs)}", color = MutedText, fontSize = 12.sp)
                        }
                        if (selectedAudio?.id == track.id) {
                            IconButton(onClick = onTogglePlayback) {
                                Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Lecture", tint = Accent)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DownloadScreen(
    modifier: Modifier,
    url: String,
    onUrlChange: (String) -> Unit,
    downloads: List<DownloadItem>,
    onDownload: () -> Unit,
    onRefresh: () -> Unit,
    onOpenDownload: (DownloadItem) -> Unit
) {
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth().height(64.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Télécharger", fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onRefresh) { Icon(Icons.Default.Refresh, "Actualiser les téléchargements") }
        }
        Text(
            "Télécharge un fichier vidéo à partir d'un lien direct autorisé (HTTP ou HTTPS).",
            color = MutedText,
            fontSize = 13.sp
        )
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = url,
            onValueChange = onUrlChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = { Text("https://exemple.com/video.mp4") },
            label = { Text("Lien direct du fichier") }
        )
        Spacer(Modifier.height(8.dp))
        Button(onClick = onDownload, modifier = Modifier.fillMaxWidth(), enabled = url.isNotBlank()) {
            Icon(Icons.Default.Download, null)
            Text("  Télécharger")
        }
        Spacer(Modifier.height(22.dp))
        Text("Mes téléchargements", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        if (downloads.isEmpty()) {
            Text("Aucun téléchargement lancé depuis Nexa Play.", color = MutedText)
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(downloads, key = { it.id }) { item ->
                    Card(
                        Modifier.fillMaxWidth().clickable {
                            if (item.status == DownloadManager.STATUS_SUCCESSFUL) onOpenDownload(item)
                        },
                        colors = CardDefaults.cardColors(containerColor = PanelColor)
                    ) {
                        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(item.title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                            Text(downloadStatus(item.status), color = if (item.status == DownloadManager.STATUS_SUCCESSFUL) Accent else MutedText, fontSize = 12.sp)
                            if (item.totalBytes > 0) {
                                Text("\${formatSize(item.downloadedBytes)} / \${formatSize(item.totalBytes)}", color = MutedText, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoreScreen(
    modifier: Modifier,
    videoCount: Int,
    favoriteCount: Int,
    historyCount: Int,
    onFavorites: () -> Unit,
    onHistory: () -> Unit,
    onFolders: () -> Unit,
    onMusic: () -> Unit,
    onDownloads: () -> Unit,
    onRefresh: () -> Unit
) {
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Text("Profil", Modifier.padding(top = 18.dp, bottom = 18.dp), fontSize = 28.sp, fontWeight = FontWeight.Bold)
        MoreAction(Icons.Default.Favorite, "Mes favoris", "$favoriteCount vidéo(s)", onFavorites)
        MoreAction(Icons.Default.History, "Historique", "$historyCount vidéo(s)", onHistory)
        MoreAction(Icons.Default.Folder, "Par dossiers", "$videoCount vidéo(s) sur l'appareil", onFolders)
        MoreAction(Icons.Default.MusicNote, "Ma musique", "Parcourir les fichiers audio", onMusic)
        MoreAction(Icons.Default.Download, "Mes téléchargements", "Gérer les téléchargements", onDownloads)
        MoreAction(Icons.Default.Refresh, "Actualiser la bibliothèque", "Rechercher les nouveaux fichiers", onRefresh)
    }
}

@Composable
private fun MoreAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(13.dp)).background(PanelColor), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Accent)
        }
        Column(Modifier.weight(1f).padding(start = 13.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = MutedText, fontSize = 12.sp)
        }
        Text("›", color = MutedText, fontSize = 25.sp)
    }
}

@Composable
private fun MiniPlayer(
    title: String,
    subtitle: String,
    thumbnailVideo: VideoItem?,
    isPlaying: Boolean,
    progress: Float,
    onExpand: () -> Unit,
    onPlayPause: () -> Unit,
    onQueue: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 0.dp).background(Color(0xFF1B1B1D))
            .clickable(onClick = onExpand)
    ) {
        Row(
            Modifier.fillMaxWidth().height(68.dp).padding(horizontal = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (thumbnailVideo != null) {
                VideoThumbnail(thumbnailVideo, Modifier.size(64.dp, 45.dp).clip(RoundedCornerShape(8.dp)))
            } else {
                Box(Modifier.size(64.dp, 45.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xFF303030)), contentAlignment = Alignment.Center) {
                    Icon(Icons.Default.MusicNote, null, tint = Accent)
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) Text(subtitle, fontSize = 10.sp, color = MutedText, maxLines = 1)
            }
            IconButton(onClick = onPlayPause) {
                Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Lecture ou pause", tint = Color.White, modifier = Modifier.size(28.dp))
            }
            IconButton(onClick = onQueue) {
                Icon(Icons.Default.List, "Ouvrir la lecture", tint = Color.White, modifier = Modifier.size(27.dp))
            }
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp).height(2.dp).background(Color(0xFF3A3A3A))) {
            Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(2.dp).background(Color.White))
        }
    }
}

@Composable
private fun BottomNavigation(selectedTab: Int, onSelect: (Int) -> Unit) {
    NavigationBar(containerColor = Color(0xFF101012), contentColor = Color.White) {
        val labels = listOf("Accueil", "Explorer", "Lecture", "Collection", "Profil")
        val icons = listOf(Icons.Default.PlayArrow, Icons.Default.Search, Icons.Default.VideoLibrary, Icons.Default.Favorite, Icons.Default.Settings)
        labels.forEachIndexed { index, label ->
            NavigationBarItem(
                selected = selectedTab == index,
                onClick = { onSelect(index) },
                icon = { Icon(icons[index], label, modifier = Modifier.size(27.dp)) },
                label = { Text(label, maxLines = 1, fontSize = 11.sp) },
                colors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                    selectedIconColor = Accent,
                    selectedTextColor = Accent,
                    indicatorColor = Color.Transparent,
                    unselectedIconColor = Color.White,
                    unselectedTextColor = Color.White
                )
            )
        }
    }
}

@Composable
private fun ImmersivePlayerScreen(
    video: VideoItem,
    player: ExoPlayer,
    playlist: List<VideoItem>,
    onBack: () -> Unit,
    onOpenVideo: (VideoItem) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    var controlsVisible by rememberSaveable(video.id) { mutableStateOf(true) }
    var position by remember { mutableStateOf(0L) }
    var duration by remember { mutableStateOf(0L) }
    var locked by rememberSaveable(video.id) { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var speedIndex by rememberSaveable { mutableStateOf(1) }
    val speeds = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)

    LaunchedEffect(Unit) {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        activity?.let {
            WindowInsetsControllerCompat(it.window, it.window.decorView)
                .hide(WindowInsetsCompat.Type.systemBars())
        }
    }
    LaunchedEffect(player) {
        while (true) {
            position = player.currentPosition.coerceAtLeast(0)
            duration = player.duration.takeIf { it > 0 } ?: 0L
            delay(400)
        }
    }
    DisposableEffect(activity) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.let {
                WindowInsetsControllerCompat(it.window, it.window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .clickable { if (!locked) controlsVisible = !controlsVisible }
    ) {
        AndroidView(
            factory = { viewContext ->
                PlayerView(viewContext).apply {
                    this.player = player
                    useController = false
                    resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (locked) {
            Surface(
                Modifier.align(Alignment.CenterEnd).padding(12.dp).clickable { locked = false },
                color = Color.Black.copy(alpha = 0.55f),
                shape = CircleShape
            ) {
                Icon(Icons.Default.Lock, "Déverrouiller les commandes", Modifier.padding(13.dp), tint = Color.White)
            }
        } else if (controlsVisible) {
            Row(
                Modifier.fillMaxWidth().align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.35f))
                    .padding(horizontal = 15.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Retour", tint = Color.White) }
                Text(video.title, Modifier.weight(1f), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 16.sp)
                IconButton(onClick = {
                    Toast.makeText(context, "Aucun sous-titre externe n'est associé à cette vidéo.", Toast.LENGTH_SHORT).show()
                }) { Icon(Icons.Default.ClosedCaption, "Sous-titres", tint = Color.White) }
                Box {
                    IconButton(onClick = { menuExpanded = true }) { Icon(Icons.Default.MoreVert, "Options du lecteur", tint = Color.White) }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Vitesse : \${speeds[speedIndex]}×") },
                            onClick = {
                                speedIndex = (speedIndex + 1) % speeds.size
                                player.setPlaybackParameters(PlaybackParameters(speeds[speedIndex]))
                                menuExpanded = false
                            }
                        )
                    }
                }
            }
            Row(
                Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(42.dp)
            ) {
                IconButton(onClick = { player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0)) }, modifier = Modifier.size(56.dp)) {
                    Text("↶10", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = { if (player.isPlaying) player.pause() else player.play() }, modifier = Modifier.size(66.dp)) {
                    Icon(if (player.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Lecture/Pause", tint = Color.White, modifier = Modifier.size(56.dp))
                }
                IconButton(onClick = { player.seekTo(player.currentPosition + 10_000) }, modifier = Modifier.size(56.dp)) {
                    Text("10↷", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }
            Column(
                Modifier.fillMaxWidth().align(Alignment.BottomCenter)
                    .background(Color.Black.copy(alpha = 0.43f))
                    .padding(horizontal = 19.dp, vertical = 8.dp)
            ) {
                Slider(
                    value = if (duration > 0) position.toFloat().coerceIn(0f, duration.toFloat()) else 0f,
                    onValueChange = { position = it.toLong() },
                    onValueChangeFinished = { player.seekTo(position) },
                    valueRange = 0f..duration.coerceAtLeast(1).toFloat(),
                    colors = androidx.compose.material3.SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.35f)
                    )
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(formatDuration(position), color = Color.White, fontSize = 11.sp)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { locked = true; controlsVisible = false }) {
                        Icon(Icons.Default.Lock, "Verrouiller les commandes", tint = Color.White)
                    }
                    IconButton(onClick = { player.volume = if (player.volume > 0f) 0f else 1f }) {
                        Icon(Icons.Default.VolumeUp, "Activer ou couper le son", tint = Color.White)
                    }
                    IconButton(onClick = {
                        val next = playlist.firstOrNull { it.id != video.id && it.dateAddedSeconds <= video.dateAddedSeconds }
                            ?: playlist.firstOrNull { it.id != video.id }
                        if (next != null) onOpenVideo(next)
                        else Toast.makeText(context, "Aucune autre vidéo dans la bibliothèque.", Toast.LENGTH_SHORT).show()
                    }) {
                        Icon(Icons.Default.SkipNext, "Vidéo suivante", tint = Color.White)
                    }
                    Spacer(Modifier.weight(1f))
                    Text(formatDuration(duration), color = Color.White, fontSize = 11.sp)
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    playlist.filter { it.id != video.id }.take(8).forEach { next ->
                        Column(Modifier.width(112.dp).clickable { onOpenVideo(next) }) {
                            VideoThumbnail(next, Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(8.dp)))
                            Text(next.title, color = Color.White, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyStateCard(title: String, subtitle: String) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = PanelColor)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MutedText)
        }
    }
}

internal fun isShortVideoFormat(durationMs: Long, width: Int, height: Int): Boolean =
    durationMs in 1..SHORT_VIDEO_LIMIT_MS && width > 0 && height > width

private fun isShortVideo(video: VideoItem): Boolean =
    isShortVideoFormat(video.durationMs, video.width, video.height)

private fun hasVideoPermission(context: Context): Boolean =
    hasFullVideoPermission(context) ||
        (Build.VERSION.SDK_INT >= 34 &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            ) == PackageManager.PERMISSION_GRANTED)

private fun hasFullVideoPermission(context: Context): Boolean = when {
    Build.VERSION.SDK_INT >= 33 ->
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_MEDIA_VIDEO
        ) == PackageManager.PERMISSION_GRANTED
    else ->
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
}

private fun requiredVideoPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
    )
    Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_VIDEO)
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

private fun hasAudioPermission(context: Context): Boolean = when {
    Build.VERSION.SDK_INT >= 33 ->
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
    else ->
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
}

private fun requiredAudioPermissions(): Array<String> = if (Build.VERSION.SDK_INT >= 33) {
    arrayOf(Manifest.permission.READ_MEDIA_AUDIO)
} else {
    arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

private fun loadDeviceVideos(context: Context): List<VideoItem> {
    val resolver = context.contentResolver
    val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    val projection = mutableListOf(
        MediaStore.Video.Media._ID,
        MediaStore.Video.Media.DISPLAY_NAME,
        MediaStore.Video.Media.DURATION,
        MediaStore.Video.Media.SIZE,
        MediaStore.Video.Media.DATE_ADDED,
        MediaStore.Video.Media.WIDTH,
        MediaStore.Video.Media.HEIGHT
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        projection.add(MediaStore.MediaColumns.RELATIVE_PATH)
    }
    val result = mutableListOf<VideoItem>()
    try {
        resolver.query(
            collection,
            projection.toTypedArray(),
            null,
            null,
            "\${MediaStore.Video.Media.DATE_ADDED} DESC"
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val sizeColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val dateColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
            val widthColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
            val heightColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
            val folderColumn = cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                result.add(
                    VideoItem(
                        id = id,
                        title = cursor.getString(nameColumn) ?: "Vidéo sans titre",
                        durationMs = cursor.getLong(durationColumn),
                        sizeBytes = cursor.getLong(sizeColumn),
                        dateAddedSeconds = cursor.getLong(dateColumn),
                        folderPath = if (folderColumn >= 0) cursor.getString(folderColumn).orEmpty() else "",
                        uri = ContentUris.withAppendedId(collection, id),
                        width = cursor.getInt(widthColumn),
                        height = cursor.getInt(heightColumn)
                    )
                )
            }
        }
    } catch (_: Exception) {
        return emptyList()
    }
    return result
}

private fun loadDeviceAudio(context: Context): List<AudioItem> {
    val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    val projection = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.DURATION
    )
    val result = mutableListOf<AudioItem>()
    try {
        context.contentResolver.query(
            collection,
            projection,
            "\${MediaStore.Audio.Media.IS_MUSIC} != 0",
            null,
            "\${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idColumn)
                result.add(
                    AudioItem(
                        id = id,
                        title = cursor.getString(titleColumn) ?: "Audio sans titre",
                        artist = cursor.getString(artistColumn)?.takeIf { it != "<unknown>" } ?: "Artiste inconnu",
                        durationMs = cursor.getLong(durationColumn),
                        uri = ContentUris.withAppendedId(collection, id)
                    )
                )
            }
        }
    } catch (_: Exception) {
        return emptyList()
    }
    return result
}

private fun queryDownloads(context: Context, ids: List<Long>): List<DownloadItem> {
    val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
    return ids.distinct().mapNotNull { id ->
        runCatching {
            manager.query(DownloadManager.Query().setFilterById(id))?.use { cursor ->
                if (!cursor.moveToFirst()) return@use null
                DownloadItem(
                    id = id,
                    title = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)),
                    status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)),
                    downloadedBytes = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)),
                    totalBytes = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                )
            }
        }.getOrNull()
    }
}

private fun openDownloadedFile(context: Context, id: Long) {
    try {
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val uri = manager.getUriForDownloadedFile(id)
        if (uri == null) {
            Toast.makeText(context, "Le fichier n'est pas encore disponible.", Toast.LENGTH_SHORT).show()
            return
        }
        val mime = manager.getMimeTypeForDownloadedFile(id) ?: "video/*"
        val intent = Intent(Intent.ACTION_VIEW).setDataAndType(uri, mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(intent, "Ouvrir la vidéo"))
    } catch (_: Exception) {
        Toast.makeText(context, "Aucune application ne peut ouvrir ce fichier.", Toast.LENGTH_LONG).show()
    }
}

private fun downloadStatus(status: Int): String = when (status) {
    DownloadManager.STATUS_PENDING -> "En attente"
    DownloadManager.STATUS_RUNNING -> "Téléchargement en cours"
    DownloadManager.STATUS_PAUSED -> "En pause"
    DownloadManager.STATUS_SUCCESSFUL -> "Téléchargement terminé · Appuie pour ouvrir"
    DownloadManager.STATUS_FAILED -> "Échec du téléchargement"
    else -> "État inconnu"
}

private fun shareVideo(context: Context, video: VideoItem) {
    try {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "video/*"
            putExtra(Intent.EXTRA_STREAM, video.uri)
            putExtra(Intent.EXTRA_SUBJECT, video.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Partager la vidéo"))
    } catch (_: Exception) {
        Toast.makeText(context, "Impossible de partager cette vidéo.", Toast.LENGTH_SHORT).show()
    }
}

private fun folderLabel(path: String): String =
    path.trimEnd('/').substringAfterLast('/').ifBlank { "Autres dossiers" }

private fun dateKey(video: VideoItem): String =
    if (video.dateAddedSeconds > 0) {
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(video.dateAddedSeconds * 1000))
    } else ""

private fun formatDate(dateAddedSeconds: Long): String =
    SimpleDateFormat("d MMMM", Locale.FRENCH).format(Date(dateAddedSeconds * 1000))

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs.coerceAtLeast(0) / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
    else String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
}

private fun formatSize(bytes: Long): String {
    if (bytes < 0) return "Taille inconnue"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024) String.format(Locale.getDefault(), "%.1f Go", mb / 1024)
    else String.format(Locale.getDefault(), "%.0f Mo", mb)
}
