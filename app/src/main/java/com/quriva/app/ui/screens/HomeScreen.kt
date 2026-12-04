package com.quriva.app.ui.screens

import android.app.Application
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.quriva.app.R
import com.quriva.app.data.AppPreferences
import com.quriva.app.data.IslamicCalendar
import com.quriva.app.data.QariCollection
import com.quriva.app.data.SurahAudioPlayer
import com.quriva.app.data.isUsableQariPhoto
import com.quriva.app.ui.HomeViewModel
import com.quriva.app.ui.HomeViewModelFactory
import com.quriva.app.ui.ProgressViewModel
import com.quriva.app.ui.StreakStats
import com.quriva.app.ui.components.LocalDockPadding
import com.quriva.app.ui.components.QariPortrait
import com.quriva.app.ui.components.countryFlag
import com.quriva.app.ui.components.countryLabel
import com.quriva.app.ui.theme.DisplaySerifStyle
import com.quriva.app.ui.theme.fade
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private data class HomeShortcut(
    val icon: Int,
    val label: String,
    val onClick: () -> Unit
)

@Composable
fun HomeScreen(
    prefs: AppPreferences,
    audioPlayer: SurahAudioPlayer,
    onOpenBaca: () -> Unit,
    onOpenQari: (String) -> Unit,
    onOpenAllQari: () -> Unit,
    onOpenPrayer: () -> Unit,
    onOpenKhatam: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenAudioDownloads: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val viewModel: HomeViewModel = viewModel(factory = HomeViewModelFactory(application))
    val qariState by viewModel.qariState.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val uriHandler = LocalUriHandler.current

    val stats = remember(prefs.readingProgress) { ProgressViewModel.compute(prefs) }
    val qaris = remember(qariState.featured, qariState.all) {
        qariState.featured.ifEmpty { qariState.all }
            .filter { isUsableQariPhoto(it.qari.portraitUrl) }
    }
    val hijriLabel = remember(prefs.hijriAdjustment) {
        IslamicCalendar.hijriLabel(IslamicCalendar.today(prefs.hijriAdjustment))
    }
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 4..10 -> "Selamat pagi"
            in 11..14 -> "Selamat siang"
            in 15..17 -> "Selamat sore"
            else -> "Selamat malam"
        }
    }
    val shortcuts = listOf(
        HomeShortcut(R.drawable.ic_schedule, "Salat", onOpenPrayer),
        HomeShortcut(R.drawable.ic_book_open, "Baca", onOpenBaca),
        HomeShortcut(R.drawable.ic_check, "Khatam", onOpenKhatam),
        HomeShortcut(R.drawable.ic_bookmark, "Simpan", onOpenBookmarks),
        HomeShortcut(R.drawable.ic_chart, "Progress", onOpenProgress),
        HomeShortcut(R.drawable.ic_headphones, "Audio", onOpenAudioDownloads)
    )

    Box(modifier = Modifier.fillMaxSize()) {
        val safeTop = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
                ),
            contentPadding = PaddingValues(top = safeTop, bottom = LocalDockPadding.current)
        ) {
            item(key = "top") {
                HomeTopBar(
                    greeting = greeting,
                    hijriLabel = hijriLabel,
                    onOpenSettings = onOpenSettings
                )
            }

            item(key = "streak") {
                StreakHomeCard(
                    stats = stats,
                    onOpen = onOpenProgress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 18.dp)
                )
            }

            item(key = "shortcuts") {
                ShortcutGrid(
                    shortcuts = shortcuts,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 20.dp)
                )
            }

            item(key = "qari_header") {
                QariSectionHeader(
                    onOpenAll = onOpenAllQari,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(top = 28.dp, bottom = 12.dp)
                )
            }

            if (qaris.isEmpty() && qariState.loading) {
                item(key = "qari_skeleton") {
                    QariGridSkeleton(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    )
                }
            } else if (qaris.isEmpty()) {
                item(key = "qari_empty") {
                    QariEmptyCard(
                        message = qariState.errorMessage ?: "Katalog qari belum tersedia.",
                        onRetry = { viewModel.refreshQariCatalog(force = true) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    )
                }
            } else {
                item(key = "qari_grid") {
                    QariGrid(
                        qaris = qaris.take(12),
                        onOpenQari = onOpenQari,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    )
                }
            }

            item(key = "credit") {
                HomeCredit(
                    stale = qariState.stale,
                    errorMessage = qariState.errorMessage,
                    onOpenProvider = {
                        uriHandler.openUri("https://way2quran.com")
                    }
                )
            }
        }

        // Keeps scrolling content readable beneath the transparent status bar.
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(safeTop + 10.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            colors.background.copy(alpha = 0.96f),
                            colors.background.copy(alpha = 0.84f),
                            Color.Transparent
                        )
                    )
                )
        )
    }
}

@Composable
private fun HomeTopBar(
    greeting: String,
    hijriLabel: String,
    onOpenSettings: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "QURIVA",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 3.4.sp,
                    color = colors.onBackground
                )
                Text(
                    text = greeting + ", Assalamu'alaikum",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                onClick = onOpenSettings,
                modifier = Modifier.size(40.dp),
                shape = CircleShape,
                color = colors.surfaceVariant,
                border = BorderStroke(1.dp, colors.outlineVariant)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(R.drawable.ic_tune),
                        contentDescription = "Pengaturan aplikasi",
                        tint = colors.onSurface,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(22.dp))
        Text(
            text = "Dengarkan dengan tenang.",
            style = DisplaySerifStyle.copy(fontSize = 32.sp, lineHeight = 40.sp),
            color = colors.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Pilih qari, lalu buka 114 surah.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = CircleShape,
                color = colors.surfaceVariant,
                border = BorderStroke(1.dp, colors.outlineVariant)
            ) {
                Text(
                    text = hijriLabel,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun StreakHomeCard(
    stats: StreakStats,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val week = remember(stats.days) { stats.days.takeLast(7) }
    val labels = remember(week) {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val formatter = SimpleDateFormat("EEEEE", Locale.forLanguageTag("id-ID"))
        week.map { day ->
            runCatching { formatter.format(parser.parse(day.date)!!) }
                .getOrDefault(day.date.takeLast(2))
        }
    }
    val today = week.lastOrNull()
    val todayActive = today != null && (today.readCount + today.playCount) > 0

    Surface(
        onClick = onOpen,
        modifier = modifier,
        shape = RoundedCornerShape(26.dp),
        color = colors.surfaceVariant,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                Color(0xFFDEBE80).copy(alpha = if (colors.background.luminance() < 0.4f) 0.12f else 0.20f),
                                Color.Transparent
                            )
                        )
                    )
            )
            Column(modifier = Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "RITME TILAWAH",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = if (stats.streakDays > 0) {
                                stats.streakDays.toString() + " hari beruntun"
                            } else {
                                "Mulai hari ini"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.onBackground
                        )
                    }
                    Text(
                        text = if (stats.streakDays > 0) "🔥" else "🌱",
                        fontSize = 30.sp
                    )
                }
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    week.forEachIndexed { index, day ->
                        val active = day.readCount + day.playCount > 0
                        val isToday = index == week.lastIndex
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(11.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) colors.onBackground
                                        else colors.onBackground.fade(0.14f)
                                    )
                            )
                            Spacer(Modifier.height(7.dp))
                            Text(
                                text = labels.getOrElse(index) { "" },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                                color = if (isToday) colors.onBackground else colors.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = when {
                        stats.streakDays <= 0 -> "Tandai satu ayat atau satu murottal untuk memulai streak."
                        todayActive -> "Hari ini sudah aktif. Jaga ritmenya."
                        else -> "Belum ada aktivitas hari ini. Satu ayat cukup."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ShortcutGrid(
    shortcuts: List<HomeShortcut>,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        shortcuts.chunked(3).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { shortcut ->
                    Surface(
                        onClick = shortcut.onClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(86.dp),
                        shape = RoundedCornerShape(20.dp),
                        color = colors.surfaceVariant,
                        border = BorderStroke(1.dp, colors.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(colors.onBackground.fade(0.07f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(shortcut.icon),
                                    contentDescription = null,
                                    tint = colors.onBackground,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = shortcut.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = colors.onSurface,
                                maxLines = 1
                            )
                        }
                    }
                }
                if (rowItems.size < 3) {
                    repeat(3 - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun QariSectionHeader(
    onOpenAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Row(modifier = modifier, verticalAlignment = Alignment.Bottom) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Qari",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onBackground
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = "Foto asli dari Way2Quran",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onOpenAll)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Lihat semua",
                style = MaterialTheme.typography.labelLarge,
                color = colors.onBackground
            )
            Spacer(Modifier.width(5.dp))
            Icon(
                painter = painterResource(R.drawable.ic_arrow_forward),
                contentDescription = null,
                tint = colors.onBackground,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun QariGrid(
    qaris: List<QariCollection>,
    onOpenQari: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        qaris.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                rowItems.forEach { collection ->
                    QariGridCard(
                        collection = collection,
                        onClick = { onOpenQari(collection.qari.id) },
                        modifier = Modifier.weight(1f)
                    )
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun QariGridCard(
    collection: QariCollection,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val recitation = collection.preferredRecitation
    val coverage = recitation?.surahCount ?: 0
    val country = countryLabel(collection.qari.countryCode)
    val flag = countryFlag(collection.qari.countryCode)
    val meta = buildList {
        if (flag != null) add(flag)
        if (country != null) add(country)
        recitation?.riwayah?.name?.let { add(it) }
    }.joinToString(" · ")

    Surface(
        onClick = onClick,
        modifier = modifier.height(188.dp),
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceVariant,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                QariPortrait(
                    name = collection.qari.name,
                    portraitUrl = collection.qari.portraitUrl,
                    size = 78.dp
                )
                Spacer(Modifier.weight(1f))
                Surface(
                    shape = CircleShape,
                    color = colors.onBackground.fade(0.08f)
                ) {
                    Text(
                        text = if (coverage > 0) coverage.toString() + "/114" else "—",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onBackground
                    )
                }
            }
            Spacer(Modifier.height(13.dp))
            Text(
                text = collection.qari.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onBackground,
                maxLines = 2,
                minLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = meta,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                minLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QariGridSkeleton(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val placeholder = colors.surfaceVariant
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(3) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                repeat(2) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(188.dp),
                        shape = RoundedCornerShape(24.dp),
                        color = placeholder,
                        border = BorderStroke(1.dp, colors.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(78.dp)
                                    .clip(CircleShape)
                                    .background(colors.onBackground.fade(0.06f))
                            )
                            Spacer(Modifier.height(16.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.8f)
                                    .height(14.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(colors.onBackground.fade(0.06f))
                            )
                            Spacer(Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.55f)
                                    .height(10.dp)
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(colors.onBackground.fade(0.04f))
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QariEmptyCard(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceVariant,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = "Katalog qari belum termuat",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onBackground
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(14.dp))
            Surface(
                onClick = onRetry,
                shape = CircleShape,
                color = colors.onBackground
            ) {
                Text(
                    text = "Coba lagi",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.background
                )
            }
        }
    }
}

@Composable
private fun HomeCredit(
    stale: Boolean,
    errorMessage: String?,
    onOpenProvider: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 24.dp, bottom = 12.dp)
    ) {
        if (stale && errorMessage != null) {
            Text(
                text = "Katalog memakai data tersimpan. " + errorMessage,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
        }
        Text(
            text = "Data & foto qari: Way2Quran",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurfaceVariant,
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onOpenProvider)
                .padding(vertical = 3.dp)
        )
        Text(
            text = "Audio dialirkan dari Way2Quran dan MP3Quran. Ketuk untuk membuka sumber.",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant
        )
    }
}
