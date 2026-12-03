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
import com.quriva.app.ui.components.LocalDockPadding
import com.quriva.app.ui.components.QariPortrait
import com.quriva.app.ui.components.countryFlag
import com.quriva.app.ui.components.countryLabel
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
    val viewModel: AllQariViewModel = viewModel(factory = AllQariViewModelFactory(application))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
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
                title = "Semua qari",
                subtitle = if (state.totalItems > 0) {
                    formatDirectoryCount(state.totalItems) + " qari berfoto · Way2Quran"
                } else {
                    "Direktori foto Way2Quran"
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
                item(key = "search") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        shape = RoundedCornerShape(20.dp),
                        color = colors.surfaceVariant,
                        border = BorderStroke(1.dp, colors.outlineVariant)
                    ) {
                        OutlinedTextField(
                            value = state.query,
                            onValueChange = viewModel::setQuery,
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = {
                                Text(
                                    text = "Cari nama qari",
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
                                if (state.query.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.setQuery("") }) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_close),
                                            contentDescription = "Hapus pencarian",
                                            tint = colors.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(20.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = { focusManager.clearFocus() }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                cursorColor = colors.onSurface
                            )
                        )
                    }
                    if (state.fromFallback) {
                        Text(
                            text = "Menampilkan 12 qari pilihan dari data tersimpan. " +
                                "Direktori lengkap memerlukan koneksi.",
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
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = when {
                                    state.error != null -> "Direktori gagal dimuat"
                                    state.query.isNotBlank() -> "Qari berfoto tidak ditemukan"
                                    else -> "Belum ada qari berfoto"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.onBackground
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = state.error ?: if (state.query.isNotBlank()) {
                                    "Qari tanpa foto asli tidak ditampilkan. Coba nama lain."
                                } else {
                                    "Coba muat ulang direktori."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(16.dp))
                            Surface(
                                onClick = { viewModel.loadFirst() },
                                shape = CircleShape,
                                color = colors.onBackground
                            ) {
                                Text(
                                    text = "Coba lagi",
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.background
                                )
                            }
                        }
                    }
                } else {
                    items(items = state.items, key = { it.id }) { qari ->
                        DirectoryRow(
                            qari = qari,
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
                                state.canLoadMore -> Surface(
                                    onClick = viewModel::loadMore,
                                    shape = CircleShape,
                                    color = colors.surfaceVariant,
                                    border = BorderStroke(1.dp, colors.outlineVariant)
                                ) {
                                    Text(
                                        text = "Muat lebih banyak",
                                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 11.dp),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.onBackground
                                    )
                                }
                                else -> Text(
                                    text = "Semua hasil sudah ditampilkan.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                        state.error?.let { message ->
                            Text(
                                text = message,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.padding(top = 10.dp)
                            )
                        }
                        Text(
                            text = "Hanya qari dengan foto asli yang ditampilkan.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(top = 22.dp)
                        )
                        Text(
                            text = "Data & foto: Way2Quran",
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

private fun formatDirectoryCount(value: Int): String =
    NumberFormat.getIntegerInstance(Locale.forLanguageTag("id-ID")).format(value)

@Composable
private fun DirectoryRow(qari: QariSummary, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val flag = countryFlag(qari.countryCode)
    val country = countryLabel(qari.countryCode)
    val meta = buildList {
        if (flag != null) add(flag)
        if (country != null) add(country)
    }.joinToString(" · ")

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            QariPortrait(
                name = qari.name,
                portraitUrl = qari.portraitUrl,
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
