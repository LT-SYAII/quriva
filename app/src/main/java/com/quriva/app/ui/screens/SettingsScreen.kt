package com.quriva.app.ui.screens

import android.Manifest
import android.app.Activity
import android.app.TimePickerDialog
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.quriva.app.BuildConfig
import com.quriva.app.R
import com.quriva.app.data.AppPreferences
import com.quriva.app.data.AppUpdateInfo
import com.quriva.app.data.BackupRepository
import com.quriva.app.data.NotificationAccess
import com.quriva.app.data.NotificationCenter
import com.quriva.app.data.ReminderScheduler
import com.quriva.app.data.Translations
import com.quriva.app.data.UpdateCheckResult
import com.quriva.app.data.UpdateRepository
import com.quriva.app.ui.components.EditorialCard
import com.quriva.app.ui.components.EditorialHeading
import com.quriva.app.ui.components.EditorialPill
import com.quriva.app.ui.components.LocalDockPadding
import com.quriva.app.ui.theme.ArabicFontFamily
import com.quriva.app.ui.theme.fade
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val PREVIEW_BISMILLAH = "بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ"

private enum class NotificationPermissionAction { ENABLE_REMINDER, SEND_TEST }

@Composable
fun SettingsScreen(
    prefs: AppPreferences,
    onUpdateFound: (AppUpdateInfo) -> Unit,
    onBack: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var checkingUpdate by remember { mutableStateOf(false) }
    var updateStatus by remember { mutableStateOf<String?>(null) }
    var notificationStatus by remember { mutableStateOf<String?>(null) }
    var backupStatus by remember { mutableStateOf<String?>(null) }
    var notificationAccess by remember { mutableStateOf(NotificationCenter.access(context)) }
    var updateNotificationAccess by remember {
        mutableStateOf(NotificationCenter.access(context, NotificationCenter.UPDATE_CHANNEL_ID))
    }
    var permissionAction by remember { mutableStateOf<NotificationPermissionAction?>(null) }
    val currentVersion = remember { UpdateRepository.currentVersionName(context) }
    val lifecycleOwner = LocalLifecycleOwner.current

    val exportJson = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        backupStatus = if (
            uri != null && runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(prefs.exportUserData().toByteArray())
                }
            }.isSuccess
        ) "Backup JSON tersimpan." else "Backup gagal disimpan."
    }
    val exportComplete = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        backupStatus = if (
            uri != null && runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(prefs.exportCompleteBackup().toByteArray())
                }
            }.isSuccess
        ) "Backup lengkap tersimpan." else "Backup gagal disimpan."
    }
    val exportPdf = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        backupStatus = if (
            uri != null && runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    BackupRepository.writePdf(it, prefs)
                }
            }.isSuccess
        ) "PDF tersimpan." else "PDF gagal dibuat."
    }
    val importJson = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        backupStatus = if (
            uri != null && runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                    prefs.importUserData(it.readText())
                } ?: false
            }.getOrDefault(false)
        ) "Backup berhasil dipulihkan." else "Berkas backup tidak valid."
    }
    val importComplete = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val restored = uri != null && runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                prefs.importCompleteBackup(it.readText())
            } ?: false
        }.getOrDefault(false)
        backupStatus = if (restored) {
            "Backup lengkap dipulihkan. Aplikasi dimuat ulang."
        } else {
            "Backup lengkap tidak valid."
        }
        if (restored) context.findActivity()?.recreate()
    }

    LaunchedEffect(Unit) {
        NotificationCenter.createChannels(context)
        notificationAccess = NotificationCenter.access(context)
        updateNotificationAccess = NotificationCenter.access(
            context,
            NotificationCenter.UPDATE_CHANNEL_ID
        )
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationAccess = NotificationCenter.access(context)
                updateNotificationAccess = NotificationCenter.access(
                    context,
                    NotificationCenter.UPDATE_CHANNEL_ID
                )
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val action = permissionAction
        permissionAction = null
        notificationAccess = NotificationCenter.access(context)
        updateNotificationAccess = NotificationCenter.access(
            context,
            NotificationCenter.UPDATE_CHANNEL_ID
        )
        if (granted) {
            when (action) {
                NotificationPermissionAction.ENABLE_REMINDER -> {
                    prefs.updateReminder(true)
                    ReminderScheduler.schedule(context, prefs.reminderHour, prefs.reminderMinute)
                    notificationStatus = "Pengingat harian berhasil diaktifkan."
                }
                NotificationPermissionAction.SEND_TEST -> {
                    notificationStatus = if (NotificationCenter.notifyDaily(context, test = true)) {
                        "Notifikasi uji dikirim. Jika tidak terlihat, periksa mode Jangan Ganggu atau pembatasan baterai."
                    } else {
                        "Notifikasi masih diblokir oleh sistem."
                    }
                }
                null -> Unit
            }
        } else {
            if (action == NotificationPermissionAction.ENABLE_REMINDER) {
                prefs.updateReminder(false)
                ReminderScheduler.cancel(context)
            }
            notificationStatus = "Izin notifikasi ditolak. Buka pengaturan Android untuk mengaktifkannya."
        }
    }

    fun toggleReminder() {
        if (prefs.reminderEnabled) {
            prefs.updateReminder(false)
            ReminderScheduler.cancel(context)
            notificationStatus = "Pengingat harian dinonaktifkan."
        } else {
            notificationAccess = NotificationCenter.access(context)
            when (notificationAccess) {
                NotificationAccess.GRANTED -> {
                    prefs.updateReminder(true)
                    ReminderScheduler.schedule(context, prefs.reminderHour, prefs.reminderMinute)
                    notificationStatus = "Pengingat harian berhasil diaktifkan."
                }
                NotificationAccess.PERMISSION_MISSING -> {
                    permissionAction = NotificationPermissionAction.ENABLE_REMINDER
                    prefs.markNotificationPermissionAsked()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                NotificationAccess.APP_BLOCKED,
                NotificationAccess.CHANNEL_BLOCKED -> {
                    notificationStatus = "Notifikasi diblokir. Aktifkan kembali melalui pengaturan Android."
                    NotificationCenter.openSettings(context)
                }
            }
        }
    }

    fun sendTestNotification() {
        notificationAccess = NotificationCenter.access(context)
        when (notificationAccess) {
            NotificationAccess.GRANTED -> {
                notificationStatus = if (NotificationCenter.notifyDaily(context, test = true)) {
                    "Notifikasi uji dikirim. Jika tidak terlihat, periksa mode Jangan Ganggu atau pembatasan baterai."
                } else {
                    "Notifikasi uji gagal dikirim."
                }
            }
            NotificationAccess.PERMISSION_MISSING -> {
                permissionAction = NotificationPermissionAction.SEND_TEST
                prefs.markNotificationPermissionAsked()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
            NotificationAccess.APP_BLOCKED,
            NotificationAccess.CHANNEL_BLOCKED -> {
                notificationStatus = "Notifikasi diblokir. Periksa pengaturan Android."
                NotificationCenter.openSettings(context)
            }
        }
    }

    fun pickReminderTime() {
        TimePickerDialog(
            context,
            { _, hour, minute ->
                prefs.updateReminder(prefs.reminderEnabled, hour, minute)
                if (prefs.reminderEnabled) {
                    ReminderScheduler.schedule(context, hour, minute)
                }
            },
            prefs.reminderHour,
            prefs.reminderMinute,
            true
        ).show()
    }

    fun checkUpdateNow() {
        if (checkingUpdate) return
        checkingUpdate = true
        updateStatus = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                UpdateRepository.checkForUpdate(context, force = true)
            }
            prefs.markUpdateChecked()
            checkingUpdate = false
            when (result) {
                is UpdateCheckResult.UpToDate -> {
                    updateStatus = "Kamu sudah menggunakan versi terbaru (v$currentVersion)."
                }
                is UpdateCheckResult.Available -> {
                    updateStatus = "Pembaruan ${result.info.tagName} tersedia."
                    onUpdateFound(result.info)
                }
                is UpdateCheckResult.Error -> {
                    updateStatus = result.message
                }
            }
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = colors.background.fade(0f)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        androidx.compose.foundation.layout.WindowInsetsSides.Top +
                            androidx.compose.foundation.layout.WindowInsetsSides.Horizontal
                    )
                )
        ) {
            FeatureTopBar(
                title = "Pengaturan aplikasi",
                subtitle = "Bacaan, tampilan, pengingat, dan backup",
                onBack = onBack
            )

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 20.dp,
                    end = 20.dp,
                    top = 8.dp,
                    bottom = LocalDockPadding.current
                )
            ) {
                item(key = "hero") {
                    EditorialCard(radius = 26.dp, tint = 0.18f) {
                        Row(
                            modifier = Modifier.padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = colors.onSurface.fade(0.08f)
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_tune),
                                    contentDescription = null,
                                    tint = colors.onSurface,
                                    modifier = Modifier.padding(12.dp).size(21.dp)
                                )
                            }
                            Spacer(Modifier.width(13.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Sesuaikan Quriva",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onSurface
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    "Perubahan langsung tersimpan di perangkat ini.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                }

                item(key = "appearance-heading") {
                    EditorialHeading(
                        title = "Tampilan",
                        subtitle = "Mode warna dan kenyamanan membaca"
                    )
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "theme") {
                    SettingsCard(title = "Mode tampilan") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "system" to "Sistem",
                                "light" to "Terang",
                                "dark" to "Gelap"
                            ).forEach { (value, label) ->
                                EditorialPill(
                                    text = label,
                                    selected = prefs.themeMode == value,
                                    onClick = { prefs.updateThemeMode(value) }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "reading-heading") {
                    Spacer(Modifier.height(12.dp))
                    EditorialHeading(
                        title = "Bacaan",
                        subtitle = "Ukuran teks dan tampilan ayat"
                    )
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "reading-sizes") {
                    SettingsCard(title = "Ukuran teks") {
                        SettingValueRow(
                            title = "Teks Arab",
                            value = "${prefs.arabicSize.roundToInt()} sp"
                        )
                        Slider(
                            value = prefs.arabicSize,
                            onValueChange = { prefs.updateArabicSize(it) },
                            valueRange = 20f..44f
                        )
                        Spacer(Modifier.height(6.dp))
                        SettingValueRow(
                            title = "Terjemahan",
                            value = "${prefs.translationSize.roundToInt()} sp"
                        )
                        Slider(
                            value = prefs.translationSize,
                            onValueChange = { prefs.updateTranslationSize(it) },
                            valueRange = 12f..24f
                        )
                        Spacer(Modifier.height(6.dp))
                        SettingValueRow(
                            title = "Jarak baris Arab",
                            value = "%.1f×".format(prefs.arabicLineSpacing)
                        )
                        Slider(
                            value = prefs.arabicLineSpacing,
                            onValueChange = { prefs.updateAccessibility(lineSpacing = it) },
                            valueRange = 1.5f..2.5f,
                            steps = 4
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "translation") {
                    SettingsCard(title = "Terjemahan") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Translations.all.forEach { option ->
                                EditorialPill(
                                    text = option.name,
                                    selected = prefs.translationId == option.id,
                                    onClick = { prefs.updateTranslation(option.id) }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (prefs.translationId == 33) {
                                "Terjemahan Kemenag RI tersedia offline."
                            } else {
                                "Terjemahan tambahan diambil online saat membaca. Kemenag RI tetap menjadi cadangan offline."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        SettingsSwitchRow(
                            title = "Tampilkan terjemahan",
                            subtitle = "Sembunyikan untuk mode fokus teks Arab",
                            checked = prefs.showTranslation,
                            onCheckedChange = { prefs.updateShowTranslation(it) }
                        )
                        SettingsSwitchRow(
                            title = "Tajwid berwarna",
                            subtitle = "Warna hukum tajwid pada teks Arab",
                            checked = prefs.showTajweed,
                            onCheckedChange = { prefs.updateShowTajweed(it) }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "reading-toggles") {
                    SettingsCard(title = "Tampilan bacaan") {
                        SettingsSwitchRow(
                            title = "Kata per kata",
                            subtitle = "Terjemahan tiap kata di bawah ayat",
                            checked = prefs.showWordByWord,
                            onCheckedChange = { prefs.updateShowWordByWord(it) }
                        )
                        SettingsSwitchRow(
                            title = "Transliterasi Latin",
                            subtitle = "Tampilkan transliterasi per kata",
                            checked = prefs.showTransliteration,
                            onCheckedChange = { prefs.updateShowTransliteration(it) }
                        )
                        SettingsSwitchRow(
                            title = "Audio per ayat",
                            subtitle = "Putar per ayat untuk sorot dan lompat ayat",
                            checked = prefs.ayahAudioMode,
                            onCheckedChange = { prefs.updateAyahAudioMode(it) }
                        )
                        SettingsSwitchRow(
                            title = "Ikuti ayat diputar",
                            subtitle = "Gulir otomatis ke ayat yang sedang dibaca",
                            checked = prefs.autoScrollAudio,
                            onCheckedChange = { prefs.updateAutoScrollAudio(it) }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "preview") {
                    PreviewCard(prefs)
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "accessibility-heading") {
                    Spacer(Modifier.height(12.dp))
                    EditorialHeading(
                        title = "Aksesibilitas",
                        subtitle = "Kenyamanan tampilan dan kontrol"
                    )
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "accessibility") {
                    SettingsCard(title = "Preferensi aksesibilitas") {
                        SettingsSwitchRow(
                            title = "Kontras tinggi",
                            subtitle = "Garis dan permukaan lebih tegas",
                            checked = prefs.highContrast,
                            onCheckedChange = { prefs.updateAccessibility(highContrast = it) }
                        )
                        SettingsSwitchRow(
                            title = "Kontrol besar",
                            subtitle = "Teks dan tombol lebih mudah dijangkau",
                            checked = prefs.largeControls,
                            onCheckedChange = { prefs.updateAccessibility(largeControls = it) }
                        )
                        SettingsSwitchRow(
                            title = "Kurangi animasi",
                            subtitle = "Transisi dibuat langsung tanpa gerak",
                            checked = prefs.reduceMotion,
                            onCheckedChange = { prefs.updateAccessibility(reduceMotion = it) }
                        )
                        SettingsSwitchRow(
                            title = "Layar tetap menyala",
                            subtitle = "Cocok untuk membaca dan dzikir",
                            checked = prefs.keepScreenOn,
                            onCheckedChange = { prefs.updateAccessibility(keepScreenOn = it) }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "reminder-heading") {
                    Spacer(Modifier.height(12.dp))
                    EditorialHeading(
                        title = "Pengingat harian",
                        subtitle = "Jadwal notifikasi membaca Al-Qur'an"
                    )
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "reminder") {
                    SettingsCard(title = "Notifikasi baca harian") {
                        SettingsSwitchRow(
                            title = "Aktifkan pengingat",
                            subtitle = if (prefs.reminderEnabled) {
                                "Dijadwalkan setiap hari sekitar pukul %02d:%02d".format(
                                    prefs.reminderHour,
                                    prefs.reminderMinute
                                )
                            } else {
                                "Kirim pengingat harian untuk membaca Al-Qur'an"
                            },
                            checked = prefs.reminderEnabled,
                            onCheckedChange = { toggleReminder() }
                        )
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            onClick = { pickReminderTime() },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    painter = painterResource(R.drawable.ic_schedule),
                                    contentDescription = null,
                                    tint = colors.onSurface,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        "Waktu pengingat",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.onSurface
                                    )
                                    Text(
                                        "Ketuk untuk mengubah jam",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                                Text(
                                    "%02d:%02d".format(prefs.reminderHour, prefs.reminderMinute),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onSurface
                                )
                            }
                        }
                        if (prefs.reminderEnabled) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Jadwal disimpan oleh sistem dan dipulihkan otomatis setelah perangkat dinyalakan ulang.",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                        if (notificationAccess != NotificationAccess.GRANTED) {
                            Spacer(Modifier.height(10.dp))
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                color = colors.surface,
                                border = BorderStroke(1.dp, colors.outlineVariant)
                            ) {
                                Column(Modifier.padding(14.dp)) {
                                    Text(
                                        when (notificationAccess) {
                                            NotificationAccess.PERMISSION_MISSING -> "Izin notifikasi belum diberikan."
                                            NotificationAccess.APP_BLOCKED -> "Semua notifikasi Quriva diblokir oleh Android."
                                            NotificationAccess.CHANNEL_BLOCKED -> "Channel pengingat Quriva dinonaktifkan."
                                            NotificationAccess.GRANTED -> ""
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurface
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    TextButton(
                                        onClick = { NotificationCenter.openSettings(context) }
                                    ) {
                                        Text("Buka pengaturan notifikasi")
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = { sendTestNotification() },
                            modifier = Modifier.fillMaxWidth(),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, colors.outlineVariant),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = colors.onSurface
                            )
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_notification),
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Kirim notifikasi uji")
                        }
                        if (!notificationStatus.isNullOrBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                notificationStatus.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "language-heading") {
                    Spacer(Modifier.height(12.dp))
                    EditorialHeading(
                        title = "Bahasa",
                        subtitle = "Bahasa antarmuka aplikasi"
                    )
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "language") {
                    SettingsCard(title = "Bahasa antarmuka") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "system" to "Sistem",
                                "id" to "Indonesia",
                                "en" to "English"
                            ).forEach { (value, label) ->
                                EditorialPill(
                                    text = label,
                                    selected = prefs.uiLanguage == value,
                                    onClick = { prefs.updateUiLanguage(value) }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "audio-heading") {
                    Spacer(Modifier.height(12.dp))
                    EditorialHeading(
                        title = "Audio",
                        subtitle = "Pengaturan unduhan murottal"
                    )
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "audio") {
                    SettingsCard(title = "Unduhan audio") {
                        SettingsSwitchRow(
                            title = "Hanya lewat Wi-Fi",
                            subtitle = "Hemat kuota seluler saat mengunduh",
                            checked = prefs.audioWifiOnly,
                            onCheckedChange = { prefs.updateAudioWifiOnly(it) }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "backup-heading") {
                    Spacer(Modifier.height(12.dp))
                    EditorialHeading(
                        title = "Backup & ekspor",
                        subtitle = "Simpan bookmark, catatan, dan pengaturan"
                    )
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "backup") {
                    SettingsCard(title = "Data aplikasi") {
                        BackupButton("Backup JSON") {
                            exportJson.launch("Quriva-backup.json")
                        }
                        Spacer(Modifier.height(8.dp))
                        BackupButton("Ekspor PDF") {
                            exportPdf.launch("Quriva-catatan.pdf")
                        }
                        Spacer(Modifier.height(8.dp))
                        BackupButton("Pulihkan backup JSON") {
                            importJson.launch(arrayOf("application/json", "text/plain"))
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { exportComplete.launch("Quriva-backup-lengkap.json") },
                            modifier = Modifier.fillMaxWidth(),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.onSurface,
                                contentColor = colors.surface
                            )
                        ) {
                            Text("Backup lengkap")
                        }
                        Spacer(Modifier.height(8.dp))
                        BackupButton("Pulihkan backup lengkap") {
                            importComplete.launch(arrayOf("application/json", "text/plain"))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "Backup lengkap mencakup seluruh pengaturan dan progres. Audio/cache tidak ikut disalin.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                        if (!backupStatus.isNullOrBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                backupStatus.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurface
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "about-heading") {
                    Spacer(Modifier.height(12.dp))
                    EditorialHeading(
                        title = "Tentang",
                        subtitle = "Informasi aplikasi dan pembaruan"
                    )
                    Spacer(Modifier.height(10.dp))
                }

                item(key = "about") {
                    SettingsCard(title = "Quriva") {
                        InfoRow("Versi", "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                        InfoRow("Paket", context.packageName)
                        InfoRow("Pembuat", "Bang syaii")
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "Aplikasi Al-Qur'an sederhana untuk membaca, mendengar, dan menjaga kebiasaan tilawah harian.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { checkUpdateNow() },
                            modifier = Modifier.fillMaxWidth(),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, colors.outlineVariant),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = colors.onSurface
                            ),
                            enabled = !checkingUpdate
                        ) {
                            if (checkingUpdate) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.onSurface
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Memeriksa…")
                            } else {
                                Icon(
                                    painter = painterResource(R.drawable.ic_arrow_forward),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Periksa pembaruan")
                            }
                        }
                        if (!updateStatus.isNullOrBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                updateStatus.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                        if (updateNotificationAccess != NotificationAccess.GRANTED) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Notifikasi pembaruan sedang diblokir oleh Android.",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurface
                            )
                            TextButton(
                                onClick = {
                                    NotificationCenter.openSettings(
                                        context,
                                        NotificationCenter.UPDATE_CHANNEL_ID
                                    )
                                }
                            ) {
                                Text("Periksa channel pembaruan")
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Pembaruan diperiksa otomatis saat aplikasi dibuka. APK terbaru dapat diunduh dan dipasang langsung dari aplikasi.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.parse("package:${context.packageName}")
                                )
                                context.startActivity(intent)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = CircleShape,
                            border = BorderStroke(1.dp, colors.outlineVariant),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = colors.onSurface
                            )
                        ) {
                            Text("Buka pengaturan Android")
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    EditorialCard(radius = 22.dp) {
        Column(Modifier.padding(16.dp)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface
            )
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = colors.onSurface
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingValueRow(title: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurface,
            modifier = Modifier.weight(1f)
        )
        Text(
            value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurfaceVariant
        )
    }
}

@Composable
private fun BackupButton(label: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = CircleShape,
        border = BorderStroke(1.dp, colors.outlineVariant),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onSurface)
    ) {
        Text(label)
    }
}

@Composable
private fun PreviewCard(prefs: AppPreferences) {
    val colors = MaterialTheme.colorScheme
    EditorialCard(radius = 22.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            androidx.compose.runtime.CompositionLocalProvider(
                LocalLayoutDirection provides LayoutDirection.Rtl
            ) {
                Text(
                    text = PREVIEW_BISMILLAH,
                    fontFamily = ArabicFontFamily,
                    fontSize = prefs.arabicSize.sp,
                    lineHeight = (prefs.arabicSize * prefs.arabicLineSpacing).sp,
                    color = colors.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (prefs.showTranslation) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Dengan nama Allah Yang Maha Pengasih, Maha Penyayang.",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = prefs.translationSize.sp,
                        lineHeight = (prefs.translationSize * 1.6f).sp
                    ),
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = colors.onSurface
        )
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}