package com.jesus.audioclean.ui.songs

import android.Manifest
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Tune
import com.jesus.audioclean.ui.components.AudioFxDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import com.jesus.audioclean.data.model.SortOrder
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.jesus.audioclean.data.model.FolderWithSongs
import com.jesus.audioclean.data.model.Song
import com.jesus.audioclean.data.model.countSongsByGenre
import com.jesus.audioclean.R
import com.jesus.audioclean.player.PlayerViewModel
import com.jesus.audioclean.ui.player.PlayerSheet
import com.jesus.audioclean.util.BluetoothHelper
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongsScreen(
    songsViewModel: SongsViewModel,
    playerViewModel: PlayerViewModel,
    modifier: Modifier = Modifier
) {
    val songsUiState by songsViewModel.uiState.collectAsState()
    val searchQuery by songsViewModel.searchQuery.collectAsState()
    val sortOrder by songsViewModel.sortOrder.collectAsState()
    var sortMenuExpanded by remember { mutableStateOf(false) }
    val playerState by playerViewModel.playerState.collectAsState()
    val allSongs = remember(songsUiState.songs) { songsUiState.songs.map { it.song } }
    val context = androidx.compose.ui.platform.LocalContext.current
    var moreMenuExpanded by remember { mutableStateOf(false) }
    var isBluetoothConnected by remember { mutableStateOf(false) }
    var showPlayerSheet by remember { mutableStateOf(false) }
    var showAudioFxDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var pendingDeleteSong by remember { mutableStateOf<Song?>(null) }
    var deleteConfirmationStep by remember { mutableStateOf(0) }
    var awaitingDeleteConsentSong by remember { mutableStateOf<Song?>(null) }
    var awaitingLegacyWriteSong by remember { mutableStateOf<Song?>(null) }

    fun showDeleteMessage(message: String) {
        coroutineScope.launch { snackbarHostState.showSnackbar(message) }
    }

    fun completeSongDeletion(song: Song) {
        playerViewModel.removeSongFromPlaylist(song.path)
        songsViewModel.onSongDeleted(song.path)
        showDeleteMessage("${song.displayTitle} se eliminó del dispositivo.")
    }

    fun songMediaUri(song: Song) = ContentUris.withAppendedId(
        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
        song.id
    )

    fun retryDeleteAfterConsent(song: Song) {
        try {
            val rows = context.contentResolver.delete(songMediaUri(song), null, null)
            if (rows > 0) completeSongDeletion(song)
            else showDeleteMessage("No se encontró el archivo. Actualiza la biblioteca.")
        } catch (exception: Exception) {
            showDeleteMessage("No se pudo eliminar la canción: ${exception.localizedMessage ?: "error de almacenamiento"}")
        }
    }

    fun tryDirectDeletion(song: Song): android.content.IntentSender? {
        try {
            val rows = context.contentResolver.delete(songMediaUri(song), null, null)
            if (rows > 0) completeSongDeletion(song)
            else showDeleteMessage("No se encontró el archivo. Actualiza la biblioteca.")
            return null
        } catch (exception: Exception) {
            if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q && exception.javaClass.name == "android.app.RecoverableSecurityException") {
                val intentSender = recoverableDeleteIntentSenderByReflection(exception)
                if (intentSender != null) return intentSender
            }
            showDeleteMessage("No se pudo eliminar la canción: ${exception.localizedMessage ?: "error de almacenamiento"}")
            return null
        }
    }

    val deleteConsentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val song = awaitingDeleteConsentSong
        awaitingDeleteConsentSong = null
        if (result.resultCode == Activity.RESULT_OK && song != null) {
            if (Build.VERSION.SDK_INT == Build.VERSION_CODES.Q) {
                retryDeleteAfterConsent(song)
            } else {
                completeSongDeletion(song)
            }
        } else if (song != null) {
            showDeleteMessage("No se eliminó ${song.displayTitle}.")
        }
    }
    val legacyWritePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val song = awaitingLegacyWriteSong
        awaitingLegacyWriteSong = null
        if (granted && song != null) {
            tryDirectDeletion(song)
        } else if (song != null) {
            showDeleteMessage("Se necesita permiso de almacenamiento para eliminar esta canción.")
        }
    }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            isBluetoothConnected = BluetoothHelper.isBluetoothAudioConnected(context)
        }
        BluetoothHelper.openBluetoothSettings(context)
    }
    var selectedTab by remember { mutableStateOf(0) }
    var selectedGenreName by remember { mutableStateOf<String?>(null) }
    var selectedFolder by remember { mutableStateOf<FolderWithSongs?>(null) }
    val selectTab: (Int) -> Unit = { tab ->
        selectedTab = tab
        selectedGenreName = null
        selectedFolder = null
    }

    var permissionDenied by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        permissionDenied = !isGranted
        if (isGranted) songsViewModel.refresh()
    }
    val multiplePermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val readPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        val readGranted = results[Manifest.permission.READ_MEDIA_AUDIO] == true ||
            results[Manifest.permission.READ_EXTERNAL_STORAGE] == true ||
            ContextCompat.checkSelfPermission(context, readPermission) == PackageManager.PERMISSION_GRANTED
        val readRequested = Manifest.permission.READ_MEDIA_AUDIO in results ||
            Manifest.permission.READ_EXTERNAL_STORAGE in results
        if (readRequested) permissionDenied = !readGranted
        // Antes solo se refrescaba si el permiso de lectura venía en `results`:
        // conceder audio y denegar notificaciones dejaba la biblioteca vacía.
        if (readGranted) songsViewModel.refresh()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && results[Manifest.permission.BLUETOOTH_CONNECT] == true) {
            isBluetoothConnected = BluetoothHelper.isBluetoothAudioConnected(context)
        }
    }

    // Comprueba Bluetooth al entrar y cuando cambia la conexión, sin
    // preguntar cada 3 segundos durante toda la sesión.
    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context?, intent: Intent?) {
                isBluetoothConnected = BluetoothHelper.isBluetoothAudioConnected(context)
            }
        }
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
        // Android 13+ exige indicar si el receptor es exportable o no.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            context.registerReceiver(receiver, filter)
        }
        onDispose { context.unregisterReceiver(receiver) }
    }

    // Renombrar título: un solo diálogo para todas las pestañas.
    var renamingSong by remember { mutableStateOf<com.jesus.audioclean.data.model.SongWithMetadata?>(null) }
    var titleDraft by remember { mutableStateOf("") }
    val onRenameSong: (com.jesus.audioclean.data.model.SongWithMetadata) -> Unit = { songWithMetadata ->
        renamingSong = songWithMetadata
        titleDraft = songWithMetadata.song.displayTitle
    }

    // Muestra una vez el error de reproducción y lo limpia.
    val playbackError = playerState?.playbackError
    LaunchedEffect(playbackError) {
        if (playbackError != null) {
            snackbarHostState.showSnackbar(playbackError)
            playerViewModel.clearPlaybackError()
        }
    }

    LaunchedEffect(Unit) {
        isBluetoothConnected = BluetoothHelper.isBluetoothAudioConnected(context)
    }

    LaunchedEffect(Unit) {
        val readPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        val hasRead = ContextCompat.checkSelfPermission(context, readPermission) == PackageManager.PERMISSION_GRANTED
        val hasNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        val hasBluetoothConnect = Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED

        when {
            hasRead && hasNotify -> {
                permissionDenied = false
                songsViewModel.refresh()
            }
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val perms = mutableSetOf<String>()
                if (!hasRead) perms.add(readPermission)
                if (!hasNotify) perms.add(Manifest.permission.POST_NOTIFICATIONS)
                if (!hasBluetoothConnect) perms.add(Manifest.permission.BLUETOOTH_CONNECT)
                if (perms.isNotEmpty()) {
                    multiplePermissionsLauncher.launch(perms.toTypedArray())
                } else {
                    permissionDenied = false
                    songsViewModel.refresh()
                }
            }
            else -> permissionLauncher.launch(readPermission)
        }
    }

    fun beginMediaDeletion(song: Song) {
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            awaitingLegacyWriteSong = song
            legacyWritePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val request = MediaStore.createDeleteRequest(context.contentResolver, listOf(songMediaUri(song)))
                awaitingDeleteConsentSong = song
                deleteConsentLauncher.launch(IntentSenderRequest.Builder(request.intentSender).build())
            } catch (exception: Exception) {
                showDeleteMessage("No se pudo solicitar permiso para eliminar la canción: ${exception.localizedMessage ?: "error de almacenamiento"}")
            }
        } else {
            val intentSender = tryDirectDeletion(song)
            if (intentSender != null) {
                awaitingDeleteConsentSong = song
                deleteConsentLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
            }
        }
    }

    val requestSongDeletion: (Song) -> Unit = { song ->
        pendingDeleteSong = song
        deleteConfirmationStep = 1
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                androidx.compose.foundation.Image(
                                    painter = painterResource(R.drawable.audio_clean_icon),
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(11.dp))
                                )
                                Column(Modifier.padding(start = 10.dp)) {
                                    Text("AudioClean", style = MaterialTheme.typography.titleLarge)
                                    Text(
                                        text = "${songsUiState.songs.size} pistas en tu biblioteca",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                        actionIconContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    actions = {
                        IconButton(onClick = { showAudioFxDialog = true }) {
                            Icon(
                                Icons.Default.Tune,
                                contentDescription = "Potenciador de Audio y Ecualizador",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { playerViewModel.playShuffled(allSongs) },
                            enabled = allSongs.isNotEmpty()
                        ) {
                            Icon(Icons.Default.Shuffle, contentDescription = "Reproducir biblioteca en aleatorio")
                        }
                        Box {
                            IconButton(onClick = { moreMenuExpanded = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Más opciones")
                            }
                            DropdownMenu(
                                expanded = moreMenuExpanded,
                                onDismissRequest = { moreMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Potenciador de Audio / FX") },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Default.Tune,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    },
                                    onClick = {
                                        moreMenuExpanded = false
                                        showAudioFxDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (isBluetoothConnected) "Bluetooth conectado" else "Dispositivos Bluetooth") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (isBluetoothConnected) Icons.Default.BluetoothConnected else Icons.Default.Bluetooth,
                                            contentDescription = null,
                                            tint = if (isBluetoothConnected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    onClick = {
                                        moreMenuExpanded = false
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                                        } else {
                                            BluetoothHelper.openBluetoothSettings(context)
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Actualizar biblioteca") },
                                    leadingIcon = { Icon(Icons.Default.Refresh, contentDescription = null) },
                                    onClick = {
                                        songsViewModel.refresh()
                                        moreMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { songsViewModel.setSearchQuery(it) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    shape = RoundedCornerShape(18.dp),
                    placeholder = { Text("Buscar canciones, artistas o álbumes") },
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { songsViewModel.setSearchQuery("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Borrar búsqueda")
                            }
                        }
                    },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.16f),
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.82f),
                        cursorColor = MaterialTheme.colorScheme.primary,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                    )
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(androidx.compose.foundation.rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("Pistas", "Géneros", "Carpetas", "Favoritos", "Más escuchadas")
                        .forEachIndexed { index, label ->
                            FilterChip(
                                selected = selectedTab == index,
                                onClick = { selectTab(index) },
                                label = { Text(label) },
                                shape = RoundedCornerShape(14.dp)
                            )
                        }
                }
                // Selector de orden: ordena la biblioteca (Pistas, Favoritos
                // y dentro de cada género/carpeta). La pestaña "Más
                // escuchadas" siempre clasifica por reproducciones.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Ordenar por:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Box {
                        TextButton(onClick = { sortMenuExpanded = true }) {
                            Icon(
                                Icons.Default.Sort,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.size(4.dp))
                            Text(sortOrder.label)
                        }
                        DropdownMenu(
                            expanded = sortMenuExpanded,
                            onDismissRequest = { sortMenuExpanded = false }
                        ) {
                            SortOrder.entries.forEach { order ->
                                DropdownMenuItem(
                                    text = { Text(order.label) },
                                    leadingIcon = if (order == sortOrder) {
                                        {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        songsViewModel.setSortOrder(order)
                                        sortMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                songsUiState.isLoading && songsUiState.songs.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                permissionDenied -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "Se necesita permiso para acceder a tu música.",
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                            Button(onClick = {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts("package", context.packageName, null)
                                }
                                context.startActivity(intent)
                            }) { Text("Abrir Ajustes") }
                            TextButton(onClick = {
                                permissionDenied = false
                                songsViewModel.refresh()
                            }) { Text("Reintentar") }
                        }
                    }
                }
                songsUiState.error != null -> {
                    val errorText = songsUiState.error
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = errorText ?: "Error al cargar canciones",
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                            Button(onClick = { songsViewModel.refresh() }) { Text("Reintentar") }
                        }
                    }
                }
                else -> {
                    val currentPath = playerState?.currentSong?.path
                    val isPlaying = playerState?.isPlaying == true

                    Box(modifier = Modifier.weight(1f)) {
                        AnimatedContent(
                            targetState = selectedTab,
                            transitionSpec = {
                                fadeIn(animationSpec = tween(300)) togetherWith
                                        fadeOut(animationSpec = tween(200))
                            },
                            label = "tabTransition"
                        ) { tab ->
                            when (tab) {
                                0 -> PistasContent(
                                    filteredSongs = songsUiState.filteredSongs,
                                    songsViewModel = songsViewModel,
                                    playerViewModel = playerViewModel,
                                    onDeleteSong = requestSongDeletion,
                                    onRenameSong = onRenameSong,
                                    onRefresh = if (songsUiState.songs.isEmpty()) ({ songsViewModel.refresh() }) else null,
                                    currentPath = currentPath,
                                    isPlaying = isPlaying,
                                    emptyTitle = when {
                                        searchQuery.isNotBlank() -> "Sin resultados"
                                        songsUiState.songs.isEmpty() -> "Tu biblioteca está vacía"
                                        else -> "No se encontraron pistas"
                                    },
                                    emptySubtitle = when {
                                        searchQuery.isNotBlank() -> "Prueba con otro título, artista o álbum."
                                        songsUiState.songs.isEmpty() -> "Busca música guardada en este dispositivo."
                                        else -> "Actualiza la biblioteca para volver a escanear tus archivos."
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                                1 -> GenresContent(
                                    songsViewModel = songsViewModel,
                                    songs = songsUiState.songs,
                                    searchQuery = searchQuery,
                                    selectedGenreName = selectedGenreName,
                                    onSelectGenre = { selectedGenreName = it },
                                    onBack = { selectedGenreName = null },
                                    onSaveGenre = songsViewModel::updateSongGenre,
                                    onDeleteSong = requestSongDeletion,
                                    onRenameSong = onRenameSong,
                                    currentPath = currentPath,
                                    isPlaying = isPlaying,
                                    playerViewModel = playerViewModel,
                                    modifier = Modifier.fillMaxSize()
                                )
                                2 -> FoldersContent(
                                    folders = songsUiState.folders,
                                    searchQuery = searchQuery,
                                    selectedFolder = selectedFolder,
                                    onSelectFolder = { selectedFolder = it },
                                    onBack = { selectedFolder = null },
                                    songsViewModel = songsViewModel,
                                    playerViewModel = playerViewModel,
                                    onDeleteSong = requestSongDeletion,
                                    onRenameSong = onRenameSong,
                                    currentPath = currentPath,
                                    isPlaying = isPlaying,
                                    modifier = Modifier.fillMaxSize()
                                )
                                3 -> PistasContent(
                                    filteredSongs = songsUiState.filteredSongs.filter { it.isFavorite },
                                    songsViewModel = songsViewModel,
                                    playerViewModel = playerViewModel,
                                    onDeleteSong = requestSongDeletion,
                                    onRenameSong = onRenameSong,
                                    onRefresh = null,
                                    currentPath = currentPath,
                                    isPlaying = isPlaying,
                                    emptyTitle = if (searchQuery.isNotBlank()) "Sin resultados" else "Aún no tienes favoritos",
                                    emptySubtitle = if (searchQuery.isNotBlank()) {
                                        "Prueba con otro título, artista o álbum."
                                    } else {
                                        "Marca una canción con el corazón para encontrarla aquí."
                                    },
                                    modifier = Modifier.fillMaxSize()
                                )
                                4 -> MostPlayedContent(
                                    songs = songsUiState.songs,
                                    searchQuery = searchQuery,
                                    songsViewModel = songsViewModel,
                                    playerViewModel = playerViewModel,
                                    onDeleteSong = requestSongDeletion,
                                    onRenameSong = onRenameSong,
                                    currentPath = currentPath,
                                    isPlaying = isPlaying,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }
                    }
                }
            }

            MiniPlayer(
                playerState = playerState,
                onPlayPause = { playerViewModel.togglePlayPause() },
                onNext = { playerViewModel.playNext() },
                onSeek = { playerViewModel.seekTo(it) },
                onExpand = { showPlayerSheet = true }
            )
        }
    }

    val currentSongMetadata = playerState?.currentSong?.path?.let { path ->
        songsUiState.songs.firstOrNull { it.song.path == path }
    }
    val currentPlayerState = playerState
    if (showPlayerSheet && currentPlayerState?.currentSong != null) {
        PlayerSheet(
            playerState = currentPlayerState,
            isFavorite = currentSongMetadata?.isFavorite == true,
            onDismiss = { showPlayerSheet = false },
            onFavoriteClick = { currentPlayerState.currentSong?.path?.let(songsViewModel::toggleFavorite) },
            onPlayPause = { playerViewModel.togglePlayPause() },
            onPrevious = { playerViewModel.playPrevious() },
            onNext = { playerViewModel.playNext() },
            onSeek = { playerViewModel.seekTo(it) },
            onShuffleClick = { playerViewModel.setShuffleMode(!currentPlayerState.shuffleMode) },
            onRepeatClick = { playerViewModel.cycleRepeatMode() },
            onAudioFxClick = { showAudioFxDialog = true }
        )
    }
    renamingSong?.let { songToRename ->
        AlertDialog(
            onDismissRequest = { renamingSong = null },
            title = { Text("Renombrar título") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Solo cambia el título dentro de AudioClean. El archivo del dispositivo no se modifica.")
                    OutlinedTextField(
                        value = titleDraft,
                        onValueChange = { titleDraft = it },
                        label = { Text("Título") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    songsViewModel.updateSongTitle(songToRename.song.path, titleDraft)
                    renamingSong = null
                }) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = {
                    // Vacío = restablecer el título original del archivo.
                    songsViewModel.updateSongTitle(songToRename.song.path, "")
                    renamingSong = null
                }) { Text("Restablecer") }
            }
        )
    }
    if (showAudioFxDialog) {
        AudioFxDialog(
            playerViewModel = playerViewModel,
            onDismiss = { showAudioFxDialog = false }
        )
    }
    pendingDeleteSong?.let { song ->
        when (deleteConfirmationStep) {
            1 -> AlertDialog(
                onDismissRequest = {
                    pendingDeleteSong = null
                    deleteConfirmationStep = 0
                },
                title = { Text("¿Eliminar canción?") },
                text = {
                    Text("${song.displayTitle} se quitará del dispositivo y no se podrá reproducir desde AudioClean.")
                },
                confirmButton = {
                    TextButton(onClick = { deleteConfirmationStep = 2 }) { Text("Continuar") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        pendingDeleteSong = null
                        deleteConfirmationStep = 0
                    }) { Text("Cancelar") }
                }
            )
            2 -> AlertDialog(
                onDismissRequest = {
                    pendingDeleteSong = null
                    deleteConfirmationStep = 0
                },
                title = { Text("Confirma la eliminación") },
                text = {
                    Text("Esta acción borrará el archivo de música del dispositivo. ¿Quieres eliminar ${song.displayTitle} definitivamente?")
                },
                confirmButton = {
                    TextButton(onClick = {
                        val confirmedSong = song
                        pendingDeleteSong = null
                        deleteConfirmationStep = 0
                        beginMediaDeletion(confirmedSong)
                    }) { Text("Eliminar canción", color = MaterialTheme.colorScheme.error) }
                },
                dismissButton = {
                    TextButton(onClick = {
                        pendingDeleteSong = null
                        deleteConfirmationStep = 0
                    }) { Text("Cancelar") }
                }
            )
        }
    }
}

@Composable
private fun PistasContent(
    filteredSongs: List<com.jesus.audioclean.data.model.SongWithMetadata>,
    songsViewModel: SongsViewModel,
    playerViewModel: PlayerViewModel,
    onDeleteSong: (Song) -> Unit,
    onRenameSong: (com.jesus.audioclean.data.model.SongWithMetadata) -> Unit,
    onRefresh: (() -> Unit)?,
    emptyTitle: String,
    emptySubtitle: String,
    currentPath: String? = null,
    isPlaying: Boolean = false,
    modifier: Modifier = Modifier
) {
    // La cola es la lista visible (filtrada/búsqueda/favoritos), no toda la biblioteca.
    val visibleSongs = filteredSongs.map { it.song }
    if (filteredSongs.isEmpty()) {
        EmptyLibraryState(
            title = emptyTitle,
            subtitle = emptySubtitle,
            onRefresh = onRefresh,
            modifier = modifier
        )
    } else {
        LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(
                items = filteredSongs,
                key = { it.song.path }
            ) { songWithMetadata ->
                val isCurrent = songWithMetadata.song.path == currentPath
                SongItem(
                    songWithMetadata = songWithMetadata,
                    onClick = {
                        playerViewModel.play(songWithMetadata.song, visibleSongs)
                    },
                    onFavoriteClick = { songsViewModel.toggleFavorite(songWithMetadata) },
                    onTitleEditClick = { onRenameSong(songWithMetadata) },
                    onDeleteClick = { onDeleteSong(songWithMetadata.song) },
                    isCurrentSong = isCurrent,
                    isPlaying = isCurrent && isPlaying
                )
            }
        }
    }
}

@Composable
private fun EmptyLibraryState(
    title: String,
    subtitle: String,
    onRefresh: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                modifier = Modifier.size(76.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.MusicNote,
                        contentDescription = null,
                        modifier = Modifier.size(34.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            onRefresh?.let { refresh ->
                Button(onClick = refresh) {
                    Icon(Icons.Default.Refresh, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text("Actualizar biblioteca")
                }
            }
        }
    }
}

@Composable
private fun MostPlayedContent(
    songs: List<com.jesus.audioclean.data.model.SongWithMetadata>,
    searchQuery: String,
    songsViewModel: SongsViewModel,
    playerViewModel: PlayerViewModel,
    onDeleteSong: (Song) -> Unit,
    onRenameSong: (com.jesus.audioclean.data.model.SongWithMetadata) -> Unit,
    currentPath: String? = null,
    isPlaying: Boolean = false,
    modifier: Modifier = Modifier
) {
    val rankedSongs = remember(songs) {
        songs.asSequence()
            .filter { it.playCount > 0 }
            .sortedWith(compareByDescending<com.jesus.audioclean.data.model.SongWithMetadata> { it.playCount }
                .thenBy { it.song.displayTitle.lowercase(Locale.ROOT) })
            .toList()
    }
    val query = searchQuery.trim().lowercase(Locale.ROOT)
    val visibleSongs = remember(rankedSongs, query) {
            rankedSongs.filter {
                query.isBlank() || it.song.displayTitle.lowercase(Locale.ROOT).contains(query) ||
                it.song.displayArtist.lowercase(Locale.ROOT).contains(query) ||
                it.song.displayAlbum.lowercase(Locale.ROOT).contains(query) ||
                it.song.displayGenre.lowercase(Locale.ROOT).contains(query)
        }
    }
    val rankByPath = remember(rankedSongs) {
        rankedSongs.mapIndexed { index, song -> song.song.path to index + 1 }.toMap()
    }

    if (visibleSongs.isEmpty()) {
        EmptyLibraryState(
            title = if (query.isNotBlank()) "Sin resultados" else "Aún no hay más escuchadas",
            subtitle = if (query.isNotBlank()) {
                "Prueba con otro título, artista o álbum."
            } else {
                "Las canciones aparecerán aquí conforme las reproduzcas."
            },
            onRefresh = null,
            modifier = modifier
        )
    } else {
        LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(visibleSongs, key = { it.song.path }) { songWithMetadata ->
                val isCurrent = songWithMetadata.song.path == currentPath
                SongItem(
                    songWithMetadata = songWithMetadata,
                    onClick = { playerViewModel.play(songWithMetadata.song, visibleSongs.map { it.song }) },
                    onFavoriteClick = { songsViewModel.toggleFavorite(songWithMetadata) },
                    onTitleEditClick = { onRenameSong(songWithMetadata) },
                    showPlayCount = true,
                    rank = rankByPath[songWithMetadata.song.path],
                    onDeleteClick = { onDeleteSong(songWithMetadata.song) },
                    isCurrentSong = isCurrent,
                    isPlaying = isCurrent && isPlaying
                )
            }
        }
    }
}

@Composable
private fun GenresContent(
    songsViewModel: SongsViewModel,
    songs: List<com.jesus.audioclean.data.model.SongWithMetadata>,
    searchQuery: String,
    selectedGenreName: String?,
    onSelectGenre: (String?) -> Unit,
    onBack: () -> Unit,
    onSaveGenre: (String, String) -> Unit,
    onDeleteSong: (Song) -> Unit,
    onRenameSong: (com.jesus.audioclean.data.model.SongWithMetadata) -> Unit,
    playerViewModel: PlayerViewModel,
    currentPath: String? = null,
    isPlaying: Boolean = false,
    modifier: Modifier = Modifier
) {
    val query = searchQuery.trim().lowercase(Locale.ROOT)
    fun matchesQuery(song: com.jesus.audioclean.data.model.SongWithMetadata): Boolean {
        if (query.isBlank()) return true
        return song.song.displayTitle.lowercase(Locale.ROOT).contains(query) ||
            song.song.displayArtist.lowercase(Locale.ROOT).contains(query) ||
            song.song.displayAlbum.lowercase(Locale.ROOT).contains(query) ||
            song.song.displayGenre.lowercase(Locale.ROOT).contains(query)
    }
    val visibleSongs = remember(songs, query) { songs.filter(::matchesQuery) }
    val genres = remember(visibleSongs) {
        countSongsByGenre(visibleSongs.map { it.song })
    }
    val genreSongs = remember(visibleSongs, selectedGenreName) {
        visibleSongs.filter { it.song.displayGenre.trim().equals(selectedGenreName?.trim(), ignoreCase = true) }
    }
    var editingSong by remember { mutableStateOf<com.jesus.audioclean.data.model.SongWithMetadata?>(null) }
    var genreDraft by remember { mutableStateOf("") }

    if (selectedGenreName != null) {
        Column(modifier = modifier) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                }
                Column {
                    Text(selectedGenreName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "${genreSongs.size} ${if (genreSongs.size == 1) "canción" else "canciones"}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Button(
                onClick = { playerViewModel.playShuffled(genreSongs.map { it.song }) },
                enabled = genreSongs.isNotEmpty(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.Shuffle, contentDescription = null)
                Spacer(Modifier.size(8.dp))
                Text("Escuchar aleatorio")
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                items(genreSongs, key = { it.song.path }) { swm ->
                    val isCurrent = swm.song.path == currentPath
                    SongItem(
                        songWithMetadata = swm,
                        onClick = {
                            playerViewModel.play(swm.song, genreSongs.map { it.song })
                        },
                        onFavoriteClick = { songsViewModel.toggleFavorite(swm) },
                        onTitleEditClick = { onRenameSong(swm) },
                        onGenreEditClick = {
                            editingSong = swm
                            genreDraft = swm.song.genre
                        },
                        onDeleteClick = { onDeleteSong(swm.song) },
                        isCurrentSong = isCurrent,
                        isPlaying = isCurrent && isPlaying
                    )
                }
            }
        }
    } else {
        LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {
            items(genres, key = { it.name.lowercase() }) { genre ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectGenre(genre.name) }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.padding(start = 16.dp)) {
                        Text(genre.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${genre.songCount} ${if (genre.songCount == 1) "canción" else "canciones"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    editingSong?.let { songToEdit ->
        AlertDialog(
            onDismissRequest = { editingSong = null },
            title = { Text("Cambiar género") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(songToEdit.song.displayTitle)
                    OutlinedTextField(
                        value = genreDraft,
                        onValueChange = { genreDraft = it },
                        label = { Text("Género") },
                        placeholder = { Text("Por ejemplo, Pop") },
                        singleLine = true
                    )
                    if (genres.isNotEmpty()) {
                        Text("Géneros de tu biblioteca", style = MaterialTheme.typography.labelMedium)
                        Row(
                            modifier = Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            genres.take(12).forEach { genre ->
                                FilterChip(
                                    selected = genreDraft.trim().equals(genre.name, ignoreCase = true),
                                    onClick = { genreDraft = genre.name },
                                    label = { Text(genre.name) }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onSaveGenre(songToEdit.song.path, genreDraft.trim())
                    editingSong = null
                }) { Text("Guardar") }
            },
            dismissButton = {
                TextButton(onClick = {
                    onSaveGenre(songToEdit.song.path, "")
                    editingSong = null
                }) { Text("Sin género") }
            }
        )
    }
}

@Composable
private fun FoldersContent(
    folders: List<FolderWithSongs>,
    searchQuery: String,
    selectedFolder: FolderWithSongs?,
    onSelectFolder: (FolderWithSongs?) -> Unit,
    onBack: () -> Unit,
    songsViewModel: SongsViewModel,
    playerViewModel: PlayerViewModel,
    onDeleteSong: (Song) -> Unit,
    onRenameSong: (com.jesus.audioclean.data.model.SongWithMetadata) -> Unit,
    currentPath: String? = null,
    isPlaying: Boolean = false,
    modifier: Modifier = Modifier
) {
    val query = searchQuery.trim().lowercase(Locale.ROOT)
    fun matchesQuery(song: com.jesus.audioclean.data.model.SongWithMetadata): Boolean {
        if (query.isBlank()) return true
        return song.song.displayTitle.lowercase(Locale.ROOT).contains(query) ||
            song.song.displayArtist.lowercase(Locale.ROOT).contains(query) ||
            song.song.displayAlbum.lowercase(Locale.ROOT).contains(query) ||
            song.song.displayGenre.lowercase(Locale.ROOT).contains(query)
    }
    val visibleFolders = remember(folders, query) {
        if (query.isBlank()) folders
        else folders.map { folder -> folder.copy(songs = folder.songs.filter(::matchesQuery)) }
            .filter { it.songs.isNotEmpty() }
    }
    val visibleSelectedSongs = remember(selectedFolder, query) {
        selectedFolder?.songs?.filter(::matchesQuery) ?: emptyList()
    }
    if (selectedFolder != null) {
        Column(modifier = modifier) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                }
                Text(
                    text = selectedFolder.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            val allSongs = visibleSelectedSongs.map { it.song }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 80.dp)
            ) {
                items(visibleSelectedSongs, key = { it.song.path }) { swm ->
                    val isCurrent = swm.song.path == currentPath
                    SongItem(
                        songWithMetadata = swm,
                        onClick = {
                            playerViewModel.play(swm.song, allSongs)
                        },
                        onFavoriteClick = { songsViewModel.toggleFavorite(swm) },
                        onTitleEditClick = { onRenameSong(swm) },
                        onDeleteClick = { onDeleteSong(swm.song) },
                        isCurrentSong = isCurrent,
                        isPlaying = isCurrent && isPlaying
                    )
                }
            }
        }
    } else {
        LazyColumn(
            modifier = modifier,
            contentPadding = PaddingValues(bottom = 80.dp)
        ) {
            items(visibleFolders, key = { it.folderPath }) { folder ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectFolder(folder) }
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Folder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.padding(start = 16.dp)) {
                        Text(
                            text = folder.displayName,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "${folder.songs.size} pistas",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.Q)
private fun recoverableDeleteIntentSenderByReflection(exception: Exception): android.content.IntentSender? = try {
    val userAction = exception.javaClass.getMethod("getUserAction").invoke(exception)
    val actionIntent = userAction.javaClass.getMethod("getActionIntent").invoke(userAction) as android.app.PendingIntent
    actionIntent.intentSender
} catch (_: Exception) {
    null
}
