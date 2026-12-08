package com.quriva.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.quriva.app.data.QariCatalogRepository
import com.quriva.app.data.QariCatalogStore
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

data class QariDetailUiState(
    val qari: QariCollection? = null,
    val surahs: List<SurahMeta> = emptyList(),
    val loadingSurahs: Boolean = true,
    val loading: Boolean = true,
    val error: String? = null
)

class QariDetailViewModel(
    application: Application,
    private val qariId: String,
    private val english: Boolean = false
) : AndroidViewModel(application) {

    private val repository = QariCatalogRepository.get(application)
    private val _state = MutableStateFlow(
        QariDetailUiState(qari = QariCatalogStore.findById(qariId))
    )
    val state: StateFlow<QariDetailUiState> = _state.asStateFlow()

    init {
        loadSurahs()
        loadDetail()
    }

    fun loadDetail(force: Boolean = false) {
        viewModelScope.launch {
            val cached = QariCatalogStore.findById(qariId)
            val needsFetch = force || cached == null || cached.recitations.isEmpty()
            _state.value = _state.value.copy(
                qari = _state.value.qari ?: cached,
                loading = needsFetch,
                error = if (needsFetch) null else _state.value.error
            )
            if (!needsFetch) return@launch
            try {
                val detail = repository.loadDetail(qariId)
                if (detail != null) {
                    QariCatalogStore.updateQari(detail)
                    _state.value = _state.value.copy(
                        qari = detail,
                        loading = false,
                        error = null
                    )
                } else {
                    _state.value = _state.value.copy(
                        loading = false,
                        error = if (english) "The reciter details could not be loaded." else "Detail qari belum dapat dimuat."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.value = _state.value.copy(
                    loading = false,
                    error = t.message ?: if (english) "The reciter details could not be loaded." else "Detail qari belum dapat dimuat."
                )
            }
        }
    }

    fun loadSurahs() {
        viewModelScope.launch {
            _state.value = _state.value.copy(loadingSurahs = true)
            val surahs = try {
                withContext(Dispatchers.IO) {
                    QuranRepository.getSurahs(getApplication())
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                emptyList()
            }
            _state.value = _state.value.copy(surahs = surahs, loadingSurahs = false)
        }
    }
}

class QariDetailViewModelFactory(
    private val application: Application,
    private val qariId: String,
    private val english: Boolean = false
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(QariDetailViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return QariDetailViewModel(application, qariId, english) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: " + modelClass.name)
    }
}
