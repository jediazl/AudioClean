package com.jesus.audioclean.data.model

/**
 * Orden de clasificación de la lista de canciones.
 * Solo criterios con datos reales: título, artista y álbum vienen de
 * MediaStore, la fecha de agregado también, y las reproducciones del
 * contador local. Cada criterio desempata por título (A-Z).
 */
enum class SortOrder(val label: String) {
    /** Orden alfabético por título, de A a Z */
    TITLE_ASC("Título (A-Z)"),

    /** Orden alfabético por título, de Z a A */
    TITLE_DESC("Título (Z-A)"),

    /** Orden alfabético por artista, de A a Z */
    ARTIST_ASC("Artista (A-Z)"),

    /** Orden alfabético por álbum, de A a Z */
    ALBUM_ASC("Álbum (A-Z)"),

    /** De la agregada más recientemente a la más antigua */
    DATE_ADDED_DESC("Agregadas recientemente"),

    /** De más reproducida a menos reproducida */
    PLAY_COUNT_DESC("Más escuchadas");

    companion object {
        /** Lee el nombre guardado; cualquier valor desconocido vuelve al orden por defecto. */
        fun fromNameOrDefault(name: String?): SortOrder =
            entries.firstOrNull { it.name == name } ?: TITLE_ASC
    }
}
