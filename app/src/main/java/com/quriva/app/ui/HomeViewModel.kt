package com.quriva.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.quriva.app.data.ContentProvenance
import com.quriva.app.data.QariCatalogRepository
import com.quriva.app.data.QariCatalogStore
import com.quriva.app.data.QariCollection
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class QariUiState(
    val featured: List<QariCollection> = emptyList(),
    val all: List<QariCollection> = emptyList(),
    val provenance: ContentProvenance? = null,
    val loading: Boolean = true,
    val remoteAvailable: Boolean = false,
    val stale: Boolean = true,
    val errorMessage: String? = null
)

/**
 * Home only owns the qari catalog. The surah index lives in BacaViewModel so
 * opening Home does not parse 114 chapter files, and opening Baca does not
 * trigger a qari refresh.
 */
class HomeViewModel(application: Application, private val english: Boolean = false) : AndroidViewModel(application) {

    private val repository = QariCatalogRepository.get(application)
    private val _qariState = MutableStateFlow(QariUiState())
    val qariState: StateFlow<QariUiState> = _qariState.asStateFlow()

    init {
        refreshQariCatalog()
    }

    fun refreshQariCatalog(force: Boolean = false) {
        viewModelScope.launch {
            _qariState.value = _qariState.value.copy(loading = true, errorMessage = null)
            try {
                if (_qariState.value.all.isEmpty()) {
                    val seed = withContext(Dispatchers.IO) { repository.bundled() }
                    QariCatalogStore.publish(seed)
                    _qariState.value = QariUiState(featured = seed.featured, all = seed.all, provenance = seed.provenance)
                }
                val result = repository.load(forceRefresh = force, english = english)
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
                    errorMessage = t.message ?: if (english) "The reciter catalog could not be loaded." else "Katalog qari belum dapat dimuat."
                )
            }
        }
    }
}

class HomeViewModelFactory(private val application: Application, private val english: Boolean = false) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(HomeViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return HomeViewModel(application, english) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: " + modelClass.name)
    }
}
