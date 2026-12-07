package com.quriva.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.quriva.app.data.QuranRepository
import com.quriva.app.model.SurahMeta
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface SurahIndexUiState {
    data object Loading : SurahIndexUiState
    data class Success(val surahs: List<SurahMeta>) : SurahIndexUiState
    data class Error(val message: String) : SurahIndexUiState
}

class BacaViewModel(application: Application, private val english: Boolean = false) : AndroidViewModel(application) {

    private val _state = MutableStateFlow<SurahIndexUiState>(SurahIndexUiState.Loading)
    val state: StateFlow<SurahIndexUiState> = _state.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = SurahIndexUiState.Loading
            _state.value = try {
                val data = withContext(Dispatchers.IO) {
                    QuranRepository.getSurahs(getApplication())
                }
                if (data.isEmpty()) {
                    SurahIndexUiState.Error(if (english) "The surah index was not found." else "Indeks surah tidak ditemukan.")
                } else {
                    SurahIndexUiState.Success(data)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                SurahIndexUiState.Error(t.message ?: if (english) "Failed to load surah data." else "Gagal memuat data surah.")
            }
        }
    }
}

class BacaViewModelFactory(private val application: Application, private val english: Boolean = false) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(BacaViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return BacaViewModel(application, english) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: " + modelClass.name)
    }
}
