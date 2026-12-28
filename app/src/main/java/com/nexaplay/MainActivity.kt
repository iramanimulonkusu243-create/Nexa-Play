package com.nexaplay

import android.Manifest
import android.app.Activity
import android.content.ContentUris
import android.content.Context
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.Size
import android.database.Cursor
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ClosedCaption
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val AppBackground = Color(0xFF090909)
private val PanelColor = Color(0xFF1C1C1E)
private val MutedText = Color(0xFF9B9B9B)
private val Accent = Color(0xFFFF3B0B)

data class VideoItem(
    val id: Long,
    val title: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val uri: Uri
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.BLACK
        window.navigationBarColor = android.graphics.Color.BLACK
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Accent,
                background = AppBackground,
                surface = PanelColor,
                onBackground = Color.White,
                onSurface = Color.White,
                onSurfaceVariant = MutedText
            )) {
                Surface(Modifier.fillMaxSize(), color = AppBackground) { NexaPlayApp() }
            }
        }
    }
}

@Composable
private fun NexaPlayApp() {
    val context = LocalContext.current
    val activity = context as? Activity
    val preferences = remember { context.getSharedPreferences("nexa_play_preferences", Context.MODE_PRIVATE) }
    var selectedTab by rememberSaveable { mutableStateOf(0) }
    var videos by remember { mutableStateOf(emptyList<VideoItem>()) }
    var selectedVideo by remember { mutableStateOf<VideoItem?>(null) }
    var playerExpanded by rememberSaveable { mutableStateOf(false) }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("Tout") }
    var hasPermission by remember { mutableStateOf(hasVideoPermission(context)) }
    var loading by remember { mutableStateOf(false) }
    val player = remember(context) { ExoPlayer.Builder(context).build() }

    val favorites = remember {
        mutableStateListOf<Long>().apply {
            addAll(preferences.getStringSet("favorite_video_ids", emptySet()).orEmpty().mapNotNull { it.toLongOrNull() })
        }
    }
    val historyIds = remember {
        mutableStateListOf<Long>().apply {
            addAll(preferences.getString("history_video_ids", "").orEmpty().split(",").mapNotNull { it.toLongOrNull() }.take(50))
        }
    }
    val scope = rememberCoroutineScope()

    fun refreshVideos() {
        if (!hasVideoPermission(context)) { hasPermission = false; return }
        scope.launch {
            loading = true
            videos = withContext(Dispatchers.IO) { loadDeviceVideos(context) }
            loading = false
        }
    }
    fun saveFavorites() {
        preferences.edit().putStringSet("favorite_video_ids", favorites.map { it.toString() }.toSet()).apply()
    }
    fun openVideo(video: VideoItem) {
        historyIds.remove(video.id)
        historyIds.add(0, video.id)
        while (historyIds.size > 50) historyIds.removeAt(historyIds.lastIndex)
        preferences.edit().putString("history_video_ids", historyIds.joinToString(",")).apply()
        selectedVideo = video
        player.setMediaItem(MediaItem.fromUri(video.uri))
        player.prepare()
        player.playWhenReady = true
        playerExpanded = true
    }

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        hasPermission = hasVideoPermission(context)
        if (hasPermission) refreshVideos() else Toast.makeText(context, "Autorise l'accès aux vidéos pour afficher ta bibliothèque.", Toast.LENGTH_LONG).show()
    }

    LaunchedEffect(Unit) {
        hasPermission = hasVideoPermission(context)
        if (hasPermission) refreshVideos()
    }
    DisposableEffect(player, activity) {
        onDispose {
            player.release()
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.let { WindowInsetsControllerCompat(it.window, it.window.decorView).show(WindowInsetsCompat.Type.systemBars()) }
        }
    }

    BackHandler(enabled = playerExpanded) { playerExpanded = false }
    BackHandler(enabled = !playerExpanded && searchOpen) { searchOpen = false; searchQuery = "" }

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

    val sourceVideos = when (selectedTab) {
        2 -> videos.filter { favorites.contains(it.id) }
        3 -> historyIds.mapNotNull { id -> videos.find { it.id == id } }
        else -> videos
    }
    val filteredVideos = sourceVideos.filter { it.title.contains(searchQuery, ignoreCase = true) }
    val shortVideos = filteredVideos.filter { it.durationMs in 1..(5 * 60 * 1000L) }

    Column(Modifier.fillMaxSize().background(AppBackground)) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("NEXA", fontSize = 30.sp, fontWeight = FontWeight.Black, letterSpacing = (-1).sp)
                    Text(" PLAY", fontSize = 30.sp, fontWeight = FontWeight.Light, letterSpacing = (-1).sp)
                    Spacer(Modifier.weight(1f))
                    HeaderIcon(Icons.Default.MusicNote, "Musique") { selectedTab = 1 }
                    HeaderIcon(Icons.Default.ViewAgenda, "Affichage") { filter = if (filter == "Tout") "Listes" else "Tout" }
                    HeaderIcon(Icons.Default.History, "Historique") { selectedTab = 3 }
                    HeaderIcon(Icons.Default.Search, "Rechercher") { searchOpen = !searchOpen }
                }
            }
            if (searchOpen) {
                item {
                    androidx.compose.material3.OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("Rechercher une vidéo") },
                        leadingIcon = { Icon(Icons.Default.Search, null) }
                    )
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    FilterChip("Tout", filter == "Tout") { filter = "Tout" }
                    FilterChip("Listes", filter == "Listes") { filter = "Listes" }
                    FilterChip("Dossiers", filter == "Dossiers") { filter = "Dossiers" }
                    FilterChip("Vidéos", filter == "Vidéos") { filter = "Vidéos" }
                }
            }
            if (selectedTab == 0 || selectedTab == 2 || selectedTab == 3) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (selectedTab == 3) "Récemment regardées" else if (selectedTab == 2) "Favoris" else "Courts métrages", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.weight(1f))
                        Text("›", color = MutedText, fontSize = 30.sp)
                    }
                }
                if (!hasPermission) {
                    item {
                        EmptyStateCard("Accéder à vos vidéos", "Nexa Play a besoin de l'autorisation Android pour afficher les vidéos de votre téléphone.")
                        Button(onClick = { permissionLauncher.launch(requiredVideoPermissions()) }, modifier = Modifier.fillMaxWidth()) { Text("Autoriser l'accès") }
                    }
                } else if (loading) {
                    item { Box(Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                } else if (shortVideos.isEmpty()) {
                    item { Text(if (videos.isEmpty()) "Aucune vidéo trouvée sur cet appareil." else "Aucun court métrage pour le moment.", color = MutedText) }
                } else {
                    item {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            shortVideos.take(12).forEach { video ->
                                ShortVideoCard(video) { openVideo(video) }
                            }
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (selectedTab == 2) "Vidéos favorites" else if (selectedTab == 3) "Historique" else "Vidéos", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { refreshVideos() }) { Icon(Icons.Default.MoreHoriz, "Options", tint = MutedText) }
                }
            }
            if (loading && videos.isEmpty()) {
                item { Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            } else if (filteredVideos.isEmpty()) {
                item { Text(if (searchQuery.isNotBlank()) "Aucun résultat." else "Les vidéos de ton téléphone apparaîtront ici.", color = MutedText) }
            } else {
                items(filteredVideos, key = { it.id }) { video ->
                    LibraryVideoRow(
                        video = video,
                        isFavorite = favorites.contains(video.id),
                        onOpen = { openVideo(video) },
                        onFavorite = {
                            if (favorites.contains(video.id)) favorites.remove(video.id) else favorites.add(video.id)
                            saveFavorites()
                        }
                    )
                }
            }
        }

        if (selectedVideo != null) {
            MiniPlayer(
                video = selectedVideo!!,
                player = player,
                onExpand = { playerExpanded = true },
                onPlayPause = { if (player.isPlaying) player.pause() else player.play() },
                onNext = {
                    val index = videos.indexOfFirst { it.id == selectedVideo!!.id }
                    if (index >= 0 && index + 1 < videos.size) openVideo(videos[index + 1])
                }
            )
        }

        NavigationBar(containerColor = Color(0xFF171717), contentColor = Color.White) {
            val labels = listOf("Vidéos", "Musique", "Télécharger", "Plus")
            val icons = listOf(Icons.Default.PlayArrow, Icons.Default.MusicNote, Icons.Default.Download, Icons.Default.GridView)
            labels.forEachIndexed { index, label ->
                NavigationBarItem(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index.coerceAtMost(3); searchOpen = false; searchQuery = "" },
                    icon = { Icon(icons[index], contentDescription = label, modifier = Modifier.size(27.dp)) },
                    label = { Text(label, maxLines = 1) },
                    colors = androidx.compose.material3.NavigationBarItemDefaults.colors(
                        selectedIconColor = Accent, selectedTextColor = Accent,
                        indicatorColor = Color.Transparent, unselectedIconColor = Color.White,
                        unselectedTextColor = Color.White
                    )
                )
            }
        }
    }
}

@Composable
private fun HeaderIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(48.dp)) {
        Icon(icon, contentDescription = description, tint = Color.LightGray, modifier = Modifier.size(27.dp))
    }
}

@Composable
private fun FilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.height(48.dp).clickable(onClick = onClick),
        shape = CircleShape,
        color = if (selected) Accent else PanelColor
    ) {
        Row(Modifier.padding(horizontal = 17.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
            Text(label, color = Color.White, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, fontSize = 14.sp)
        }
    }
}

@Composable
private fun ShortVideoCard(video: VideoItem, onOpen: () -> Unit) {
    Box(
        Modifier.width(154.dp).height(256.dp).clip(RoundedCornerShape(18.dp)).clickable(onClick = onOpen)
    ) {
        VideoThumbnail(video, Modifier.fillMaxSize())
        Box(Modifier.fillMaxWidth().align(Alignment.BottomCenter).height(65.dp).background(Color.Black.copy(alpha = 0.48f)))
        Text(formatDuration(video.durationMs), Modifier.align(Alignment.BottomStart).padding(12.dp), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Icon(Icons.Default.MoreVert, "Options", Modifier.align(Alignment.BottomEnd).padding(10.dp), tint = Color.White)
    }
}

@Composable
private fun LibraryVideoRow(video: VideoItem, isFavorite: Boolean, onOpen: () -> Unit, onFavorite: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onOpen), verticalAlignment = Alignment.CenterVertically) {
        VideoThumbnail(video, Modifier.width(148.dp).height(91.dp).clip(RoundedCornerShape(18.dp)))
        Column(Modifier.weight(1f).padding(start = 16.dp, end = 4.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(video.title, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(formatDuration(video.durationMs), fontSize = 13.sp, color = Color.White)
            Text(formatSize(video.sizeBytes), fontSize = 13.sp, color = MutedText)
        }
        IconButton(onClick = onFavorite) {
            Icon(if (isFavorite) Icons.Default.Favorite else Icons.Default.MoreVert, if (isFavorite) "Favori" else "Options", tint = if (isFavorite) Accent else Color.White)
        }
    }
}

@Composable
private fun VideoThumbnail(video: VideoItem, modifier: Modifier = Modifier.size(width = 148.dp, height = 91.dp)) {
    val context = LocalContext.current
    val thumbnail by produceState<Bitmap?>(initialValue = null, key1 = video.uri) {
        value = withContext(Dispatchers.IO) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) context.contentResolver.loadThumbnail(video.uri, Size(480, 270), null)
                else {
                    @Suppress("DEPRECATION")
                    MediaStore.Video.Thumbnails.getThumbnail(context.contentResolver, video.id, MediaStore.Video.Thumbnails.MINI_KIND, null)
                }
            } catch (_: Exception) { null }
        }
    }
    if (thumbnail != null) {
        Image(thumbnail!!.asImageBitmap(), "Miniature de ${video.title}", modifier, contentScale = ContentScale.Crop)
    } else {
        Box(modifier.background(Color(0xFF252525)), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.PlayArrow, "Lire", tint = Color.White, modifier = Modifier.size(38.dp))
        }
    }
}

@Composable
private fun MiniPlayer(video: VideoItem, player: ExoPlayer, onExpand: () -> Unit, onPlayPause: () -> Unit, onNext: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp).clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)).background(PanelColor).clickable(onClick = onExpand).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VideoThumbnail(video, Modifier.size(72.dp, 48.dp).clip(RoundedCornerShape(9.dp)))
        Text(video.title, Modifier.weight(1f).padding(horizontal = 12.dp), maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        IconButton(onClick = onPlayPause) { Icon(if (player.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Lecture", tint = Color.White) }
        IconButton(onClick = onNext) { Icon(Icons.Default.ViewAgenda, "Liste de lecture", tint = Color.White) }
    }
}

@Composable
private fun ImmersivePlayerScreen(video: VideoItem, player: ExoPlayer, playlist: List<VideoItem>, onBack: () -> Unit, onOpenVideo: (VideoItem) -> Unit) {
    val context = LocalContext.current
    val activity = context as? Activity
    var controlsVisible by rememberSaveable(video.id) { mutableStateOf(true) }
    var position by remember { mutableStateOf(0L) }
    var duration by remember { mutableStateOf(0L) }
    var locked by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        activity?.let { WindowInsetsControllerCompat(it.window, it.window.decorView).hide(WindowInsetsCompat.Type.systemBars()) }
    }
    LaunchedEffect(player) {
        while (true) {
            position = player.currentPosition.coerceAtLeast(0)
            duration = player.duration.takeIf { it > 0 } ?: 0L
            delay(500)
        }
    }
    DisposableEffect(activity) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            activity?.let { WindowInsetsControllerCompat(it.window, it.window.decorView).show(WindowInsetsCompat.Type.systemBars()) }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black).clickable { if (!locked) controlsVisible = !controlsVisible }) {
        AndroidView(
            factory = { viewContext -> PlayerView(viewContext).apply { this.player = player; useController = false; resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_FIT } },
            modifier = Modifier.fillMaxSize()
        )
        if (controlsVisible) {
            Row(Modifier.fillMaxWidth().align(Alignment.TopCenter).background(Color.Black.copy(alpha = 0.30f)).padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Retour", tint = Color.White) }
                Text(video.title, Modifier.weight(1f), color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                Icon(Icons.Default.ClosedCaption, "Sous-titres", tint = Color.White, modifier = Modifier.padding(horizontal = 10.dp))
                Icon(Icons.Default.MoreVert, "Options", tint = Color.White)
            }
            Row(Modifier.align(Alignment.Center), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(46.dp)) {
                IconButton(onClick = { player.seekTo((player.currentPosition - 10_000).coerceAtLeast(0)) }, modifier = Modifier.size(54.dp)) {
                    Text("↶10", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                IconButton(onClick = { if (player.isPlaying) player.pause() else player.play() }, modifier = Modifier.size(64.dp)) {
                    Icon(if (player.isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, "Lecture/Pause", tint = Color.White, modifier = Modifier.size(56.dp))
                }
                IconButton(onClick = { player.seekTo(player.currentPosition + 10_000) }, modifier = Modifier.size(54.dp)) {
                    Text("10↷", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }
            Column(Modifier.fillMaxWidth().align(Alignment.BottomCenter).background(Color.Black.copy(alpha = 0.42f)).padding(horizontal = 22.dp, vertical = 10.dp)) {
                Slider(
                    value = if (duration > 0) position.toFloat().coerceIn(0f, duration.toFloat()) else 0f,
                    onValueChange = { position = it.toLong() },
                    onValueChangeFinished = { player.seekTo(position) },
                    valueRange = 0f..(duration.coerceAtLeast(1).toFloat()),
                    colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color.White.copy(alpha = 0.35f))
                )
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(formatDuration(position), color = Color.White, fontSize = 12.sp)
                    Spacer(Modifier.weight(1f))
                    Row(horizontalArrangement = Arrangement.spacedBy(17.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { locked = !locked }) { Icon(Icons.Default.Lock, "Verrouiller", tint = if (locked) Accent else Color.White) }
                        IconButton(onClick = { player.volume = if (player.volume > 0f) 0f else 1f }) { Icon(Icons.Default.VolumeUp, "Volume", tint = Color.White) }
                        IconButton(onClick = { player.seekTo(player.currentPosition + 30_000) }) { Icon(Icons.Default.SkipNext, "Avancer", tint = Color.White) }
                    }
                    Spacer(Modifier.weight(1f))
                    Text(formatDuration(duration), color = Color.White, fontSize = 12.sp)
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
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
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = PanelColor)) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = MutedText)
        }
    }
}

private fun hasVideoPermission(context: Context): Boolean = when {
    Build.VERSION.SDK_INT >= 34 ->
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
    Build.VERSION.SDK_INT >= 33 -> ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED
    else -> ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
}

private fun requiredVideoPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
    Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_VIDEO)
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

private fun loadDeviceVideos(context: Context): List<VideoItem> {
    val resolver = context.contentResolver
    val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    val projection = arrayOf(MediaStore.Video.Media._ID, MediaStore.Video.Media.DISPLAY_NAME, MediaStore.Video.Media.DURATION, MediaStore.Video.Media.SIZE)
    val result = mutableListOf<VideoItem>()
    var cursor: Cursor? = null
    try {
        cursor = resolver.query(collection, projection, null, null, "${MediaStore.Video.Media.DATE_ADDED} DESC")
        cursor?.use {
            val idColumn = it.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameColumn = it.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val durationColumn = it.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val sizeColumn = it.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            while (it.moveToNext()) {
                val id = it.getLong(idColumn)
                result.add(VideoItem(id, it.getString(nameColumn) ?: "Vidéo sans titre", it.getLong(durationColumn), it.getLong(sizeColumn), ContentUris.withAppendedId(collection, id)))
            }
        }
    } catch (_: Exception) { return emptyList() }
    return result
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs.coerceAtLeast(0) / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
    else String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
}

private fun formatSize(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024) String.format(Locale.getDefault(), "%.1f Go", mb / 1024)
    else String.format(Locale.getDefault(), "%.0f Mo", mb)
}
