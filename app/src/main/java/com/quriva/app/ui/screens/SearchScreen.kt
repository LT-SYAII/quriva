package com.quriva.app.ui.screens

import android.app.Application
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import com.quriva.app.ui.components.LocalDockPadding
import com.quriva.app.ui.theme.fade
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.quriva.app.R
import com.quriva.app.model.SearchResult
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.localizeErrorMessage
import com.quriva.app.ui.components.EditorialCard
import com.quriva.app.ui.AnimatedListItem
import com.quriva.app.ui.SearchViewModel
import com.quriva.app.ui.SearchViewModelFactory
import com.quriva.app.ui.interactiveClickable
import com.quriva.app.ui.theme.ArabicFontFamily

@Composable
fun SearchScreen(
    onBack: () -> Unit,
    onOpenAyah: (surah: Int, ayah: Int) -> Unit
) {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: SearchViewModel = viewModel(
        factory = SearchViewModelFactory(application, LocalAppText.current.english)
    )
    val focusManager = LocalFocusManager.current
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colors.background.fade(0f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            FeatureTopBar(
                text.s("Cari ayat", "Search verses"),
                text.s("6.236 ayat · pencarian offline", "6,236 verses · offline search"),
                onBack
            )

            OutlinedTextField(
                value = viewModel.query,
                onValueChange = viewModel::onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(top = 12.dp)
                    .focusRequester(focusRequester),
                placeholder = {
                    Text(
                        text = text.s("Teks Arab, terjemahan, atau 2:255", "Arabic text, translation, or 2:255"),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.ic_search),
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    if (viewModel.query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onQueryChange("") }) {
                            Icon(
                                painter = painterResource(R.drawable.ic_close),
                                contentDescription = text.s("Hapus pencarian", "Clear search"),
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.surfaceVariant,
                    unfocusedContainerColor = colors.surfaceVariant,
                    focusedBorderColor = colors.outline,
                    unfocusedBorderColor = colors.outlineVariant,
                    cursorColor = colors.onSurface
                )
            )

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when {
                    viewModel.indexError != null -> Text(
                        text = text.s("Indeks gagal dimuat", "Failed to load index"),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant
                    )
                    !viewModel.isIndexReady -> Text(
                        text = text.s("Menyiapkan indeks...", "Preparing index..."),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant
                    )
                    viewModel.totalResults > 0 -> Text(
                        text = text.s(
                            "${viewModel.totalResults} ayat ditemukan",
                            "${viewModel.totalResults} verses found"
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant
                    )
                    viewModel.query.trim().length >= 2 && !viewModel.isSearching -> Text(
                        text = text.s("Tidak ada hasil", "No results"),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant
                    )
                }
                Spacer(Modifier.weight(1f))
                if (viewModel.isSearching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 1.5.dp,
                        color = colors.onSurfaceVariant
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                when {
                    viewModel.indexError != null -> SearchErrorState(
                        message = viewModel.indexError ?: "",
                        onRetry = viewModel::retryIndex
                    )

                    !viewModel.isIndexReady -> SearchLoadingState()

                    viewModel.query.isBlank() -> SearchHints(
                        onSuggestion = viewModel::onQueryChange
                    )

                    viewModel.query.trim().length < 2 -> SearchMessage(
                        title = text.s("Ketik minimal 2 karakter", "Type at least 2 characters"),
                        message = text.s(
                            "Anda bisa mencari teks Arab, terjemahan Indonesia, atau referensi ayat seperti 2:255.",
                            "Search Arabic text, Indonesian translation, or a verse reference such as 2:255."
                        )
                    )

                    viewModel.results.isEmpty() && !viewModel.isSearching -> SearchMessage(
                        title = text.s("Ayat tidak ditemukan", "Verse not found"),
                        message = text.s("Coba kata kunci lain atau periksa ejaan.", "Try another keyword or check the spelling.")
                    )

                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize().imePadding(),
                        contentPadding = PaddingValues(bottom = LocalDockPadding.current)
                    ) {
                        itemsIndexed(
                            items = viewModel.results,
                            key = { _, result -> "${result.surahNumber}:${result.ayahNumber}" },
                            contentType = { _, _ -> "search_result" }
                        ) { index, result ->
                            AnimatedListItem(index = index) {
                                SearchResultRow(
                                    result = result,
                                    query = viewModel.query.trim(),
                                    onClick = { onOpenAyah(result.surahNumber, result.ayahNumber) }
                                )
                            }
                        }
                        if (viewModel.totalResults > viewModel.results.size) {
                            item {
                                Text(
                                    text = text.s(
                                        "Menampilkan ${viewModel.results.size} dari ${viewModel.totalResults} hasil pertama.",
                                        "Showing the first ${viewModel.results.size} of ${viewModel.totalResults} results."
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp, vertical = 20.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultRow(
    result: SearchResult,
    query: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    EditorialCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 5.dp),
        radius = 20.dp,
        tint = 0.06f
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 15.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${result.surahName} · ${result.surahNumber}:${result.ayahNumber}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onBackground,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = result.surahArabic,
                    fontFamily = ArabicFontFamily,
                    fontSize = 18.sp,
                    color = colors.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(10.dp))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                    text = result.arabic,
                    modifier = Modifier.fillMaxWidth(),
                    fontFamily = ArabicFontFamily,
                    fontSize = 23.sp,
                    lineHeight = 38.sp,
                    color = colors.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Start
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = highlightMatch(result.translation, query, colors.onBackground),
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                color = colors.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SearchHints(onSuggestion: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 34.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = colors.surfaceVariant,
            border = BorderStroke(1.dp, colors.outlineVariant)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_search),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier
                    .padding(16.dp)
                    .size(24.dp)
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = text.s("Temukan ayat dengan tenang", "Find verses with calm"),
            style = MaterialTheme.typography.headlineSmall,
            color = colors.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = text.s(
                "Cari teks Arab, terjemahan Kementerian Agama RI, atau ketik referensi seperti 2:255.",
                "Search Arabic text, the Indonesian Ministry of Religious Affairs translation, or type a reference such as 2:255."
            ),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Allah", "rahmat", "2:255").forEach { suggestion ->
                Surface(
                    onClick = { onSuggestion(suggestion) },
                    shape = CircleShape,
                    color = Color.Transparent,
                    contentColor = colors.onBackground,
                    border = BorderStroke(1.dp, colors.outline)
                ) {
                    Text(
                        text = suggestion,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchLoadingState() {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(top = 70.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(
            color = colors.onBackground,
            strokeWidth = 2.dp,
            modifier = Modifier.size(28.dp)
        )
        Spacer(Modifier.height(18.dp))
        Text(
            text = text.s("Menyiapkan indeks 6.236 ayat...", "Preparing the 6,236-verse index..."),
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = text.s("Hanya sekali, lalu pencarian berjalan offline.", "Only once; searches then run offline."),
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant
        )
    }
}

@Composable
private fun SearchMessage(title: String, message: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp)
            .padding(top = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun SearchErrorState(message: String, onRetry: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp)
            .padding(top = 56.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val text = LocalAppText.current
        Text(
            text = text.s("Indeks pencarian gagal dimuat", "Failed to load the search index"),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = localizeErrorMessage(message, text.english) ?: message,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        Button(
            onClick = onRetry,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.onBackground,
                contentColor = MaterialTheme.colorScheme.background
            )
        ) {
            Text(text.s("Coba lagi", "Try again"))
        }
    }
}

private fun highlightMatch(text: String, query: String, highlight: Color): AnnotatedString {
    if (query.isBlank()) return AnnotatedString(text)
    val start = text.indexOf(query, ignoreCase = true)
    if (start < 0) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text.substring(0, start))
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = highlight)) {
            append(text.substring(start, start + query.length))
        }
        append(text.substring(start + query.length))
    }
}
