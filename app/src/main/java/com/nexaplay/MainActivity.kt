package com.nexaplay

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContentUris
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
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    NexaPlayApp()
                }
            }
        }
    }
}

@Composable
private fun NexaPlayApp() {
    val context = LocalContext.current
    val preferences = remember {
        context.getSharedPreferences("nexa_play_preferences", Context.MODE_PRIVATE)
    }
    var selectedTab by rememberSaveable { mutableStateOf(0) }
    var videos by remember { mutableStateOf(emptyList<VideoItem>()) }
    var selectedVideo by remember { mutableStateOf<VideoItem?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var hasPermission by remember { mutableStateOf(hasVideoPermission(context)) }
    var loading by remember { mutableStateOf(false) }

    // IDs are stored locally so these collections survive app restarts.
    val favorites = remember {
        mutableStateListOf<Long>().apply {
            addAll(
                preferences.getStringSet("favorite_video_ids", emptySet())
                    .orEmpty()
                    .mapNotNull { it.toLongOrNull() }
            )
        }
    }
    val historyIds = remember {
        mutableStateListOf<Long>().apply {
            addAll(
                preferences.getString("history_video_ids", "")
                    .orEmpty()
                    .split(",")
                    .mapNotNull { it.toLongOrNull() }
                    .take(50)
            )
        }
    }
    val scope = rememberCoroutineScope()

    fun refreshVideos() {
        if (!hasVideoPermission(context)) {
            hasPermission = false
            return
        }
        scope.launch {
            loading = true
            videos = withContext(Dispatchers.IO) { loadDeviceVideos(context) }
            loading = false
        }
    }

    fun saveFavorites() {
        preferences.edit()
            .putStringSet("favorite_video_ids", favorites.map { it.toString() }.toSet())
            .apply()
    }

    fun openVideo(video: VideoItem) {
        historyIds.remove(video.id)
        historyIds.add(0, video.id)
        while (historyIds.size > 50) historyIds.removeAt(historyIds.lastIndex)
        preferences.edit()
            .putString("history_video_ids", historyIds.joinToString(","))
            .apply()
        selectedVideo = video
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPermission = hasVideoPermission(context)
        if (hasPermission) {
            refreshVideos()
        } else {
            Toast.makeText(
                context,
                "Autorise l'accès aux vidéos pour afficher ta bibliothèque.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    LaunchedEffect(Unit) {
        hasPermission = hasVideoPermission(context)
        if (hasPermission) refreshVideos()
    }

    BackHandler(enabled = selectedVideo != null) {
        selectedVideo = null
    }

    if (selectedVideo != null) {
        VideoPlayerScreen(
            video = selectedVideo!!,
            onBack = { selectedVideo = null }
        )
        return
    }

    val sourceVideos = when (selectedTab) {
        2 -> videos.filter { favorites.contains(it.id) }
        3 -> historyIds.mapNotNull { id -> videos.find { it.id == id } }
        else -> videos
    }
    val filteredVideos = sourceVideos.filter { video ->
        video.title.contains(searchQuery, ignoreCase = true)
    }

    val tabs = listOf("Accueil", "Explorer", "Favoris", "Historique", "Bibliothèque")
    val icons = listOf(
        Icons.Default.Home,
        Icons.Default.Search,
        Icons.Default.Favorite,
        Icons.Default.History,
        Icons.Default.Folder
    )

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = {
                            selectedTab = index
                            if (index != 1) searchQuery = ""
                        },
                        icon = { Icon(icons[index], contentDescription = label) },
                        label = { Text(label, maxLines = 1) }
                    )
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Spacer(Modifier.height(16.dp))
                Text(
                    text = "NEXA PLAY",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    letterSpacing = 2.sp
                )
                Text(
                    text = when (selectedTab) {
                        0 -> "Vos vidéos,\nvotre univers."
                        1 -> "Explorer les vidéos"
                        2 -> "Vos favoris"
                        3 -> "Votre historique"
                        else -> "Votre bibliothèque"
                    },
                    fontSize = 28.sp,
                    lineHeight = 34.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (selectedTab == 1 || selectedTab == 2 || selectedTab == 3) {
                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = {
                            Text(
                                when (selectedTab) {
                                    2 -> "Rechercher dans les favoris"
                                    3 -> "Rechercher dans l'historique"
                                    else -> "Rechercher une vidéo"
                                }
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Search, contentDescription = null)
                        }
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = when (selectedTab) {
                                0 -> "Sur votre appareil"
                                1 -> "Résultats"
                                2 -> "Vidéos enregistrées"
                                3 -> "Vidéos regardées récemment"
                                else -> "Tous vos fichiers vidéo"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (hasPermission) {
                                when (selectedTab) {
                                    2 -> "${filteredVideos.size} favori(s)"
                                    3 -> "${filteredVideos.size} élément(s) dans l'historique"
                                    else -> "${videos.size} vidéo(s) détectée(s)"
                                }
                            } else {
                                "Accès à la bibliothèque non autorisé"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = { refreshVideos() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Actualiser")
                    }
                }
            }

            if (!hasPermission) {
                item {
                    EmptyStateCard(
                        title = "Accéder à vos vidéos",
                        subtitle = "Nexa Play a besoin de l'autorisation Android pour afficher les vidéos de votre téléphone."
                    )
                    Button(
                        onClick = { permissionLauncher.launch(requiredVideoPermissions()) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Autoriser l'accès")
                    }
                }
            } else if (loading) {
                item { Text("Chargement de la bibliothèque…") }
            } else if (filteredVideos.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = when {
                            selectedTab == 2 -> "Aucun favori pour le moment"
                            selectedTab == 3 -> "Aucune vidéo dans l'historique"
                            searchQuery.isNotBlank() -> "Aucun résultat"
                            else -> "Aucune vidéo trouvée"
                        },
                        subtitle = when {
                            videos.isEmpty() ->
                                "Ajoutez des vidéos sur votre téléphone, puis actualisez la bibliothèque."
                            selectedTab == 3 ->
                                "Les vidéos apparaîtront ici après leur première lecture."
                            else ->
                                "Essayez un autre mot-clé ou choisissez une autre section."
                        }
                    )
                }
            } else {
                items(filteredVideos, key = { it.id }) { video ->
                    VideoRow(
                        video = video,
                        isFavorite = favorites.contains(video.id),
                        onOpen = { openVideo(video) },
                        onFavorite = {
                            if (favorites.contains(video.id)) favorites.remove(video.id)
                            else favorites.add(video.id)
                            saveFavorites()
                        }
                    )
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun VideoRow(
    video: VideoItem,
    isFavorite: Boolean,
    onOpen: () -> Unit,
    onFavorite: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpen)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VideoThumbnail(video = video)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp)
            ) {
                Text(
                    text = video.title,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${formatDuration(video.durationMs)}  •  ${formatSize(video.sizeBytes)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onFavorite) {
                Icon(
                    imageVector = if (isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = if (isFavorite) "Retirer des favoris" else "Ajouter aux favoris",
                    tint = if (isFavorite) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun VideoThumbnail(video: VideoItem) {
    val context = LocalContext.current
    val thumbnail by produceState<Bitmap?>(initialValue = null, key1 = video.uri) {
        value = withContext(Dispatchers.IO) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    context.contentResolver.loadThumbnail(
                        video.uri,
                        Size(320, 180),
                        null
                    )
                } else {
                    @Suppress("DEPRECATION")
                    MediaStore.Video.Thumbnails.getThumbnail(
                        context.contentResolver,
                        video.id,
                        MediaStore.Video.Thumbnails.MINI_KIND,
                        null
                    )
                }
            } catch (_: Exception) {
                null
            }
        }
    }

    if (thumbnail != null) {
        Image(
            bitmap = thumbnail!!.asImageBitmap(),
            contentDescription = "Miniature de ${video.title}",
            modifier = Modifier.size(width = 96.dp, height = 64.dp),
            contentScale = ContentScale.Crop
        )
    } else {
        Surface(
            modifier = Modifier.size(width = 96.dp, height = 64.dp),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Default.PlayArrow,
                    contentDescription = "Lire",
                    modifier = Modifier.size(34.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
private fun VideoPlayerScreen(video: VideoItem, onBack: () -> Unit) {
    val context = LocalContext.current
    val activity = context as? Activity
    val originalOrientation = remember(activity) {
        activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }
    var isFullscreen by rememberSaveable { mutableStateOf(false) }
    val player = remember(video.uri) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(video.uri))
            prepare()
            playWhenReady = true
        }
    }

    LaunchedEffect(isFullscreen, activity) {
        if (isFullscreen) {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
            activity?.let {
                WindowInsetsControllerCompat(it.window, it.window.decorView)
                    .hide(WindowInsetsCompat.Type.systemBars())
            }
        } else {
            activity?.requestedOrientation = originalOrientation
            activity?.let {
                WindowInsetsControllerCompat(it.window, it.window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    DisposableEffect(player, activity) {
        onDispose {
            player.release()
            activity?.requestedOrientation = originalOrientation
            activity?.let {
                WindowInsetsControllerCompat(it.window, it.window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    if (isFullscreen) {
        Box(Modifier.fillMaxSize()) {
            AndroidView(
                factory = { viewContext ->
                    PlayerView(viewContext).apply {
                        this.player = player
                        useController = true
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            IconButton(
                onClick = { isFullscreen = false },
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
            ) {
                Icon(
                    Icons.Default.FullscreenExit,
                    contentDescription = "Quitter le plein écran",
                    tint = androidx.compose.ui.graphics.Color.White
                )
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Retour")
                }
                Text(
                    text = video.title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = { isFullscreen = true }) {
                    Icon(Icons.Default.Fullscreen, contentDescription = "Plein écran")
                }
            }
            Spacer(Modifier.height(12.dp))
            AndroidView(
                factory = { viewContext ->
                    PlayerView(viewContext).apply {
                        this.player = player
                        useController = true
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp)
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Lecture en cours",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = video.title,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EmptyStateCard(title: String, subtitle: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun hasVideoPermission(context: Context): Boolean {
    return when {
        Build.VERSION.SDK_INT >= 34 -> {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_MEDIA_VIDEO
            ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
                ) == PackageManager.PERMISSION_GRANTED
        }
        Build.VERSION.SDK_INT >= 33 -> ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_MEDIA_VIDEO
        ) == PackageManager.PERMISSION_GRANTED
        else -> ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
    }
}

private fun requiredVideoPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
    )
    Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_VIDEO)
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

private fun loadDeviceVideos(context: Context): List<VideoItem> {
    val resolver = context.contentResolver
    val collection = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    val projection = arrayOf(
        MediaStore.Video.Media._ID,
        MediaStore.Video.Media.DISPLAY_NAME,
        MediaStore.Video.Media.DURATION,
        MediaStore.Video.Media.SIZE
    )
    val result = mutableListOf<VideoItem>()
    var cursor: Cursor? = null

    try {
        cursor = resolver.query(
            collection,
            projection,
            null,
            null,
            "${MediaStore.Video.Media.DATE_ADDED} DESC"
        )
        cursor?.use {
            val idColumn = it.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameColumn = it.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val durationColumn = it.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val sizeColumn = it.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)

            while (it.moveToNext()) {
                val id = it.getLong(idColumn)
                val name = it.getString(nameColumn) ?: "Vidéo sans titre"
                val duration = it.getLong(durationColumn)
                val size = it.getLong(sizeColumn)
                result.add(
                    VideoItem(
                        id = id,
                        title = name,
                        durationMs = duration,
                        sizeBytes = size,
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

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.getDefault(), "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.getDefault(), "%d:%02d", minutes, seconds)
    }
}

private fun formatSize(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1024) {
        String.format(Locale.getDefault(), "%.1f Go", mb / 1024)
    } else {
        String.format(Locale.getDefault(), "%.1f Mo", mb)
    }
}
