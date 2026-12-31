package com.example.veil.ui.onboarding

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.veil.data.repo.ResolvedPlayer
import com.example.veil.data.work.WorkScheduler
import com.example.veil.di.AppContainer
import com.example.veil.domain.model.PlatformDefinition
import com.example.veil.domain.model.ThemeId
import com.example.veil.domain.usecase.FolderMatch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class OnboardingStep { WELCOME, EMULATORS, SYSTEMS, FOLDERS, THEME }

data class OnboardingState(
    val step: OnboardingStep = OnboardingStep.WELCOME,
    val detected: List<ResolvedPlayer> = emptyList(),
    val catalog: List<PlatformDefinition> = emptyList(),
    /** Platforms that have at least one installed emulator. */
    val suggested: Set<String> = emptySet(),
    val selected: Set<String> = emptySet(),
    val search: String = "",
    val rootMatches: List<FolderMatch> = emptyList(),
    /** Scanned folders the user unchecked: they are not imported (keyed by folder URI). */
    val skippedFolders: Set<String> = emptySet(),
    val analyzing: Boolean = false,
    val theme: ThemeId = ThemeId.DARK,
    val finishing: Boolean = false,
)

class OnboardingViewModel(private val c: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(OnboardingState())
    val state: StateFlow<OnboardingState> = _state

    init {
        viewModelScope.launch {
            val catalog = c.catalog.platforms()
            val detected = c.playerRepository.detectInstalled()
            val suggested = catalog.filter { p -> detected.any { it.definition.supports(p.id) && "*" !in it.definition.platforms } }
                .map { it.id }.toSet()
            _state.update {
                it.copy(catalog = catalog, detected = detected, suggested = suggested, selected = suggested,
                    theme = c.settingsRepository.current().theme)
            }
        }
    }

    fun next() = _state.update { s -> s.copy(step = OnboardingStep.entries.getOrElse(s.step.ordinal + 1) { s.step }) }
    fun back() = _state.update { s -> s.copy(step = OnboardingStep.entries.getOrElse(s.step.ordinal - 1) { s.step }) }
    fun setSearch(q: String) = _state.update { it.copy(search = q) }

    fun toggle(id: String) = _state.update { s ->
        s.copy(selected = if (id in s.selected) s.selected - id else s.selected + id)
    }

    /** Quick Setup: detected-emulator platforms plus the most common retro systems. */
    fun quickSetup() = _state.update { s ->
        s.copy(selected = s.suggested + setOf("nes", "snes", "n64", "gb", "gbc", "gba", "nds", "psx", "psp", "genesis"),
            step = OnboardingStep.FOLDERS)
    }

    fun pickRoot(uri: Uri) = viewModelScope.launch {
        _state.update { it.copy(analyzing = true) }
        val matches = runCatching { c.bulkImport.analyze(uri) }.getOrDefault(emptyList())
        _state.update { s ->
            s.copy(
                analyzing = false,
                rootMatches = matches,
                skippedFolders = emptySet(),
                // Anything we find on disk is obviously wanted.
                selected = s.selected + matches.mapNotNull { it.platform?.id },
            )
        }
    }

    /**
     * Check or uncheck a scanned folder. Unchecking also drops its console from the selection (so it isn't created),
     * unless another checked folder maps to the same console; checking it adds the console back.
     */
    fun toggleFolder(match: FolderMatch) = _state.update { s ->
        val key = match.folderUri.toString()
        val skipped = if (key in s.skippedFolders) s.skippedFolders - key else s.skippedFolders + key
        val id = match.platform?.id ?: return@update s.copy(skippedFolders = skipped)
        val stillUsed = s.rootMatches.any { it.platform?.id == id && it.folderUri.toString() !in skipped }
        s.copy(skippedFolders = skipped, selected = if (stillUsed) s.selected + id else s.selected - id)
    }

    fun setTheme(theme: ThemeId) = viewModelScope.launch {
        _state.update { it.copy(theme = theme) }
        c.settingsRepository.setTheme(theme)
    }

    fun finish(onDone: () -> Unit) = viewModelScope.launch {
        _state.update { it.copy(finishing = true) }
        val s = _state.value
        s.catalog.filter { it.id in s.selected }.forEach { c.platformRepository.ensurePlatform(it) }
        val touched = c.bulkImport.apply(
            s.rootMatches.filter { it.platform?.id in s.selected && it.folderUri.toString() !in s.skippedFolders }
        )
        c.settingsRepository.setOnboardingComplete(true)
        if (touched.isNotEmpty()) WorkScheduler.sync(c.appContext)
        onDone()
    }

    fun skip(onDone: () -> Unit) = viewModelScope.launch {
        c.settingsRepository.setOnboardingComplete(true)
        onDone()
    }
}
