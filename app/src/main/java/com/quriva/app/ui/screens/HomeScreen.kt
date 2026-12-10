package com.quriva.app.ui.screens

import android.app.Application
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.quriva.app.data.isUsableQariPhoto
import com.quriva.app.ui.HomeViewModel
import com.quriva.app.ui.HomeViewModelFactory
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.AnimatedListItem
import com.quriva.app.ui.localizeErrorMessage
import com.quriva.app.ui.ProgressViewModel
import com.quriva.app.ui.StreakStats
import com.quriva.app.ui.components.LocalDockPadding
import com.quriva.app.ui.components.EditorialHeading
import com.quriva.app.ui.components.PageIconButton
import com.quriva.app.ui.components.QariPortrait
import com.quriva.app.ui.components.countryFlag
import com.quriva.app.ui.components.countryLabel
import com.quriva.app.ui.theme.DisplaySerifStyle
import com.quriva.app.ui.interactiveClickable
import com.quriva.app.ui.pressScale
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
    onOpenReading: (Int, Int) -> Unit,
    onOpenBaca: () -> Unit,
    onOpenQari: (String) -> Unit,
    onOpenAllQari: () -> Unit,
    onOpenPrayer: () -> Unit,
    onOpenKhatam: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenProgress: () -> Unit,
    onOpenAudioDownloads: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val viewModel: HomeViewModel = viewModel(factory = HomeViewModelFactory(application, LocalAppText.current.english))
    val qariState by viewModel.qariState.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val uriHandler = LocalUriHandler.current

    val stats = remember(prefs.readingProgress, prefs.uiLanguage) { ProgressViewModel.compute(prefs, prefs.uiLanguage) }
    val qaris = remember(qariState.featured, qariState.all) {
        qariState.featured.ifEmpty { qariState.all }
            .filter { isUsableQariPhoto(it.qari.portraitUrl) }
    }
    val hijriLabel = remember(prefs.hijriAdjustment, text.english) {
        IslamicCalendar.hijriLabel(IslamicCalendar.today(prefs.hijriAdjustment), text.english)
    }
    val greeting = remember(text) {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 4..10 -> text.s("Selamat pagi", "Good morning")
            in 11..14 -> text.s("Selamat siang", "Good afternoon")
            in 15..17 -> text.s("Selamat sore", "Good evening")
            else -> text.s("Selamat malam", "Good evening")
        }
    }
    val shortcuts = listOf(
        HomeShortcut(R.drawable.ic_book_open, text.s("Baca", "Read"), onOpenBaca),
        HomeShortcut(R.drawable.ic_headphones, text.s("Audio offline", "Offline audio"), onOpenAudioDownloads),
        HomeShortcut(R.drawable.ic_check, text.s("Khatam", "Khatam"), onOpenKhatam),
        HomeShortcut(R.drawable.ic_bookmark, text.s("Simpan", "Saved"), onOpenBookmarks),
        HomeShortcut(R.drawable.ic_chart, text.s("Progres", "Progress"), onOpenProgress),
        HomeShortcut(R.drawable.ic_schedule, text.s("Salat", "Prayer"), onOpenPrayer)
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
                    onOpenCalendar = onOpenCalendar,
                    onOpenSettings = onOpenSettings
                )
            }

            item(key = "reading") {
                AnimatedListItem(index = 0) {
                    ContinueReadingCard(lastRead = prefs.lastRead, onOpen = onOpenReading)
                }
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
                    QariShelfSkeleton()
                }
            } else if (qaris.isEmpty()) {
                item(key = "qari_empty") {
                    QariEmptyCard(
                        message = localizeErrorMessage(qariState.errorMessage, text.english)
                            ?: text.s("Katalog qari belum tersedia.", "Reciter catalog is not available yet."),
                        onRetry = { viewModel.refreshQariCatalog(force = true) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                    )
                }
            } else {
                item(key = "qari_shelf") {
                    QariShelf(qaris = qaris, onOpenQari = onOpenQari)
                }
            }

            item(key = "shortcuts") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                    EditorialHeading(title = text.s("Pustaka", "Library"), modifier = Modifier.padding(top = 24.dp, bottom = 12.dp))
                    ShortcutGrid(shortcuts = shortcuts)
                }
            }

            item(key = "streak") {
                StreakHomeCard(
                    stats = stats, onOpen = onOpenProgress,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 20.dp)
                )
            }

            item(key = "credit") {
                HomeCredit(
                    stale = qariState.stale,
                    errorMessage = qariState.errorMessage,
                    onOpenProvider = uriHandler::openUri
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
    onOpenCalendar: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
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
            PageIconButton(R.drawable.ic_tune, text.s("Pengaturan aplikasi", "App settings"), onOpenSettings)
        }
        Spacer(Modifier.height(14.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(4.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text.s("Tilawah hari ini", "Today’s recitation"),
                modifier = Modifier.padding(end = 12.dp).semantics { heading() },
                style = DisplaySerifStyle.copy(fontSize = 28.sp, lineHeight = 34.sp),
                color = colors.onBackground
            )
            Surface(
                onClick = onOpenCalendar,
                modifier = Modifier.semantics { contentDescription = text.s("Buka kalender Islam", "Open Islamic calendar") },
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
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun StreakHomeCard(
    stats: StreakStats,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val week = remember(stats.days) { stats.days.takeLast(7) }
    val labels = remember(week, text) {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val formatter = SimpleDateFormat("EEEEE", Locale.forLanguageTag(if (text.english) "en" else "id-ID"))
        week.map { day ->
            runCatching { formatter.format(parser.parse(day.date)!!) }
                .getOrDefault(day.date.takeLast(2))
        }
    }
    val today = week.lastOrNull()
    val todayActive = today != null && (today.readCount + today.playCount) > 0

    val interaction = remember { MutableInteractionSource() }
    Surface(
        onClick = onOpen,
        interactionSource = interaction,
        modifier = modifier.pressScale(interaction),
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
                            text = text.s("RITME TILAWAH", "RECITATION RHYTHM"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(
                            text = if (stats.streakDays > 0) {
                                text.s(
                                    "${stats.streakDays} hari beruntun",
                                    "${stats.streakDays}-day streak"
                                )
                            } else {
                                text.s("Mulai hari ini", "Start today")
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
                        stats.streakDays <= 0 -> text.s(
                            "Tandai satu ayat atau satu murottal untuk memulai streak.",
                            "Mark one verse or play one recitation to start your streak."
                        )
                        todayActive -> text.s("Hari ini sudah aktif. Jaga ritmenya.", "You are active today. Keep the rhythm.")
                        else -> text.s("Belum ada aktivitas hari ini. Satu ayat cukup.", "No activity yet today. One verse is enough.")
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
                    val interaction = remember { MutableInteractionSource() }
                    Surface(
                        onClick = shortcut.onClick,
                        interactionSource = interaction,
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
                                    .size(36.dp)
                                    .pressScale(interaction, 0.87f)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(colors.onBackground.fade(0.07f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    painter = painterResource(shortcut.icon),
                                    contentDescription = null,
                                    tint = colors.onBackground,
                                    modifier = Modifier.size(20.dp)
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
    val text = LocalAppText.current
    EditorialHeading(
        title = text.s("Qari pilihan", "Featured reciters"),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .interactiveClickable(onClick = onOpenAll)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text.s("Lihat semua", "See all"),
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
private fun QariShelf(
    qaris: List<QariCollection>,
    onOpenQari: (String) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(qaris, key = { it.qari.id }) { collection ->
            QariShelfCard(collection, onClick = { onOpenQari(collection.qari.id) })
        }
    }
}

@Composable
private fun QariShelfCard(
    collection: QariCollection,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val recitation = collection.preferredRecitation
    val coverage = recitation?.surahCount ?: 0
    val text = LocalAppText.current
    val country = countryLabel(collection.qari.countryCode, text.english)
    val flag = countryFlag(collection.qari.countryCode)
    val meta = buildList {
        if (flag != null) add(flag)
        if (country != null) add(country)
        recitation?.riwayah?.name?.let { add(it) }
    }.joinToString(" · ")

    Column(
        Modifier.width(146.dp).clip(RoundedCornerShape(16.dp)).interactiveClickable(
            onClickLabel = text.s("Buka profil qari", "Open reciter profile"), onClick = onClick
        )
    ) {
        Box {
            QariPortrait(
                name = collection.qari.name, portraitUrl = collection.qari.portraitUrl,
                transitionKey = "home/${collection.qari.id}",
                size = 146.dp, shape = RoundedCornerShape(16.dp)
            )
            if (coverage > 0) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomEnd).padding(7.dp),
                    shape = CircleShape, color = colors.surface
                ) {
                    Text(
                        text = "$coverage/114", modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurface
                    )
                }
            }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 3.dp, vertical = 8.dp)) {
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
private fun QariShelfSkeleton() {
    val colors = MaterialTheme.colorScheme
    LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        items(3) {
            Column {
                Spacer(Modifier.size(146.dp).background(colors.surfaceVariant, RoundedCornerShape(16.dp)))
                Spacer(Modifier.height(10.dp))
                Spacer(Modifier.width(100.dp).height(14.dp).background(colors.surfaceVariant, CircleShape))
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
    val text = LocalAppText.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceVariant,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = text.s("Katalog qari belum termuat", "Reciter catalog is not loaded"),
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
                    text = text.s("Coba lagi", "Try again"),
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
    onOpenProvider: (String) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 24.dp, bottom = 12.dp)
    ) {
        if (stale && errorMessage != null) {
            Text(
                text = text.s(
                    "Katalog memakai data tersimpan. ",
                    "The catalog is using saved data. "
                ) + (localizeErrorMessage(errorMessage, text.english) ?: ""),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
        }
        for ((name, url) in listOf("Way2Quran" to "https://way2quran.com", "Quranify" to "https://quranify.pro")) {
            Text(
                text = text.s("Data & foto qari: $name", "Reciter data & photos: $name"),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurfaceVariant,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .interactiveClickable { onOpenProvider(url) }
                    .padding(vertical = 3.dp)
            )
        }
        Text(
            text = text.s(
                "Sumber audio: Way2Quran, MP3Quran, Quran.com, dan Quranify.",
                "Audio sources: Way2Quran, MP3Quran, Quran.com, and Quranify."
            ),
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant
        )
    }
}
