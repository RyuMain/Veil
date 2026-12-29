package com.example.veil.domain.model

/** What the main browser is currently showing. */
sealed interface LibraryFilter {
    data object All : LibraryFilter
    data object Favorites : LibraryFilter
    data object Recent : LibraryFilter
    data class Platform(val id: String) : LibraryFilter
    data class Collection(val id: Long) : LibraryFilter
    data class Genre(val name: String) : LibraryFilter
}
