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
import com.quriva.app.data.AppPreferences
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
    text: AppText,
    prefs: AppPreferences
) {
    val colors = MaterialTheme.colorScheme
    val go: (String) -> Unit = { route ->
        onDismiss()
        onNavigate(route)
    }
    val groups = listOf(
        text.s("Utama", "Main") to listOf(
            AppMenuEntry(
                text.s("Beranda", "Home"),
                text.s("Streak, qari, dan pintasan", "Streak, reciters, and shortcuts"),
                R.drawable.ic_book_open
            ) { go("home") },
            AppMenuEntry(
                text.s("Cari ayat", "Search verses"),
                text.s("6.236 ayat, pencarian offline", "6,236 verses, offline search"),
                R.drawable.ic_search
            ) { go("search") }
        ),
        text.s("Baca", "Read") to listOf(
            AppMenuEntry(
                text.s("Baca Al-Qur'an", "Read the Quran"),
                text.s("114 surah, lanjutkan tilawah", "114 surahs, continue reciting"),
                R.drawable.ic_book_open
            ) { go("baca") },
            AppMenuEntry(
                text.s("Semua qari", "All reciters"),
                text.s("Direktori foto & audio", "Photo and audio directory"),
                R.drawable.ic_headphones
            ) { go("all-qari") },
            AppMenuEntry(
                text.s("Juz", "Juz"),
                text.s("30 juz Al-Qur'an", "30 parts of the Quran"),
                R.drawable.ic_layers
            ) { go("juz") },
            AppMenuEntry(
                text.s("Halaman mushaf", "Mushaf pages"),
                text.s("604 halaman", "604 pages"),
                R.drawable.ic_book_open
            ) { go("pages") },
            AppMenuEntry(
                text.s("Navigasi", "Navigation"),
                text.s("Hizb, rub, manzil", "Hizb, rub, manzil"),
                R.drawable.ic_navigation
            ) { go("quran-navigation") }
        ),
        text.s("Ibadah", "Worship") to listOf(
            AppMenuEntry(
                text.s("Salat & kiblat", "Prayer & qibla"),
                text.s("Jadwal offline dan arah", "Offline times and direction"),
                R.drawable.ic_schedule
            ) { go("prayer") },
            AppMenuEntry(
                text.s("Khatam", "Khatam"),
                text.s("Target dan proyeksi", "Target and projection"),
                R.drawable.ic_chart
            ) { go("khatam") },
            AppMenuEntry(
                text.s("Hafalan", "Memorization"),
                text.s("Murajaah dan audio", "Review and audio"),
                R.drawable.ic_book_open
            ) { go("memorization") },
            AppMenuEntry(
                text.s("Koleksi Islami", "Islamic collection"),
                text.s("Doa, dzikir, hadis", "Duas, dhikr, hadith"),
                R.drawable.ic_bookmark
            ) { go("islamic-content") },
            AppMenuEntry(
                text.s("Kalender", "Calendar"),
                text.s("Peristiwa hijriah", "Hijri events"),
                R.drawable.ic_schedule
            ) { go("islamic-calendar") },
            AppMenuEntry(
                text.s("Hari Jumat", "Friday"),
                text.s("Al-Kahf dan amalan", "Al-Kahf and practices"),
                R.drawable.ic_notification
            ) { go("friday") }
        ),
        text.s("Belajar & audio", "Learn & audio") to listOf(
            AppMenuEntry(
                text.s("Audio offline", "Offline audio"),
                text.s("Unduh surah atau juz", "Download surahs or juz"),
                R.drawable.ic_headphones
            ) { go("audio-downloads") },
            AppMenuEntry(
                text.s("Panduan tajwid", "Tajweed guide"),
                text.s("Warna dan latihan", "Colors and practice"),
                R.drawable.ic_tune
            ) { go("tajweed-guide") }
        ),
        text.s("Simpanan", "Saved") to listOf(
            AppMenuEntry(
                text.s("Bookmark", "Bookmarks"),
                text.s("Folder dan tag", "Folders and tags"),
                R.drawable.ic_bookmark
            ) { go("bookmarks") },
            AppMenuEntry(
                text.s("Catatan", "Notes"),
                text.s("Refleksi per ayat", "Reflections per verse"),
                R.drawable.ic_copy
            ) { go("notes") },
            AppMenuEntry(
                text.s("Aktivitas", "Activity"),
                text.s("Streak dan ritme", "Streak and rhythm"),
                R.drawable.ic_chart
            ) { go("progress") }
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
                        text = text.s("Menu Quriva", "Quriva menu"),
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.onSurface
                    )
                    Text(
                        text = text.s(
                            "Semua fitur dalam satu tempat.",
                            "Every feature in one place."
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant
                    )
                }
                GlassIconButton(
                    icon = R.drawable.ic_close,
                    contentDescription = text.s("Tutup menu", "Close menu"),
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
                            text = text.s("Cari ayat", "Search verses"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        Text(
                            text = text.s(
                                "6.236 ayat, pencarian offline",
                                "6,236 verses, offline search"
                            ),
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

            Spacer(Modifier.height(16.dp))
            Text(
                text = text.s("Bahasa antarmuka", "Interface language"),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.4.sp,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "system" to text.s("Sistem", "System"),
                    "en" to "English",
                    "id" to "Indonesia"
                ).forEach { (value, label) ->
                    val selected = prefs.uiLanguage == value
                    Surface(
                        onClick = { prefs.updateUiLanguage(value) },
                        shape = CircleShape,
                        color = if (selected) colors.onSurface else colors.surfaceVariant,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            colors.outlineVariant
                        )
                    ) {
                        Text(
                            text = label,
                            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) colors.surface else colors.onSurface
                        )
                    }
                }
            }

            groups.forEach { (title, entries) ->
                Spacer(Modifier.height(18.dp))
                Text(
                    text = title.uppercase(
                        if (text.english) Locale.ENGLISH else Locale.forLanguageTag("id-ID")
                    ),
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

            Spacer(Modifier.height(10.dp))
            Surface(
                onClick = { go("settings") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                color = colors.surfaceVariant,
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.outlineVariant)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(38.dp),
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surface
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                painter = painterResource(R.drawable.ic_tune),
                                contentDescription = null,
                                tint = colors.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = text.s("Pengaturan aplikasi", "App settings"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onSurface
                        )
                        Text(
                            text = text.s(
                                "Tampilan, bahasa, dan aksesibilitas",
                                "Look, language, and accessibility"
                            ),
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
