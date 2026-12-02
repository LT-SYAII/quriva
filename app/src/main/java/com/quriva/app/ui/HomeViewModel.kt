package com.quriva.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.quriva.app.data.BundledQariProvider
import com.quriva.app.data.ContentProvenance
import com.quriva.app.data.QariCatalogRepository
import com.quriva.app.data.QariCollection
import com.quriva.app.data.QuranRepository
import com.quriva.app.model.SurahMeta
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface HomeUiState {
    data object Loading : HomeUiState
    data class Success(val surahs: List<SurahMeta>) : HomeUiState
    data class Error(val message: String) : HomeUiState
}

data class QariUiState(
    val featured: List<QariCollection> = emptyList(),
    val all: List<QariCollection> = emptyList(),
    val provenance: ContentProvenance? = null,
    val loading: Boolean = true,
    val remoteAvailable: Boolean = false,
    val stale: Boolean = true,
    val errorMessage: String? = null
)

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val _state = MutableStateFlow<HomeUiState>(HomeUiState.Loading)
    val state: StateFlow<HomeUiState> = _state.asStateFlow()

    private val seed = BundledQariProvider.snapshot()
    private val _qariState = MutableStateFlow(
        QariUiState(
            featured = seed.qaris,
            all = seed.qaris,
            provenance = seed.provenance,
            loading = true,
            remoteAvailable = false,
            stale = true
        )
    )
    val qariState: StateFlow<QariUiState> = _qariState.asStateFlow()

    init {
        load()
        refreshQariCatalog()
    }

    fun load() {
        viewModelScope.launch {
            _state.value = HomeUiState.Loading
            _state.value = try {
                val data = withContext(Dispatchers.IO) {
                    QuranRepository.getSurahs(getApplication<Application>())
                }
                if (data.isEmpty()) {
                    HomeUiState.Error("Indeks surah tidak ditemukan.")
                } else {
                    HomeUiState.Success(data)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                HomeUiState.Error(t.message ?: "Gagal memuat data surah.")
            }
        }
    }

    fun refreshQariCatalog(force: Boolean = false) {
        viewModelScope.launch {
            _qariState.value = _qariState.value.copy(
                loading = true,
                errorMessage = null
            )
            try {
                val result = QariCatalogRepository.get(getApplication())
                    .load(forceRefresh = force)
                _qariState.value = QariUiState(
                    featured = result.featured,
                    all = result.all,
                    provenance = result.provenance,
                    loading = false,
                    remoteAvailable = result.remoteAvailable,
                    stale = result.stale,
                    errorMessage = result.errorMessage
                )
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _qariState.value = _qariState.value.copy(
                    loading = false,
                    stale = true,
                    errorMessage = t.message ?: "Katalog qari belum dapat dimuat."
                )
            }
        }
    }
}

class HomeViewModelFactory(private val application: Application) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(HomeViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return HomeViewModel(application) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
