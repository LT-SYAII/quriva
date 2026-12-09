package com.quriva.app.ui.screens

import com.quriva.app.ui.components.LocalDockPadding
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.theme.fade

import com.quriva.app.ui.SectionVisibility
import androidx.compose.animation.core.animateFloatAsState
import com.quriva.app.ui.motionTween
import com.quriva.app.ui.animateSectionSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quriva.app.R
import com.quriva.app.data.AppPreferences
import com.quriva.app.data.AyahAudio
import com.quriva.app.data.QuranApi
import com.quriva.app.data.QuranRepository
import com.quriva.app.data.Reciters
import com.quriva.app.data.RepeatMode
import com.quriva.app.data.SurahAudioPlayer
import com.quriva.app.model.Ayah
import com.quriva.app.model.MemorizationEntry
import com.quriva.app.model.MemorizationStatus
import com.quriva.app.ui.components.EditorialHeading
import com.quriva.app.ui.components.EmptyStatePanel
import com.quriva.app.ui.components.EditorialPill
import com.quriva.app.ui.components.EditorialCard
import com.quriva.app.ui.theme.DisplaySerifStyle
import com.quriva.app.ui.theme.ArabicFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

private enum class MemorizationTab { SESSION, PRACTICE, SAVED }

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun MemorizationScreen(
    prefs: AppPreferences,
    player: SurahAudioPlayer,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var tab by rememberSaveable { mutableStateOf(MemorizationTab.SESSION) }
    val surahs = remember { QuranRepository.getSurahs(context) }
    var surahNumber by rememberSaveable { mutableIntStateOf(1) }
    val detail = remember(surahNumber) { QuranRepository.getSurah(context, surahNumber) }
    var start by rememberSaveable { mutableIntStateOf(1) }
    var end by rememberSaveable { mutableIntStateOf(5) }
    var status by rememberSaveable { mutableStateOf(MemorizationStatus.LEARNING) }
    var hideArabic by rememberSaveable { mutableStateOf(false) }
    var hideTranslation by rememberSaveable { mutableStateOf(false) }
    var revealed by rememberSaveable(surahNumber, start, end) { mutableStateOf(false) }
    var surahMenuOpen by remember { mutableStateOf(false) }
    var repetitions by rememberSaveable { mutableIntStateOf(3) }
    var completed by rememberSaveable(surahNumber, start, end) { mutableIntStateOf(0) }
    var quizIndex by rememberSaveable(surahNumber, start, end) { mutableIntStateOf(0) }
    var quizReveal by rememberSaveable(surahNumber, start, end) { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current

    val safeEnd = end.coerceIn(start, detail.meta.ayahCount)
    val range = remember(detail, start, safeEnd) {
        detail.ayahs.filter { it.numberInSurah in start..safeEnd }
    }
    val due = prefs.memorizationEntries.filter { it.reviewAt <= System.currentTimeMillis() }
    val playingThisRange = player.activeSurahNumber == surahNumber &&
        player.activeAyahNumber in start..safeEnd

    fun loadEntry(entry: MemorizationEntry) {
        surahNumber = entry.surah
        start = entry.startAyah
        end = entry.endAyah
        status = entry.status
        tab = MemorizationTab.PRACTICE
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
            snackbarHost = { SnackbarHost(snackbar, modifier = Modifier.padding(bottom = LocalDockPadding.current)) },
            topBar = {
                FeatureTopBar(
                    FeatureArea.PRACTICE,
                    title = text.s("Hafalan & Murajaah", "Memorization & review"),
                    subtitle = text.s("Sesi terarah · progres tersimpan", "Guided sessions · saved progress"),
                    onBack = onBack
                )
            }
        ) { padding ->
            SectionedList(
                tabs = listOf(MemorizationTab.SESSION to text.s("Sesi", "Session"),
                    MemorizationTab.PRACTICE to text.s("Latihan", "Practice"), MemorizationTab.SAVED to text.s("Tersimpan", "Saved")),
                selected = tab, onSelect = { tab = it }, modifier = Modifier.padding(top = padding.calculateTopPadding())
            ) { section ->
                if (section == MemorizationTab.SESSION && due.isNotEmpty()) {
                    item(key = "due") {
                        DueReviewCard(entries = due.take(4), onSelect = ::loadEntry)
                        Spacer(Modifier.height(18.dp))
                    }
                }

                if (section == MemorizationTab.SESSION) item(key = "session") {
                    SectionEyebrow(text.s("SUSUN SESI", "BUILD A SESSION"), text.s("Pilih surah dan rentang ayat", "Choose a surah and verse range"))
                    Spacer(Modifier.height(10.dp))
                    EditorialCard(
                        radius = 24.dp,
                        tint = 0.10f,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            ExposedDropdownMenuBox(
                                expanded = surahMenuOpen,
                                onExpandedChange = { surahMenuOpen = it }
                            ) {
                                OutlinedTextField(
                                    value = "${detail.meta.number}. ${detail.meta.latinName}",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text(text.s("Surah", "Surah")) },
                                    supportingText = { Text("${detail.meta.ayahCount} " + text.s("ayat", "verses") + " · ${detail.meta.revelationPlace(text.english)}") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(surahMenuOpen) },
                                    shape = RoundedCornerShape(18.dp),
                                    modifier = Modifier.menuAnchor().fillMaxWidth()
                                )
                                ExposedDropdownMenu(
                                    expanded = surahMenuOpen,
                                    onDismissRequest = { surahMenuOpen = false }
                                ) {
                                    surahs.forEach { surah ->
                                        DropdownMenuItem(
                                            text = {
                                                Column {
                                                    Text("${surah.number}. ${surah.latinName}")
                                                    Text(
                                                        "${surah.ayahCount} " + text.s("ayat", "verses") + " · ${surah.translatedName(text.english)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = colors.onSurfaceVariant
                                                    )
                                                }
                                            },
                                            onClick = {
                                                surahNumber = surah.number
                                                start = 1
                                                end = minOf(5, surah.ayahCount)
                                                surahMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(18.dp))
                            RangeLabel(text.s("Ayat mulai", "Start verse"), start, detail.meta.ayahCount)
                            androidx.compose.material3.Slider(
                                value = start.toFloat(),
                                onValueChange = {
                                    start = it.toInt().coerceIn(1, safeEnd)
                                },
                                valueRange = 1f..detail.meta.ayahCount.toFloat()
                            )
                            RangeLabel(text.s("Ayat akhir", "End verse"), safeEnd, detail.meta.ayahCount)
                            androidx.compose.material3.Slider(
                                value = safeEnd.toFloat(),
                                onValueChange = {
                                    end = it.toInt().coerceIn(start, detail.meta.ayahCount)
                                },
                                valueRange = 1f..detail.meta.ayahCount.toFloat()
                            )
                            Surface(
                                shape = CircleShape,
                                color = colors.onBackground,
                                contentColor = colors.background,
                                modifier = Modifier.align(Alignment.CenterHorizontally)
                            ) {
                                Text(
                                    text.s(
                                        "${range.size} ayat dipilih · $start–$safeEnd",
                                        "${range.size} verses selected · $start–$safeEnd"
                                    ),
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(20.dp))
                    Text(text.s("Status hafalan", "Memorization status"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MemorizationStatus.entries.forEach { item ->
                            EditorialPill(
                                text = item.displayLabel(text.english),
                                selected = status == item,
                                onClick = { status = item }
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { tab = MemorizationTab.PRACTICE }, modifier = Modifier.fillMaxWidth()) {
                        Text(text.s("Latih ${detail.meta.latinName} $start–$safeEnd", "Practice ${detail.meta.latinName} $start–$safeEnd"))
                    }
                }

                if (section == MemorizationTab.PRACTICE) item(key = "practice-heading") {
                    SectionEyebrow(text.s("MODE LATIHAN", "PRACTICE MODE"), text.s("Atur bantuan yang ingin disembunyikan", "Choose which aids to hide"))
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PracticeToggle(
                            label = text.s("Teks Arab", "Arabic text"),
                            hidden = hideArabic,
                            onClick = { hideArabic = !hideArabic; revealed = false },
                            modifier = Modifier.weight(1f)
                        )
                        PracticeToggle(
                            label = text.s("Terjemahan", "Translation"),
                            hidden = hideTranslation,
                            onClick = { hideTranslation = !hideTranslation; revealed = false },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }

                if (section == MemorizationTab.PRACTICE) items(range, key = { "$surahNumber:${it.numberInSurah}" }) { ayah ->
                    PracticeAyahCard(
                        ayah = ayah,
                        showArabic = !hideArabic || revealed,
                        showTranslation = !hideTranslation || revealed,
                        onReveal = {
                            if (hideArabic || hideTranslation) revealed = !revealed
                        }
                    )
                    Spacer(Modifier.height(10.dp))
                }

                if (section == MemorizationTab.PRACTICE && (hideArabic || hideTranslation)) {
                    item(key = "reveal") {
                        OutlinedButton(
                            onClick = { revealed = !revealed },
                            modifier = Modifier.fillMaxWidth().height(50.dp),
                            shape = CircleShape
                        ) {
                            Icon(
                                painter = painterResource(if (revealed) R.drawable.ic_close else R.drawable.ic_book_open),
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (revealed) text.s("Sembunyikan jawaban", "Hide answer") else text.s("Ungkap jawaban", "Reveal answer"))
                        }
                        Spacer(Modifier.height(18.dp))
                    }
                }

                if (section == MemorizationTab.PRACTICE && range.size > 1) {
                    item(key = "quiz") {
                        val questionIndex = quizIndex % (range.size - 1)
                        val current = range[questionIndex]
                        val next = range[questionIndex + 1]
                        QuizCard(
                            currentAyah = current.numberInSurah,
                            answer = next.arabic,
                            answerVisible = quizReveal,
                            question = questionIndex + 1,
                            total = range.size - 1,
                            onToggleAnswer = { quizReveal = !quizReveal },
                            onNext = {
                                quizIndex = (quizIndex + 1) % (range.size - 1)
                                quizReveal = false
                            }
                        )
                        Spacer(Modifier.height(18.dp))
                    }
                }

                if (section == MemorizationTab.PRACTICE) item(key = "repeat") {
                    SectionEyebrow(text.s("PENGULANGAN", "REPETITION"), text.s("Dengarkan, tirukan, lalu tandai progres", "Listen, repeat, then mark progress"))
                    Spacer(Modifier.height(10.dp))
                    EditorialCard(
                        radius = 24.dp,
                        tint = 0.18f,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(18.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(text.s("Target sesi", "Session target"), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                    Text(text.s("$completed dari $repetitions pengulangan", "$completed of $repetitions repetitions"), style = MaterialTheme.typography.titleLarge)
                                }
                                Text(
                                    "${if (repetitions > 0) completed * 100 / repetitions else 0}%",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            val progress = animateFloatAsState(completed.toFloat() / repetitions, motionTween(200), label = "repetitions")
                            LinearProgressIndicator(
                                progress = { progress.value },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                                color = colors.onBackground,
                                trackColor = colors.onBackground.fade(.16f)
                            )
                            Spacer(Modifier.height(13.dp))
                            Text(text.s("Ubah target · $repetitions×", "Change target · $repetitions×"), style = MaterialTheme.typography.labelSmall, color = colors.onBackground.fade(.7f))
                            androidx.compose.material3.Slider(
                                value = repetitions.toFloat(),
                                onValueChange = {
                                    repetitions = it.toInt()
                                    completed = completed.coerceAtMost(repetitions)
                                },
                                valueRange = 1f..20f,
                                steps = 18
                            )
                            Button(
                                onClick = {
                                    if (playingThisRange) {
                                        player.toggle()
                                    } else {
                                        scope.launch {
                                            runCatching {
                                                val downloaded = withContext(Dispatchers.IO) {
                                                    SurahAudioPlayer.isSurahDownloaded(
                                                        context,
                                                        surahNumber,
                                                        prefs.reciterId,
                                                        detail.meta.ayahCount
                                                    )
                                                }
                                                val list = if (downloaded) {
                                                    (start..safeEnd).map { AyahAudio(it, "$surahNumber:$it", "") }
                                                } else {
                                                    QuranApi.ayahAudioList(prefs.reciterId, surahNumber)
                                                        .filter { it.ayahNumber in start..safeEnd }
                                                }
                                                check(list.isNotEmpty())
                                                player.playSurah(
                                                    surahNumber = surahNumber,
                                                    surahName = detail.meta.latinName,
                                                    reciterId = prefs.reciterId,
                                                    reciterName = Reciters.byId(prefs.reciterId).name,
                                                    ayahs = list,
                                                    startAyah = start,
                                                    useVerifiedDownload = downloaded
                                                )
                                                player.setRepeat(RepeatMode.SURAH)
                                            }.onFailure {
                                                snackbar.showSnackbar(
                                                    text.s(
                                                        "Audio belum dapat diputar. Periksa koneksi atau unduh audio terlebih dahulu.",
                                                        "Audio cannot be played. Check your connection or download the audio first."
                                                    )
                                                )
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(52.dp),
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.onBackground,
                                    contentColor = colors.background
                                )
                            ) {
                                Icon(
                                    painter = painterResource(if (playingThisRange && player.isPlaying) R.drawable.ic_pause else R.drawable.ic_play),
                                    contentDescription = null,
                                    modifier = Modifier.size(19.dp)
                                )
                                Spacer(Modifier.width(9.dp))
                                Text(if (playingThisRange && player.isPlaying) text.s("Jeda latihan", "Pause practice") else text.s("Putar rentang berulang", "Play range on repeat"))
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = { completed = (completed + 1).coerceAtMost(repetitions) },
                                enabled = completed < repetitions,
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                shape = CircleShape,
                                border = BorderStroke(1.dp, colors.onBackground.fade(.34f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = colors.onBackground,
                                    disabledContentColor = colors.onBackground.fade(.45f)
                                )
                            ) {
                                Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(if (completed >= repetitions) text.s("Target sesi tercapai", "Session target reached") else text.s("Selesai satu pengulangan", "Finish one repetition"))
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            val now = System.currentTimeMillis()
                            prefs.saveMemorization(
                                MemorizationEntry(
                                    surah = surahNumber,
                                    surahName = detail.meta.latinName,
                                    startAyah = start,
                                    endAyah = safeEnd,
                                    status = status,
                                    reviewAt = now + TimeUnit.DAYS.toMillis(status.intervalDays.toLong()),
                                    updatedAt = now
                                )
                            )
                            scope.launch { snackbar.showSnackbar(text.s("Jadwal murajaah tersimpan", "Review schedule saved")) }
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = CircleShape
                    ) {
                        Icon(painterResource(R.drawable.ic_bookmark), null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(text.s("Simpan sesi murajaah", "Save review session"))
                    }
                    Spacer(Modifier.height(28.dp))
                }

                if (section == MemorizationTab.SAVED) item(key = "saved-heading") {
                    EditorialHeading(
                        title = text.s("Daftar Hafalan", "Memorization list"),
                        subtitle = text.s("Ketuk untuk membuka kembali sesi", "Tap to reopen a session"),
                        trailing = { EditorialPill(text = prefs.memorizationEntries.size.toString()) }
                    )
                    Spacer(Modifier.height(12.dp))
                }

                if (section == MemorizationTab.SAVED && prefs.memorizationEntries.isEmpty()) {
                    item(key = "saved-empty") {
                        EmptyMemorizationCard()
                    }
                } else if (section == MemorizationTab.SAVED) {
                    items(prefs.memorizationEntries, key = { it.key }) { entry ->
                        SavedMemorizationCard(
                            entry = entry,
                            onOpen = { loadEntry(entry) },
                            onDelete = {
                                prefs.removeMemorization(entry.key)
                                scope.launch { snackbar.showSnackbar(text.s("Hafalan dihapus", "Memorization deleted")) }
                            }
                        )
                        Spacer(Modifier.height(9.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionEyebrow(label: String, subtitle: String) {
    val colors = MaterialTheme.colorScheme
    Text(
        label,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.3.sp,
        color = colors.onSurfaceVariant
    )
    Spacer(Modifier.height(3.dp))
    Text(subtitle, style = DisplaySerifStyle.copy(fontSize = 28.sp, lineHeight = 35.sp), color = colors.onBackground)
}

@Composable
private fun DueReviewCard(entries: List<MemorizationEntry>, onSelect: (MemorizationEntry) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    EditorialCard(
        radius = 26.dp,
        tint = 0.18f,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(vertical = 18.dp)) {
            Row(Modifier.padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(38.dp).background(colors.onBackground.fade(.12f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(painterResource(R.drawable.ic_schedule), null, Modifier.size(19.dp))
                }
                Spacer(Modifier.width(11.dp))
                Column(Modifier.weight(1f)) {
                    Text(text.s("Murajaah hari ini", "Review today"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(text.s("${entries.size} sesi siap diulang", "${entries.size} sessions ready to review"), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(10.dp))
            entries.forEachIndexed { index, entry ->
                if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 18.dp), color = colors.onBackground.fade(.1f))
                Surface(onClick = { onSelect(entry) }, color = Color.Transparent) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${entry.surahName} ${entry.startAyah}–${entry.endAyah}", fontWeight = FontWeight.Medium)
                            Text(entry.status.displayLabel(text.english), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        }
                        Text(text.s("Mulai", "Start"), style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.width(5.dp))
                        Icon(painterResource(R.drawable.ic_arrow_forward), null, Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun RangeLabel(label: String, value: Int, total: Int) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.weight(1f))
        Text("$value / $total", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PracticeToggle(label: String, hidden: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    EditorialCard(
        onClick = onClick,
        modifier = modifier,
        radius = 18.dp,
        tint = if (hidden) 0.24f else 0.06f
    ) {
        Row(Modifier.padding(horizontal = 13.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(8.dp).background(
                    if (hidden) colors.onBackground else colors.onSurfaceVariant,
                    CircleShape
                )
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(label, style = MaterialTheme.typography.labelLarge, color = colors.onBackground)
                Text(if (hidden) text.s("Disembunyikan", "Hidden") else text.s("Ditampilkan", "Shown"), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun PracticeAyahCard(
    ayah: Ayah,
    showArabic: Boolean,
    showTranslation: Boolean,
    onReveal: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    EditorialCard(
        onClick = onReveal,
        radius = 22.dp,
        tint = 0.08f,
        modifier = Modifier.fillMaxWidth().animateSectionSize()
    ) {
        Column(Modifier.padding(17.dp)) {
            Surface(
                shape = CircleShape,
                color = colors.onBackground.fade(.08f),
                border = BorderStroke(1.dp, colors.outlineVariant)
            ) {
                Text(
                    text.s("AYAT ${ayah.numberInSurah}", "VERSE ${ayah.numberInSurah}"),
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = .7.sp,
                    color = colors.onBackground
                )
            }
            Spacer(Modifier.height(12.dp))
            if (showArabic) {
                Text(
                    ayah.arabic,
                    fontFamily = ArabicFontFamily,
                    fontSize = 27.sp,
                    lineHeight = 50.sp,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                HiddenAnswer(text.s("Teks Arab disembunyikan", "Arabic text hidden"))
            }
            if (showTranslation) {
                Spacer(Modifier.height(9.dp))
                Text(ayah.translation, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            } else {
                Spacer(Modifier.height(9.dp))
                HiddenAnswer(text.s("Terjemahan disembunyikan", "Translation hidden"))
            }
        }
    }
}

@Composable
private fun HiddenAnswer(text: String) {
    val colors = MaterialTheme.colorScheme
    EditorialCard(
        radius = 13.dp,
        tint = 0.04f,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(text, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun QuizCard(
    currentAyah: Int,
    answer: String,
    answerVisible: Boolean,
    question: Int,
    total: Int,
    onToggleAnswer: () -> Unit,
    onNext: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    EditorialCard(
        radius = 24.dp,
        tint = 0.08f,
        modifier = Modifier.fillMaxWidth().animateSectionSize()
    ) {
        Column(Modifier.padding(17.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text.s("KUIS LANJUTKAN AYAT", "COMPLETE THE VERSE"), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Spacer(Modifier.weight(1f))
                Text("$question/$total", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
            Spacer(Modifier.height(10.dp))
            Text(text.s("Apa lanjutan setelah ayat $currentAyah?", "What comes after verse $currentAyah?"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            SectionVisibility(answerVisible) {
                Text(
                    answer,
                    fontFamily = ArabicFontFamily,
                    fontSize = 25.sp,
                    lineHeight = 46.sp,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth().padding(top = 13.dp)
                )
            }
            if (!answerVisible) {
                Spacer(Modifier.height(13.dp))
                HiddenAnswer(text.s("Ingat sebelum membuka jawaban", "Recall before revealing the answer"))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onToggleAnswer, modifier = Modifier.weight(1f), shape = CircleShape) {
                    Text(if (answerVisible) text.s("Tutup jawaban", "Hide answer") else text.s("Lihat jawaban", "Show answer"))
                }
                Button(onClick = onNext, modifier = Modifier.weight(1f), shape = CircleShape) {
                    Text(text.s("Berikutnya", "Next"))
                }
            }
        }
    }
}

@Composable
private fun SavedMemorizationCard(entry: MemorizationEntry, onOpen: () -> Unit, onDelete: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val days = TimeUnit.MILLISECONDS.toDays((entry.reviewAt - System.currentTimeMillis()).coerceAtLeast(0))
    EditorialCard(
        onClick = onOpen,
        radius = 20.dp,
        tint = 0.08f,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(start = 15.dp, end = 7.dp, top = 13.dp, bottom = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(42.dp).background(colors.onBackground, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(entry.surah.toString(), style = MaterialTheme.typography.labelLarge, color = colors.background)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("${entry.surahName} ${entry.startAyah}–${entry.endAyah}", fontWeight = FontWeight.SemiBold, color = colors.onBackground, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text.s(
                        "${entry.status.displayLabel(false)} · ${if (entry.reviewAt <= System.currentTimeMillis()) "Murajaah hari ini" else "$days hari lagi"}",
                        "${entry.status.displayLabel(true)} · ${if (entry.reviewAt <= System.currentTimeMillis()) "Review today" else "in $days days"}"
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                Icon(painterResource(R.drawable.ic_delete), text.s("Hapus hafalan", "Delete memorization"), tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun EmptyMemorizationCard() {
    val text = LocalAppText.current
    EmptyStatePanel(
        icon = R.drawable.ic_book_open,
        title = text.s("Belum ada hafalan tersimpan", "No saved memorization yet"),
        message = text.s("Susun sesi di atas lalu simpan jadwalnya.", "Build a session above and save its schedule.")
    )
}
