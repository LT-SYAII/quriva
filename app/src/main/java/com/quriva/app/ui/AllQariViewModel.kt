package com.quriva.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.quriva.app.data.QariCatalogRepository
import com.quriva.app.data.QariDirectoryPage
import com.quriva.app.data.QariSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AllQariUiState(
    val items: List<QariSummary> = emptyList(),
    val query: String = "",
    val page: Int = 0,
    val totalPages: Int = 0,
    val totalItems: Int = 0,
    val loading: Boolean = true,
    val loadingMore: Boolean = false,
    val fromFallback: Boolean = false,
    val error: String? = null
) {
    val canLoadMore: Boolean get() = page in 1 until totalPages
}

class AllQariViewModel(application: Application, private val english: Boolean = false) : AndroidViewModel(application) {

    private val repository = QariCatalogRepository.get(application)
    private val cache = HashMap<String, QariDirectoryPage>()
    private var searchJob: Job? = null

    private val _state = MutableStateFlow(AllQariUiState())
    val state: StateFlow<AllQariUiState> = _state.asStateFlow()

    init {
        loadFirst("")
    }

    fun setQuery(query: String) {
        if (_state.value.query == query) return
        _state.value = _state.value.copy(query = query)
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(150)
            loadFirst(query)
        }
    }

    fun loadFirst(query: String = _state.value.query) {
        viewModelScope.launch {
            val key = query.trim().lowercase() + "#1"
            cache[key]?.let { cached ->
                if (_state.value.query != query) return@launch
                _state.value = _state.value.copy(
                    items = cached.items,
                    page = cached.page,
                    totalPages = cached.totalPages,
                    totalItems = cached.totalItems,
                    fromFallback = cached.fromFallback,
                    loading = false,
                    loadingMore = false,
                    error = null
                )
                return@launch
            }
            _state.value = _state.value.copy(
                loading = true,
                loadingMore = false,
                error = null
            )
            try {
                val page = repository.searchDirectory(query, 1)
                if (_state.value.query != query) return@launch
                cache[key] = page
                _state.value = _state.value.copy(
                    items = page.items,
                    page = page.page,
                    totalPages = page.totalPages,
                    totalItems = page.totalItems,
                    fromFallback = page.fromFallback,
                    loading = false,
                    error = null
                )
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.value = _state.value.copy(
                    loading = false,
                    error = t.message ?: if (english) "The reciter directory could not be loaded." else "Direktori qari belum dapat dimuat."
                )
            }
        }
    }

    fun loadMore() {
        val current = _state.value
        if (current.loading || current.loadingMore || !current.canLoadMore) return
        val nextPage = current.page + 1
        viewModelScope.launch {
            _state.value = _state.value.copy(loadingMore = true, error = null)
            val key = current.query.trim().lowercase() + "#" + nextPage
            try {
                val page = cache[key] ?: repository.searchDirectory(current.query, nextPage).also {
                    cache[key] = it
                }
                if (_state.value.query != current.query) return@launch
                val merged = (current.items + page.items)
                    .distinctBy { it.id }
                _state.value = _state.value.copy(
                    items = merged,
                    page = page.page,
                    totalPages = page.totalPages,
                    totalItems = page.totalItems,
                    loadingMore = false
                )
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                _state.value = _state.value.copy(
                    loadingMore = false,
                    error = t.message ?: if (english) "The next page could not be loaded." else "Halaman berikutnya belum dapat dimuat."
                )
            }
        }
    }
}

class AllQariViewModelFactory(private val application: Application, private val english: Boolean = false) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AllQariViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return AllQariViewModel(application, english) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class: " + modelClass.name)
    }
}
