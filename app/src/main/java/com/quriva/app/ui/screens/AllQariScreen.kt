package com.quriva.app.ui.screens

import android.app.Application
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.quriva.app.R
import com.quriva.app.data.QariSummary
import com.quriva.app.ui.AllQariViewModel
import com.quriva.app.ui.AllQariViewModelFactory
import com.quriva.app.ui.components.EditorialHeading
import com.quriva.app.ui.components.EmptyStatePanel
import com.quriva.app.ui.components.EditorialSearchField
import com.quriva.app.ui.components.EditorialCard
import com.quriva.app.ui.components.LocalDockPadding
import com.quriva.app.ui.components.QariPortrait
import com.quriva.app.ui.components.countryFlag
import com.quriva.app.ui.components.countryLabel
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.theme.ArabicFontFamily
import com.quriva.app.ui.localizeErrorMessage
import com.quriva.app.ui.listChangeMotion
import com.quriva.app.ui.theme.fade
import java.text.NumberFormat
import java.util.Locale

/**
 * Searchable directory over the full Way2Quran reciter list. Only reciters
 * whose provider entry has a real portrait are shown; the full photo-bearing
 * list is cached for a day and searched locally.
 */
@Composable
fun AllQariScreen(
    onBack: () -> Unit,
    onOpenQari: (String) -> Unit
) {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val viewModel: AllQariViewModel = viewModel(factory = AllQariViewModelFactory(application, LocalAppText.current.english))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val focusManager = LocalFocusManager.current

    Surface(modifier = Modifier.fillMaxSize(), color = colors.background.fade(0f)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                )
        ) {
            FeatureTopBar(
                title = text.s("Semua qari", "All reciters"),
                subtitle = if (state.totalItems > 0) {
                    formatDirectoryCount(state.totalItems, text.english) + text.s(" qari berfoto · Way2Quran", " reciters with photos · Way2Quran")
                } else {
                    text.s("Direktori foto Way2Quran", "Way2Quran photo directory")
                },
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 6.dp,
                    bottom = LocalDockPadding.current
                )
            ) {
                item(key = "heading") {
                    EditorialHeading(
                        eyebrow = "Way2Quran",
                        title = text.s("Direktori Qari", "Reciter directory"),
                        subtitle = text.s("Pilih qari untuk membuka profil dan surahnya", "Choose a reciter to view their profile and surahs"),
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Spacer(Modifier.height(14.dp))
                }

                item(key = "search") {
                    EditorialSearchField(
                        value = state.query,
                        onValueChange = viewModel::setQuery,
                        placeholder = text.s("Cari nama qari", "Search reciter names"),
                        onSearch = { focusManager.clearFocus() }
                    )
                    if (state.fromFallback) {
                        Text(
                            text = text.s("Menampilkan 12 qari pilihan dari data tersimpan. Direktori lengkap memerlukan koneksi.", "Showing 12 featured reciters from saved data. The full directory requires an internet connection."),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                    }
                }

                if (state.loading && state.items.isNotEmpty()) {
                    item(key = "refreshing") {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .height(2.dp),
                            color = colors.onBackground,
                            trackColor = colors.onBackground.fade(0.10f)
                        )
                    }
                }

                if (state.loading && state.items.isEmpty()) {
                    items(count = 8, key = { "sk_" + it }) {
                        DirectorySkeletonRow()
                    }
                } else if (state.items.isEmpty()) {
                    item(key = "empty") {
                        EmptyStatePanel(
                            icon = R.drawable.ic_search,
                            title = when {
                                state.error != null -> text.s("Direktori gagal dimuat", "Failed to load directory")
                                state.query.isNotBlank() -> text.s("Qari berfoto tidak ditemukan", "No reciter with a photo found")
                                else -> text.s("Belum ada qari berfoto", "No reciters with photos yet")
                            },
                            message = localizeErrorMessage(state.error, text.english) ?: if (state.query.isNotBlank()) {
                                text.s("Qari tanpa foto asli tidak ditampilkan. Coba nama lain.", "Reciters without an original photo are hidden. Try another name.")
                            } else {
                                text.s("Coba muat ulang direktori.", "Try reloading the directory.")
                            },
                            actionLabel = text.s("Coba lagi", "Try again"),
                            onAction = { viewModel.loadFirst() },
                            modifier = Modifier.padding(top = 28.dp)
                        )
                    }
                } else {
                    items(items = state.items, key = { it.id }) { qari ->
                        DirectoryRow(
                            qari = qari,
                            modifier = listChangeMotion(),
                            onClick = { onOpenQari(qari.id) }
                        )
                    }

                    item(key = "more") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            when {
                                state.loadingMore -> CircularProgressIndicator(
                                    modifier = Modifier.size(26.dp),
                                    color = colors.onBackground,
                                    strokeWidth = 2.dp
                                )
                                state.canLoadMore -> EditorialCard(
                                    onClick = viewModel::loadMore,
                                    radius = 999.dp,
                                    tint = 0.08f
                                ) {
                                    Text(
                                        text = text.s("Muat lebih banyak", "Load more"),
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.onBackground
                                    )
                                }
                                else -> Text(
                                    text = text.s("Semua hasil sudah ditampilkan.", "All results are shown."),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                        state.error?.let { message ->
                            Text(
                                text = localizeErrorMessage(message, text.english) ?: message,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(top = 10.dp)
                            )
                        }
                        Text(
                            text = text.s("Hanya qari dengan foto asli yang ditampilkan.", "Only reciters with an original photo are shown."),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(top = 22.dp)
                        )
                        Text(
                            text = text.s("Data & foto: Way2Quran", "Data & photos: Way2Quran"),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(top = 3.dp, bottom = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun formatDirectoryCount(value: Int, english: Boolean): String =
    NumberFormat.getIntegerInstance(Locale.forLanguageTag(if (english) "en" else "id-ID")).format(value)

@Composable
private fun DirectoryRow(qari: QariSummary, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val flag = countryFlag(qari.countryCode)
    val country = countryLabel(qari.countryCode, LocalAppText.current.english)
    val meta = buildList {
        if (flag != null) add(flag)
        if (country != null) add(country)
    }.joinToString(" · ")

    EditorialCard(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        radius = 20.dp,
        tint = 0.04f
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QariPortrait(
                name = qari.name,
                portraitUrl = qari.portraitUrl,
                transitionKey = "all-qari/${qari.id}",
                size = 54.dp,
                shape = RoundedCornerShape(18.dp)
            )
            Spacer(Modifier.width(13.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = qari.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = colors.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    qari.arabicName?.let { arabic ->
                        if (meta.isNotBlank()) {
                            Text(
                                text = "  ·  ",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                        Text(
                            text = arabic,
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = ArabicFontFamily,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Icon(
                painter = painterResource(R.drawable.ic_arrow_forward),
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}

@Composable
private fun DirectorySkeletonRow() {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .padding(0.dp)
        ) {
            Surface(
                modifier = Modifier.size(54.dp),
                shape = RoundedCornerShape(18.dp),
                color = colors.surfaceVariant
            ) {}
        }
        Spacer(Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .height(13.dp),
                shape = RoundedCornerShape(6.dp),
                color = colors.surfaceVariant
            ) {}
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.32f)
                    .height(9.dp),
                shape = RoundedCornerShape(5.dp),
                color = colors.surfaceVariant
            ) {}
        }
    }
}
