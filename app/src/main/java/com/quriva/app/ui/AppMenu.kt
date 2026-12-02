package com.quriva.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quriva.app.R
import com.quriva.app.ui.components.GlassIconButton
import java.util.Locale

/**
 * Opens the shared navigation menu. Provided once at the app root so every
 * screen's top bar can expose the same destinations without extra plumbing.
 */
val LocalOpenAppMenu = staticCompositionLocalOf<(() -> Unit)?> { null }

private class AppMenuEntry(
    val title: String,
    val subtitle: String,
    val icon: Int,
    val action: () -> Unit
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppMenuSheet(
    onDismiss: () -> Unit,
    onNavigate: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val go: (String) -> Unit = { route ->
        onDismiss()
        onNavigate(route)
    }
    val groups = listOf(
        "Utama" to listOf(
            AppMenuEntry("Beranda", "Streak, qari, dan pintasan", R.drawable.ic_book_open) { go("home") },
            AppMenuEntry("Cari ayat", "6.236 ayat, pencarian offline", R.drawable.ic_search) { go("search") }
        ),
        "Baca" to listOf(
            AppMenuEntry("Baca Al-Qur'an", "114 surah, lanjutkan tilawah", R.drawable.ic_book_open) { go("baca") },
            AppMenuEntry("Semua qari", "Direktori foto & audio", R.drawable.ic_headphones) { go("all-qari") },
            AppMenuEntry("Juz", "30 juz Al-Qur'an", R.drawable.ic_layers) { go("juz") },
            AppMenuEntry("Halaman mushaf", "604 halaman", R.drawable.ic_book_open) { go("pages") },
            AppMenuEntry("Navigasi", "Hizb, rub, manzil", R.drawable.ic_navigation) { go("quran-navigation") }
        ),
        "Ibadah" to listOf(
            AppMenuEntry("Salat & kiblat", "Jadwal offline dan arah", R.drawable.ic_schedule) { go("prayer") },
            AppMenuEntry("Khatam", "Target dan proyeksi", R.drawable.ic_chart) { go("khatam") },
            AppMenuEntry("Hafalan", "Murajaah dan audio", R.drawable.ic_book_open) { go("memorization") },
            AppMenuEntry("Koleksi Islami", "Doa, dzikir, hadis", R.drawable.ic_bookmark) { go("islamic-content") },
            AppMenuEntry("Kalender", "Peristiwa hijriah", R.drawable.ic_schedule) { go("islamic-calendar") },
            AppMenuEntry("Hari Jumat", "Al-Kahf dan amalan", R.drawable.ic_notification) { go("friday") }
        ),
        "Belajar & audio" to listOf(
            AppMenuEntry("Audio offline", "Unduh surah atau juz", R.drawable.ic_headphones) { go("audio-downloads") },
            AppMenuEntry("Panduan tajwid", "Warna dan latihan", R.drawable.ic_tune) { go("tajweed-guide") }
        ),
        "Simpanan" to listOf(
            AppMenuEntry("Bookmark", "Folder dan tag", R.drawable.ic_bookmark) { go("bookmarks") },
            AppMenuEntry("Catatan", "Refleksi per ayat", R.drawable.ic_copy) { go("notes") },
            AppMenuEntry("Aktivitas", "Streak dan ritme", R.drawable.ic_chart) { go("progress") }
        ),
        "Aplikasi" to listOf(
            AppMenuEntry("Pengaturan", "Tampilan dan pengingat", R.drawable.ic_tune) {
                onDismiss()
                onOpenSettings()
            }
        )
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.outline) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(top = 4.dp, bottom = 20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Menu Quriva",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.onSurface
                    )
                    Text(
                        text = "Semua fitur dalam satu tempat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
                GlassIconButton(
                    icon = R.drawable.ic_close,
                    contentDescription = "Tutup menu",
                    onClick = onDismiss,
                    modifier = Modifier.size(42.dp),
                    iconSize = 17.dp
                )
            }

            Spacer(Modifier.height(16.dp))
            Surface(
                onClick = { go("search") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = colors.surfaceVariant,
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 15.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(shape = CircleShape, color = colors.surface) {
                        Icon(
                            painter = painterResource(R.drawable.ic_search),
                            contentDescription = null,
                            tint = colors.onSurface,
                            modifier = Modifier.padding(9.dp).size(17.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cari ayat",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        Text(
                            text = "6.236 ayat, pencarian offline",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Icon(
                        painter = painterResource(R.drawable.ic_arrow_forward),
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            groups.forEach { (title, entries) ->
                Spacer(Modifier.height(18.dp))
                Text(
                    text = title.uppercase(Locale.forLanguageTag("id-ID")),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.4.sp,
                    color = colors.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                entries.chunked(2).forEach { rowEntries ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        rowEntries.forEach { entry ->
                            AppMenuTile(
                                entry = entry,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowEntries.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                    Spacer(Modifier.height(9.dp))
                }
            }
        }
    }
}

@Composable
private fun AppMenuTile(
    entry: AppMenuEntry,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = entry.action,
        modifier = modifier.height(116.dp),
        shape = RoundedCornerShape(22.dp),
        color = colors.surfaceVariant,
        border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(13.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    modifier = Modifier.size(34.dp),
                    shape = RoundedCornerShape(11.dp),
                    color = colors.surface
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(entry.icon),
                            contentDescription = null,
                            tint = colors.onSurface,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_forward),
                    contentDescription = null,
                    tint = colors.onSurfaceVariant,
                    modifier = Modifier.size(13.dp)
                )
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = entry.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = entry.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
