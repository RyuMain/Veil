package com.example.veil.ui.detail

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.veil.data.db.CollectionWithCount
import com.example.veil.data.db.GameEntity
import com.example.veil.data.db.PlatformEntity
import com.example.veil.data.launch.LaunchResult
import com.example.veil.data.repo.ResolvedPlayer
import com.example.veil.data.work.WorkScheduler
import com.example.veil.di.AppContainer
import com.example.veil.domain.model.ArtType
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DetailState(
    val game: GameEntity? = null,
    val platform: PlatformEntity? = null,
    val players: List<ResolvedPlayer> = emptyList(),
    val effectivePlayerName: String? = null,
    val collections: List<CollectionWithCount> = emptyList(),
    val memberOf: Set<Long> = emptySet(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class GameDetailViewModel(private val c: AppContainer, private val gameId: Long) : ViewModel() {
    private val players = MutableStateFlow<List<ResolvedPlayer>>(emptyList())
    private val effective = MutableStateFlow<String?>(null)
    private val events = Channel<String>(Channel.BUFFERED)
    val messages = events.receiveAsFlow()

    private val game = c.libraryRepository.observeGame(gameId)
    private val platform = game.flatMapLatest { g -> g?.let { c.platformRepository.observe(it.platformId) } ?: flowOf(null) }

    val state: StateFlow<DetailState> = combine(
        game, platform, combine(players, effective) { a, b -> a to b },
        c.libraryRepository.collections, c.libraryRepository.collectionsForGame(gameId),
    ) { g, p, pl, cols, member ->
        DetailState(g, p, pl.first, pl.second, cols, member.toSet())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailState())

    init {
        viewModelScope.launch {
            val g = c.libraryRepository.game(gameId) ?: return@launch
            val p = c.platformRepository.get(g.platformId) ?: return@launch
            players.value = c.playerRepository.resolvedFor(p.catalogId)
            effective.value = c.launcher.resolvePlayer(g, p)?.player?.name
        }
    }

    fun play() = viewModelScope.launch {
        val g = state.value.game ?: return@launch
        val p = state.value.platform ?: return@launch
        val r = c.launcher.launch(g, p)
        if (r is LaunchResult.Failure) events.send(r.message)
    }

    fun toggleFavorite() = viewModelScope.launch { c.libraryRepository.toggleFavorite(gameId) }
    fun setHidden(hidden: Boolean) = viewModelScope.launch { c.libraryRepository.setHidden(gameId, hidden) }
    fun rename(title: String) = viewModelScope.launch { if (title.isNotBlank()) c.libraryRepository.rename(gameId, title) }

    fun setPlayer(playerId: String?) = viewModelScope.launch {
        c.libraryRepository.setPlayerOverride(gameId, playerId)
        val g = c.libraryRepository.game(gameId) ?: return@launch
        val p = c.platformRepository.get(g.platformId) ?: return@launch
        effective.value = c.launcher.resolvePlayer(g, p)?.player?.name
    }

    fun setArt(type: ArtType, uri: Uri) = viewModelScope.launch { c.libraryRepository.setArt(gameId, type, uri) }
    fun clearArt(type: ArtType) = viewModelScope.launch { c.libraryRepository.clearArt(gameId, type) }

    fun rescrape() {
        WorkScheduler.scrape(c.appContext, gameIds = listOf(gameId), onlyMissing = false, overwrite = true)
        viewModelScope.launch { events.send("Re-scraping in the background…") }
    }

    fun toggleCollection(id: Long, add: Boolean) = viewModelScope.launch { c.libraryRepository.setInCollection(id, gameId, add) }
    fun createCollectionAndAdd(name: String) = viewModelScope.launch {
        if (name.isBlank()) return@launch
        val id = c.libraryRepository.createCollection(name)
        c.libraryRepository.setInCollection(id, gameId, true)
    }

    fun updateMetadata(
        title: String, description: String, genre: String, year: String,
        developer: String, publisher: String, players: String,
    ) = viewModelScope.launch {
        c.libraryRepository.updateMetadata(
            gameId, title, description, genre, year.trim().toIntOrNull(), developer, publisher, players,
        )
        events.send("Game info saved")
    }

    fun changeFile(uri: Uri) = viewModelScope.launch {
        if (c.libraryRepository.changeFile(gameId, uri)) events.send("File updated")
        else events.send("That file is already used by another game in your library")
    }

    fun remove(onDone: () -> Unit) = viewModelScope.launch {
        c.libraryRepository.delete(gameId)
        onDone()
    }
}
