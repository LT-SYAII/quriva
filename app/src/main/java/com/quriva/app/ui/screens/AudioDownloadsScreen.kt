package com.quriva.app.ui.screens

import com.quriva.app.ui.components.LocalDockPadding
import com.quriva.app.ui.theme.fade

import android.os.StatFs
import com.quriva.app.ui.SectionVisibility
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.quriva.app.ui.listChangeMotion
import com.quriva.app.ui.animateSectionSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.quriva.app.R
import com.quriva.app.data.AppPreferences
import com.quriva.app.data.AudioDownloadWorker
import com.quriva.app.data.QuranRepository
import com.quriva.app.data.Reciters
import com.quriva.app.data.SurahAudioPlayer
import com.quriva.app.model.SurahMeta
import com.quriva.app.ui.components.EditorialHeading
import com.quriva.app.ui.components.EmptyStatePanel
import com.quriva.app.ui.components.EditorialPill
import com.quriva.app.ui.components.EditorialSearchField
import com.quriva.app.ui.components.EditorialCard
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.theme.DisplaySerifStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private enum class AudioFilter(val label: String, val labelEn: String) {
    ALL("Semua", "All"),
    OFFLINE("Tersimpan", "Saved"),
    QUEUE("Antrean", "Queue");

    fun label(english: Boolean): String = if (english) labelEn else label
}

private enum class AudioTab { LIBRARY, DOWNLOADS }

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun AudioDownloadsScreen(prefs: AppPreferences, onBack: () -> Unit) {
    val context = LocalContext.current
    val surahs = remember { QuranRepository.getSurahs(context) }
    val juzs = remember { QuranRepository.getJuzs(context) }
    val workManager = remember(context) { WorkManager.getInstance(context) }
    val workInfos by remember(workManager) {
        workManager.getWorkInfosForUniqueWorkFlow(AudioDownloadWorker.WORK_NAME)
    }.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    var refreshKey by remember { mutableIntStateOf(0) }
    var downloaded by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var usedBytes by remember { mutableStateOf(0L) }
    var freeBytes by remember { mutableStateOf(0L) }
    var tab by rememberSaveable { mutableStateOf(AudioTab.LIBRARY) }
    var selectedJuz by rememberSaveable { mutableIntStateOf(30) }
    var juzMenuOpen by remember { mutableStateOf(false) }
    var filter by rememberSaveable { mutableStateOf(AudioFilter.ALL) }
    var query by rememberSaveable { mutableStateOf("") }
    var selectionMode by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var confirmDelete by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current

    val activeInfos = remember(workInfos) {
        workInfos.filter { info ->
            info.state == WorkInfo.State.ENQUEUED ||
                info.state == WorkInfo.State.RUNNING ||
                info.state == WorkInfo.State.BLOCKED
        }
    }
    val activeBySurah = remember(activeInfos) {
        activeInfos.mapNotNull { info ->
            AudioDownloadWorker.surahFromTags(info.tags).takeIf { it in 1..114 }?.let { it to info }
        }.toMap()
    }

    LaunchedEffect(refreshKey, prefs.reciterId, workInfos) {
        val snapshot = withContext(Dispatchers.IO) {
            val complete = surahs.asSequence()
                .filter { SurahAudioPlayer.isSurahDownloaded(context, it.number, prefs.reciterId, it.ayahCount) }
                .map { it.number }
                .toSet()
            val directory = SurahAudioPlayer.audioDir(context)
            val size = directory.walkTopDown().filter { it.isFile }.sumOf { it.length() }
            val free = runCatching { StatFs(context.filesDir.absolutePath).availableBytes }.getOrDefault(0L)
            Triple(complete, size, free)
        }
        downloaded = snapshot.first
        usedBytes = snapshot.second
        freeBytes = snapshot.third
    }

    val visible = remember(surahs, downloaded, activeBySurah, filter, query) {
        surahs.filter { surah ->
            val matchesFilter = when (filter) {
                AudioFilter.ALL -> true
                AudioFilter.OFFLINE -> surah.number in downloaded
                AudioFilter.QUEUE -> surah.number in activeBySurah
            }
            val matchesQuery = query.isBlank() ||
                surah.latinName.contains(query.trim(), ignoreCase = true) ||
                surah.number.toString() == query.trim()
            matchesFilter && matchesQuery
        }
    }

    fun enqueue(surah: SurahMeta) {
        if (surah.number in activeBySurah || surah.number in downloaded) return
        AudioDownloadWorker.enqueue(
            context = context,
            surah = surah.number,
            name = surah.latinName,
            count = surah.ayahCount,
            reciter = prefs.reciterId,
            wifiOnly = prefs.audioWifiOnly
        )
        scope.launch { snackbar.showSnackbar(text.s("${surah.latinName} ditambahkan ke antrean", "${surah.latinName} added to the queue")) }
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
                    FeatureArea.LISTEN,
                    title = text.s("Audio Offline", "Offline audio"),
                    subtitle = text.s("Kelola unduhan murottal", "Manage recitation downloads"),
                    onBack = onBack
                )
            }
        ) { padding ->
            SectionedList(
                tabs = listOf(AudioTab.LIBRARY to text.s("Pustaka", "Library"), AudioTab.DOWNLOADS to text.s("Unduhan", "Downloads")),
                selected = tab, onSelect = { tab = it }, modifier = Modifier.padding(top = padding.calculateTopPadding())
            ) { section ->
                if (section == AudioTab.DOWNLOADS) item(key = "summary") {
                    AudioStorageHero(
                        downloadedCount = downloaded.size,
                        usedBytes = usedBytes,
                        freeBytes = freeBytes,
                        activeCount = activeInfos.size,
                        reciter = Reciters.byId(prefs.reciterId).name
                    )
                    Spacer(Modifier.height(14.dp))
                }

                if (section == AudioTab.DOWNLOADS) item(key = "queue-controls") {
                    EditorialCard(
                        radius = 24.dp,
                        tint = 0.10f,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier.size(40.dp).background(colors.background, RoundedCornerShape(13.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(painterResource(R.drawable.ic_headphones), null, Modifier.size(19.dp))
                                }
                                Spacer(Modifier.width(11.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(text.s("Unduh satu juz", "Download one juz"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                                    Text(text.s("Surah terkait ditambahkan berurutan", "Included surahs are queued in order"), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            ExposedDropdownMenuBox(
                                expanded = juzMenuOpen,
                                onExpandedChange = { juzMenuOpen = it }
                            ) {
                                OutlinedTextField(
                                    value = "Juz $selectedJuz",
                                    onValueChange = {},
                                    readOnly = true,
                                    singleLine = true,
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(juzMenuOpen) },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.menuAnchor().fillMaxWidth()
                                )
                                ExposedDropdownMenu(
                                    expanded = juzMenuOpen,
                                    onDismissRequest = { juzMenuOpen = false }
                                ) {
                                    juzs.forEach { juz ->
                                        DropdownMenuItem(
                                            text = { Text("Juz ${juz.number}") },
                                            onClick = {
                                                selectedJuz = juz.number
                                                juzMenuOpen = false
                                            }
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(9.dp))
                            Button(
                                onClick = {
                                    val juz = juzs.first { it.number == selectedJuz }
                                    val targets = surahs.filter { it.number in juz.startSurah..juz.endSurah }
                                        .filterNot { it.number in activeBySurah || it.number in downloaded }
                                    targets.forEach(::enqueue)
                                    if (targets.isEmpty()) {
                                        scope.launch { snackbar.showSnackbar(text.s("Semua surah Juz $selectedJuz sudah tersimpan atau sedang diantrekan", "All surahs in Juz $selectedJuz are already saved or queued")) }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(50.dp),
                                shape = CircleShape
                            ) {
                                Icon(painterResource(R.drawable.ic_headphones), null, Modifier.size(17.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(text.s("Tambahkan Juz $selectedJuz", "Add Juz $selectedJuz"))
                            }
                            Spacer(Modifier.height(10.dp))
                            HorizontalDivider(color = colors.outlineVariant)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(text.s("Hanya melalui Wi-Fi", "Wi-Fi only"), style = MaterialTheme.typography.labelLarge)
                                    Text(text.s("Menghemat kuota seluler", "Save mobile data"), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                }
                                Switch(prefs.audioWifiOnly, prefs::updateAudioWifiOnly)
                            }
                            SectionVisibility(activeInfos.isNotEmpty()) {
                                TextButton(
                                    onClick = {
                                        AudioDownloadWorker.cancelAll(context)
                                        scope.launch { snackbar.showSnackbar(text.s("Antrean unduhan dibatalkan", "Download queue cancelled")) }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(text.s("Batalkan ${activeInfos.size} antrean", "Cancel ${activeInfos.size} queued items"))
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }

                if (section == AudioTab.LIBRARY) item(key = "library-heading") {
                    EditorialHeading(
                        title = text.s("Pustaka Audio", "Audio library"),
                        subtitle = text.s("Unduh per surah untuk didengar tanpa internet", "Download per surah to listen without internet"),
                        trailing = if (downloaded.isNotEmpty()) {
                            {
                                TextButton(onClick = {
                                    selectionMode = !selectionMode
                                    if (!selectionMode) selected = emptySet()
                                }) {
                                    Text(if (selectionMode) text.s("Selesai", "Done") else text.s("Pilih", "Select"))
                                }
                            }
                        } else null
                    )
                    Spacer(Modifier.height(10.dp))
                    EditorialSearchField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = text.s("Cari nama atau nomor surah", "Search surah name or number")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        AudioFilter.entries.forEach { item ->
                            EditorialPill(
                                text = item.label(text.english),
                                selected = filter == item,
                                onClick = { filter = item }
                            )
                        }
                    }
                    SectionVisibility(selectionMode) {
                        EditorialCard(
                            radius = 18.dp,
                            tint = 0.24f,
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                        ) {
                            Row(Modifier.padding(start = 15.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(text.s("${selected.size} dipilih", "${selected.size} selected"), style = MaterialTheme.typography.labelLarge, color = colors.onBackground, modifier = Modifier.weight(1f))
                                TextButton(onClick = {
                                    selected = if (selected.size == downloaded.size) emptySet() else downloaded
                                }) { Text(if (selected.size == downloaded.size) text.s("Batal pilih", "Deselect all") else text.s("Pilih semua", "Select all"), color = colors.onBackground) }
                                TextButton(onClick = { if (selected.isNotEmpty()) confirmDelete = true }) {
                                    Text(text.s("Hapus", "Delete"), color = colors.onBackground)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                if (section == AudioTab.LIBRARY && visible.isEmpty()) {
                    item(key = "empty") {
                        AudioEmptyState(filter = filter, query = query)
                    }
                } else if (section == AudioTab.LIBRARY) {
                    items(visible, key = { it.number }) { surah ->
                        val info = activeBySurah[surah.number]
                        AudioSurahCard(
                            surah = surah,
                            modifier = listChangeMotion().padding(bottom = 9.dp),
                            downloaded = surah.number in downloaded,
                            workInfo = info,
                            selectionMode = selectionMode,
                            selected = surah.number in selected,
                            onSelect = {
                                if (surah.number in downloaded) {
                                    selected = if (surah.number in selected) selected - surah.number else selected + surah.number
                                }
                            },
                            onDownload = { enqueue(surah) },
                            onDelete = {
                                SurahAudioPlayer.deleteSurahDownload(context, surah.number, prefs.reciterId)
                                refreshKey++
                                scope.launch { snackbar.showSnackbar(text.s("Audio ${surah.latinName} dihapus", "Audio ${surah.latinName} deleted")) }
                            }
                        )
                    }
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(text.s("Hapus audio terpilih?", "Delete selected audio?")) },
            text = { Text(text.s("${selected.size} surah akan dihapus dari penyimpanan perangkat.", "${selected.size} surahs will be removed from device storage.")) },
            confirmButton = {
                Button(onClick = {
                    selected.forEach { SurahAudioPlayer.deleteSurahDownload(context, it, prefs.reciterId) }
                    val count = selected.size
                    selected = emptySet()
                    selectionMode = false
                    confirmDelete = false
                    refreshKey++
                    scope.launch { snackbar.showSnackbar(text.s("$count audio surah dihapus", "$count surah audio deleted")) }
                }) { Text(text.s("Hapus", "Delete")) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(text.s("Batal", "Cancel")) } }
        )
    }
}

@Composable
private fun AudioStorageHero(
    downloadedCount: Int,
    usedBytes: Long,
    freeBytes: Long,
    activeCount: Int,
    reciter: String
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    EditorialCard(
        modifier = Modifier.fillMaxWidth(),
        radius = 28.dp,
        tint = 0.20f
    ) {
        Box(Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier.size(170.dp).align(Alignment.TopEnd).background(
                    androidx.compose.ui.graphics.Brush.radialGradient(
                        listOf(colors.onBackground.fade(.13f), Color.Transparent)
                    ),
                    CircleShape
                )
            )
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(43.dp).background(colors.onBackground.fade(.12f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(painterResource(R.drawable.ic_headphones), null, Modifier.size(21.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(text.s("Audio siap offline", "Audio ready offline"), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                        Text(text.s("$downloadedCount surah", "$downloadedCount surahs"), style = DisplaySerifStyle.copy(fontSize = 32.sp, lineHeight = 38.sp), color = colors.onBackground)
                    }
                    if (activeCount > 0) {
                        Surface(shape = CircleShape, color = colors.onBackground.fade(.12f)) {
                            Text(text.s("$activeCount antre", "$activeCount queued"), Modifier.padding(horizontal = 10.dp, vertical = 6.dp), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AudioMetric(text.s("Terpakai", "Used"), formatStorage(usedBytes), Modifier.weight(1f))
                    AudioMetric(text.s("Ruang kosong", "Free space"), formatStorage(freeBytes), Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                Text(text.s("Qari · $reciter", "Reciter · $reciter"), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun AudioMetric(label: String, value: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    EditorialCard(modifier = modifier, radius = 15.dp, tint = 0.06f) {
        Column(Modifier.padding(11.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun AudioSurahCard(
    surah: SurahMeta,
    modifier: Modifier,
    downloaded: Boolean,
    workInfo: WorkInfo?,
    selectionMode: Boolean,
    selected: Boolean,
    onSelect: () -> Unit,
    onDownload: () -> Unit,
    onDelete: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val progress = workInfo?.progress?.getInt("progress", 0) ?: 0
    val running = workInfo?.state == WorkInfo.State.RUNNING
    val waiting = workInfo != null && !running
    EditorialCard(
        onClick = {
            if (selectionMode) onSelect()
            else if (!downloaded && workInfo == null) onDownload()
        },
        radius = 20.dp,
        tint = if (selected) 0.24f else 0.06f,
        modifier = modifier.fillMaxWidth().animateSectionSize()
    ) {
        Column {
            Row(Modifier.padding(start = 14.dp, end = 7.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(43.dp).background(
                        colors.onBackground.fade(.10f),
                        RoundedCornerShape(14.dp)
                    ),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(painterResource(R.drawable.ic_check), null, Modifier.size(18.dp))
                    } else {
                        Text(surah.number.toString(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(surah.latinName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
                    Text(
                        when {
                            downloaded -> text.s("${surah.ayahCount} ayat · tersedia offline", "${surah.ayahCount} verses · available offline")
                            running -> text.s("Mengunduh · $progress%", "Downloading · $progress%")
                            waiting -> text.s("Menunggu giliran", "Waiting in queue")
                            else -> text.s("${surah.ayahCount} ayat · belum diunduh", "${surah.ayahCount} verses · not downloaded")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
                if (!selectionMode) {
                    when {
                        downloaded -> IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                            Icon(painterResource(R.drawable.ic_delete), text.s("Hapus audio", "Delete audio"), tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        }
                        workInfo != null -> Surface(shape = CircleShape, color = colors.background) {
                            Text(
                                if (running) "$progress%" else text.s("Antre", "Queued"),
                                Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        else -> IconButton(onClick = onDownload, modifier = Modifier.size(48.dp)) {
                            Icon(painterResource(R.drawable.ic_headphones), text.s("Unduh ${surah.latinName}", "Download ${surah.latinName}"), Modifier.size(19.dp))
                        }
                    }
                }
            }
            if (workInfo != null) {
                LinearProgressIndicator(
                    progress = { if (running) progress / 100f else 0f },
                    modifier = Modifier.fillMaxWidth().height(3.dp),
                    color = colors.onBackground,
                    trackColor = colors.outlineVariant
                )
            }
        }
    }
}

@Composable
private fun AudioEmptyState(filter: AudioFilter, query: String) {
    val text = LocalAppText.current
    EmptyStatePanel(
        icon = R.drawable.ic_headphones,
        title = when {
            query.isNotBlank() -> text.s("Surah tidak ditemukan", "Surah not found")
            filter == AudioFilter.OFFLINE -> text.s("Belum ada audio tersimpan", "No saved audio yet")
            filter == AudioFilter.QUEUE -> text.s("Antrean masih kosong", "Queue is still empty")
            else -> text.s("Tidak ada audio", "No audio")
        },
        message = if (filter == AudioFilter.QUEUE) {
            text.s("Pilih surah untuk mulai mengunduh.", "Pick a surah to start downloading.")
        } else {
            text.s("Coba ubah pencarian atau filter.", "Try changing the search or filter.")
        },
        modifier = Modifier.padding(top = 8.dp)
    )
}

private fun formatStorage(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> "%.1f GB".format(Locale.US, bytes / 1_073_741_824f)
    bytes >= 1024L * 1024L -> "%.1f MB".format(Locale.US, bytes / 1_048_576f)
    bytes >= 1024L -> "${bytes / 1024} KB"
    else -> "$bytes B"
}
