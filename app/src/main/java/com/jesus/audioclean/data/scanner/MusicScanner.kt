package com.jesus.audioclean.data.scanner

import android.content.Context
import android.os.Build
import android.provider.MediaStore
import com.jesus.audioclean.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Escanea el almacenamiento del dispositivo en busca de archivos de audio.
 * Incluye género (vía MediaStore.Audio.Genres) y ruta de carpeta.
 */
class MusicScanner(
    private val context: Context
) {
    companion object {
        private val SUPPORTED_EXTENSIONS = setOf("mp3", "wav", "ogg", "m4a", "flac")
    }

    /**
     * Escanea y devuelve todas las canciones compatibles.
     */
    suspend fun scanSongs(): List<Song> = withContext(Dispatchers.IO) {
        val songs = mutableListOf<Song>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATA
        ).let { base ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                base + MediaStore.Audio.Media.RELATIVE_PATH
            } else base
        }

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        context.contentResolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            null,
            sortOrder
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durationColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val dataColumn = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
            val relativePathColumn = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.RELATIVE_PATH)
            } else -1

            while (cursor.moveToNext()) {
                val path = cursor.getString(dataColumn) ?: continue
                if (!isSupportedFormat(path)) continue

                val id = cursor.getLong(idColumn)
                val title = cursor.getString(titleColumn) ?: File(path).nameWithoutExtension
                val artist = cursor.getString(artistColumn) ?: ""
                val album = cursor.getString(albumColumn) ?: ""
                val duration = cursor.getLong(durationColumn).coerceAtLeast(0L)
                val folderPath = if (relativePathColumn >= 0) {
                    cursor.getString(relativePathColumn)?.trimEnd('/') ?: File(path).parent ?: ""
                } else {
                    File(path).parent ?: ""
                }

                songs.add(
                    Song(
                        id = id,
                        path = path,
                        title = title,
                        artist = artist,
                        album = album,
                        duration = duration,
                        genre = "", // Se rellena después con loadGenresForSongs
                        folderPath = folderPath
                    )
                )
            }
        }

        loadGenresForSongs(songs)
        songs
    }

    /**
     * Rellena el género de cada canción consultando MediaStore.Audio.Genres.
     */
    private fun loadGenresForSongs(songs: MutableList<Song>) {
        val idToIndex = songs.mapIndexed { index, song -> song.id to index }.toMap()
        val genreByAudioId = mutableMapOf<Long, String>()
        try {
            context.contentResolver.query(
                MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Audio.Genres._ID, MediaStore.Audio.Genres.NAME),
                null, null, null
            )?.use { genreCursor ->
                val genreIdCol = genreCursor.getColumnIndexOrThrow(MediaStore.Audio.Genres._ID)
                val genreNameCol = genreCursor.getColumnIndexOrThrow(MediaStore.Audio.Genres.NAME)
                while (genreCursor.moveToNext()) {
                    val genreId = genreCursor.getLong(genreIdCol)
                    val genreName = genreCursor.getString(genreNameCol) ?: ""
                    val membersUri = MediaStore.Audio.Genres.Members.getContentUri("external", genreId)
                    context.contentResolver.query(
                        membersUri,
                        arrayOf(MediaStore.Audio.Media._ID),
                        null, null, null
                    )?.use { memberCursor ->
                        val audioIdCol = memberCursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                        while (memberCursor.moveToNext()) {
                            val audioId = memberCursor.getLong(audioIdCol)
                            if (!genreByAudioId.containsKey(audioId)) {
                                genreByAudioId[audioId] = genreName
                            }
                        }
                    }
                }
            }
        } catch (_: Exception) { /* Genres no disponibles en todos los dispositivos */ }
        for (i in songs.indices) {
            val genre = genreByAudioId[songs[i].id] ?: ""
            if (genre.isNotEmpty()) {
                songs[i] = songs[i].copy(genre = genre)
            }
        }
    }

    private fun isSupportedFormat(path: String): Boolean {
        val ext = path.substringAfterLast('.', "").lowercase()
        return ext in SUPPORTED_EXTENSIONS
    }
}
