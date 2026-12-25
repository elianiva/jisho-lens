package com.elianiva.jisholens.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.elianiva.jisholens.data.DictionaryRepository
import com.elianiva.jisholens.domain.Entry
import com.elianiva.jisholens.domain.KanjiDetail
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class KanjiUiState(
    val detail: KanjiDetail? = null,
    val words: List<Entry> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
)

class KanjiViewModel(
    repository: DictionaryRepository,
    character: String,
) : ViewModel() {
    private val _state = MutableStateFlow(KanjiUiState())
    val state: StateFlow<KanjiUiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                val detail = repository.kanji(character)
                val words = repository.kanjiWords(character)
                _state.update { it.copy(detail = detail, words = words, loading = false) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _state.update {
                    it.copy(loading = false, detail = null, words = emptyList(), error = error.message ?: "The kanji could not be read")
                }
            }
        }
    }
}
