package com.quriva.app.ui.screens

import com.quriva.app.ui.components.LocalDockPadding
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.theme.fade

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quriva.app.R
import com.quriva.app.data.AppPreferences
import com.quriva.app.data.KhatamPlanner
import com.quriva.app.data.KhatamStats
import com.quriva.app.ui.components.EditorialHeading
import com.quriva.app.ui.components.EditorialPill
import com.quriva.app.ui.components.EditorialCard
import com.quriva.app.ui.theme.DisplaySerifStyle
import java.util.Locale
import kotlin.math.roundToInt

private val khatamTargets = listOf(30, 60, 90, 180, 365)

@Composable
fun KhatamScreen(
    prefs: AppPreferences,
    onBack: () -> Unit,
    onOpenReading: (Int, Int) -> Unit
) {
    val context = LocalContext.current
    val stats = remember(
        prefs.lastRead,
        prefs.khatamStartDate,
        prefs.khatamStartVerse,
        prefs.khatamTargetDays
    ) {
        KhatamPlanner.compute(context, prefs)
    }
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    var confirmReset by remember { mutableStateOf(false) }
    val lastRead = prefs.lastRead
    val currentLabel = lastRead?.let { "${it.surahName} ${it.ayah}" } ?: text.s("Awal Al-Qur'an", "Start of the Qur'an")
    val currentVerse = remember(lastRead, stats.startVerse) {
        KhatamPlanner.currentVerse(context, lastRead)
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text(text.s("Mulai ulang rencana?", "Restart the plan?")) },
            text = {
                Text(
                    text.s(
                        "Progres akan dihitung lagi dari posisi baca saat ini ($currentLabel). Riwayat bacaan tetap tersimpan.",
                        "Progress will be recalculated from the current reading position ($currentLabel). Reading history is kept."
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        prefs.startKhatamPlan(prefs.khatamTargetDays, currentVerse)
                        confirmReset = false
                    }
                ) { Text(text.s("Mulai ulang", "Restart")) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text(text.s("Batal", "Cancel")) }
            }
        )
    }

    Surface(Modifier.fillMaxSize(), color = colors.background.fade(0f)) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        androidx.compose.foundation.layout.WindowInsetsSides.Top +
                            androidx.compose.foundation.layout.WindowInsetsSides.Horizontal
                    )
                ),
            containerColor = colors.surface.fade(0f),
            topBar = {
                FeatureTopBar(
                    title = text.s("Rencana Khatam", "Khatam plan"),
                    subtitle = if (stats.started) {
                        text.s(
                            "Target ${stats.targetDays} hari · ${stats.elapsedDays} hari berjalan",
                            "${stats.targetDays}-day target · ${stats.elapsedDays} days in"
                        )
                    } else {
                        text.s("Susun target tilawah yang realistis", "Set a realistic recitation target")
                    },
                    onBack = onBack
                )
            }
        ) { padding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = LocalDockPadding.current)
            ) {
                item(key = "khatam-hero") {
                    KhatamHero(stats = stats)
                    Spacer(Modifier.height(14.dp))
                }

                item(key = "khatam-target") {
                    KhatamTargetCard(
                        stats = stats,
                        onTargetSelected = { days ->
                            if (stats.started) prefs.updateKhatamTarget(days)
                            else prefs.startKhatamPlan(days, currentVerse)
                        }
                    )
                    Spacer(Modifier.height(14.dp))
                }

                if (stats.started) {
                    item(key = "khatam-projection") {
                        KhatamProjectionCard(stats)
                        Spacer(Modifier.height(14.dp))
                    }
                    item(key = "khatam-reset") {
                        EditorialCard(
                            radius = 20.dp,
                            tint = 0.06f,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text.s("Posisi sekarang", "Current position"),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onBackground
                                    )
                                    Text(
                                        currentLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                                TextButton(onClick = { confirmReset = true }) {
                                    Text(text.s("Mulai ulang", "Restart"), color = colors.onBackground)
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                } else {
                    item(key = "khatam-start-note") {
                        EditorialCard(
                            radius = 20.dp,
                            tint = 0.06f,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(16.dp)) {
                                Text(
                                    text.s("Mulai dari posisi sekarang", "Start from the current position"),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onSurface
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    if (lastRead == null) {
                                        text.s("Belum ada riwayat bacaan. Rencana dimulai dari Al-Fatihah.", "No reading history yet. The plan starts from Al-Fatihah.")
                                    } else {
                                        text.s(
                                            "Rencana dimulai dari $currentLabel, bukan dari Al-Fatihah.",
                                            "The plan starts from $currentLabel, not from Al-Fatihah."
                                        )
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                }

                item(key = "khatam-guide") {
                    KhatamGuideCard(stats)
                    Spacer(Modifier.height(16.dp))
                }

                item(key = "khatam-action") {
                    Button(
                        onClick = {
                            val target = prefs.lastRead
                            onOpenReading(target?.surahNumber ?: 1, target?.ayah ?: 1)
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.onBackground,
                            contentColor = colors.background
                        ),
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) {
                        Text(
                            if (stats.started) text.s("Lanjutkan tilawah", "Continue reciting") else text.s("Mulai membaca", "Start reading"),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KhatamHero(stats: KhatamStats) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val percent = (stats.percent * 100).roundToInt()
    EditorialCard(
        modifier = Modifier.fillMaxWidth(),
        radius = 28.dp,
        tint = 0.22f
    ) {
        Box(Modifier.fillMaxWidth()) {
            Box(
                Modifier.size(220.dp).align(Alignment.TopEnd).background(
                    Brush.radialGradient(
                        listOf(colors.onBackground.fade(.12f), Color.Transparent)
                    ),
                    CircleShape
                )
            )
            Column(Modifier.padding(21.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(40.dp).background(
                            colors.onBackground.fade(.12f),
                            RoundedCornerShape(13.dp)
                        ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            painterResource(R.drawable.ic_book_open),
                            contentDescription = null,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text.s("PROGRES KHATAM", "KHATAM PROGRESS"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.3.sp,
                            color = colors.onSurfaceVariant
                        )
                        Text(
                            if (stats.started) {
                                text.s(
                                    "${stats.readVerses} ayat dibaca · mulai ayat ${stats.startVerse + 1}",
                                    "${stats.readVerses} verses read · starting at verse ${stats.startVerse + 1}"
                                )
                            } else {
                                text.s("Belum dimulai", "Not started")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                    Surface(shape = CircleShape, color = colors.onBackground.fade(.12f)) {
                        Text(
                            "$percent%",
                            Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        "$percent",
                        style = DisplaySerifStyle.copy(fontSize = 64.sp, lineHeight = 64.sp),
                        color = colors.onBackground
                    )
                    Text(
                        "%",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp, start = 2.dp)
                    )
                    Spacer(Modifier.weight(1f))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text.s("${stats.remainingVerses} ayat tersisa", "${stats.remainingVerses} verses left"),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            if (stats.started) text.s("Halaman ${stats.currentPage} dari 604", "Page ${stats.currentPage} of 604")
                            else text.s("${stats.totalVerses} ayat total", "${stats.totalVerses} verses total"),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                LinearProgressIndicator(
                    progress = { stats.percent },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                    color = colors.onBackground,
                    trackColor = colors.onBackground.fade(.15f)
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    if (stats.started) {
                        if (stats.remainingVerses == 0) {
                            text.s("Selamat, target khatam tercapai. Semoga menjadi amal jariyah.", "Congratulations, the khatam target is complete. May it be an ongoing reward.")
                        } else {
                            text.s(
                                "Sisa ${stats.remainingDays} hari · target ${KhatamPlanner.todayDailyTarget(stats)} per hari",
                                "${stats.remainingDays} days left · ${KhatamPlanner.todayDailyTarget(stats)} per day"
                            )
                        }
                    } else {
                        text.s("Pilih target hari di bawah untuk memulai rencana khatam.", "Choose a day target below to start the khatam plan.")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun KhatamTargetCard(stats: KhatamStats, onTargetSelected: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    EditorialCard(
        radius = 24.dp,
        tint = 0.08f,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text.s("Target khatam", "Khatam target"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
            Text(
                if (stats.started) {
                    text.s("Ubah target kapan saja. Target harian menyesuaikan sisa ayat.", "Change the target anytime. The daily target adapts to the remaining verses.")
                } else {
                    text.s("Ketuk salah satu target untuk memulai rencana.", "Tap a target to start the plan.")
                },
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                khatamTargets.forEach { days ->
                    EditorialPill(
                        text = text.s("$days hari", "$days days"),
                        selected = stats.targetDays == days,
                        onClick = { onTargetSelected(days) }
                    )
                }
            }
        }
    }
}

@Composable
private fun KhatamProjectionCard(stats: KhatamStats) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    EditorialCard(
        radius = 24.dp,
        tint = 0.08f,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text.s("Proyeksi harian", "Daily projection"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface
                    )
                    Text(
                        text.s("Berdasarkan target ${stats.targetDays} hari", "Based on a ${stats.targetDays}-day target"),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
                EditorialPill(
                    text = if (stats.onTrack) text.s("Sesuai jalur", "On track") else text.s("Perlu dikejar", "Catch up"),
                    selected = stats.onTrack
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KhatamStat(text.s("Harian", "Daily"), KhatamPlanner.todayDailyTarget(stats), Modifier.weight(1f))
                KhatamStat(
                    text.s("Sisa hari", "Days left"),
                    text.s("${stats.remainingDays} hari", "${stats.remainingDays} days"),
                    Modifier.weight(1f)
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KhatamStat(
                    text.s("Halaman", "Pages"),
                    text.s("${stats.remainingPages} lagi", "${stats.remainingPages} left"),
                    Modifier.weight(1f)
                )
                KhatamStat(
                    text.s("Perkiraan", "Estimate"),
                    stats.estimatedFinishDays?.let { text.s("±$it hari", "±$it days") } ?: "—",
                    Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun KhatamStat(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(colors.onBackground.fade(.06f))
            .padding(horizontal = 13.dp, vertical = 11.dp)
    ) {
        Text(
            label.uppercase(Locale.forLanguageTag(if (text.english) "en" else "id-ID")),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            letterSpacing = .8.sp,
            color = colors.onSurfaceVariant
        )
        Spacer(Modifier.height(2.dp))
        Text(
            value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.onBackground,
            maxLines = 2
        )
    }
}

@Composable
private fun KhatamGuideCard(stats: KhatamStats) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    EditorialCard(
        radius = 24.dp,
        tint = 0.06f,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(
                text.s("Cara kerja", "How it works"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
            Spacer(Modifier.height(9.dp))
            listOf(
                text.s(
                    "Progres dihitung otomatis dari posisi ayat terakhir yang dibaca.",
                    "Progress is calculated automatically from the last verse read."
                ),
                text.s(
                    "Target harian dibagi rata dari sisa ayat dan sisa hari.",
                    "The daily target is spread evenly across the remaining verses and days."
                ),
                text.s(
                    "Tandai tilawah di pelacak ibadah agar ritme harian tetap terjaga.",
                    "Mark recitation in the worship tracker to keep a steady daily rhythm."
                )
            ).forEachIndexed { index, line ->
                Row(Modifier.padding(vertical = 4.dp)) {
                    Box(
                        Modifier.size(22.dp).background(colors.onBackground.fade(.10f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "${index + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.onBackground
                        )
                    }
                    Spacer(Modifier.width(9.dp))
                    Text(
                        line,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (!stats.started) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text.s("Rencana belum aktif. Pilih target hari di atas untuk memulai.", "The plan is not active yet. Choose a day target above to start."),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
