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
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.platform.LocalUriHandler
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
import com.quriva.app.ui.island.OverlayPermission
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.SectionVisibility
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import com.quriva.app.ui.animateSectionSize
import com.quriva.app.ui.localizeErrorMessage
import com.quriva.app.ui.theme.ArabicFontFamily
import com.quriva.app.ui.theme.fade
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private const val PREVIEW_BISMILLAH = "بِسْمِ ٱللَّهِ ٱلرَّحْمَـٰنِ ٱلرَّحِيمِ"
private const val KOFI_URL = "https://ko-fi.com/quriva_official"

private enum class NotificationPermissionAction { ENABLE_REMINDER, SEND_TEST }

private enum class SettingsTab { READING, DISPLAY, AUDIO, REMINDERS, APP }

@Composable
fun SettingsScreen(
    prefs: AppPreferences,
    onUpdateFound: (AppUpdateInfo) -> Unit,
    onBack: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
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
    var overlayGranted by remember { mutableStateOf(OverlayPermission.canDraw(context)) }
    var overlayDenied by remember { mutableStateOf(false) }
    var showOverlayOnboarding by remember { mutableStateOf(false) }
    var pendingOverlayEnable by remember { mutableStateOf(false) }
    val overlayLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        overlayGranted = OverlayPermission.canDraw(context)
        overlayDenied = !overlayGranted
        if (overlayGranted && pendingOverlayEnable) prefs.updateFloatingIslandEnabled(true)
        pendingOverlayEnable = false
    }

    val exportJson = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        backupStatus = if (
            uri != null && runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(prefs.exportUserData().toByteArray())
                }
            }.isSuccess
        ) text.s("Backup JSON tersimpan.", "JSON backup saved.") else text.s("Backup gagal disimpan.", "Failed to save backup.")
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
        ) text.s("Backup lengkap tersimpan.", "Full backup saved.") else text.s("Backup gagal disimpan.", "Failed to save backup.")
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
        ) text.s("PDF tersimpan.", "PDF saved.") else text.s("PDF gagal dibuat.", "Failed to create PDF.")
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
        ) text.s("Backup berhasil dipulihkan.", "Backup restored successfully.") else text.s("Berkas backup tidak valid.", "Invalid backup file.")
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
            text.s("Backup lengkap dipulihkan. Aplikasi dimuat ulang.", "Full backup restored. The app will reload.")
        } else {
            text.s("Backup lengkap tidak valid.", "Full backup is invalid.")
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
                overlayGranted = OverlayPermission.canDraw(context)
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
                    notificationStatus = text.s("Pengingat harian berhasil diaktifkan.", "Daily reminder enabled.")
                }
                NotificationPermissionAction.SEND_TEST -> {
                    notificationStatus = if (NotificationCenter.notifyDaily(context, test = true)) {
                        text.s("Notifikasi uji dikirim. Jika tidak terlihat, periksa mode Jangan Ganggu atau pembatasan baterai.", "Test notification sent. If you don't see it, check Do Not Disturb or battery restrictions.")
                    } else {
                        text.s("Notifikasi masih diblokir oleh sistem.", "Notifications are still blocked by the system.")
                    }
                }
                null -> Unit
            }
        } else {
            if (action == NotificationPermissionAction.ENABLE_REMINDER) {
                prefs.updateReminder(false)
                ReminderScheduler.cancel(context)
            }
            notificationStatus = text.s("Izin notifikasi ditolak. Buka pengaturan Android untuk mengaktifkannya.", "Notification permission denied. Open Android settings to enable it.")
        }
    }

    fun toggleReminder() {
        if (prefs.reminderEnabled) {
            prefs.updateReminder(false)
            ReminderScheduler.cancel(context)
            notificationStatus = text.s("Pengingat harian dinonaktifkan.", "Daily reminder disabled.")
        } else {
            notificationAccess = NotificationCenter.access(context)
            when (notificationAccess) {
                NotificationAccess.GRANTED -> {
                    prefs.updateReminder(true)
                    ReminderScheduler.schedule(context, prefs.reminderHour, prefs.reminderMinute)
                    notificationStatus = text.s("Pengingat harian berhasil diaktifkan.", "Daily reminder enabled.")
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
                    notificationStatus = text.s("Notifikasi diblokir. Aktifkan kembali melalui pengaturan Android.", "Notifications blocked. Re-enable them in Android settings.")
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
                    text.s("Notifikasi uji dikirim. Jika tidak terlihat, periksa mode Jangan Ganggu atau pembatasan baterai.", "Test notification sent. If you don't see it, check Do Not Disturb or battery restrictions.")
                } else {
                    text.s("Notifikasi uji gagal dikirim.", "Failed to send the test notification.")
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
                notificationStatus = text.s("Notifikasi diblokir. Periksa pengaturan Android.", "Notifications blocked. Check Android settings.")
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
                UpdateRepository.checkForUpdate(context, force = true, english = text.english)
            }
            prefs.markUpdateChecked()
            checkingUpdate = false
            when (result) {
                is UpdateCheckResult.UpToDate -> {
                    updateStatus = text.s("Kamu sudah menggunakan versi terbaru (v$currentVersion).", "You are on the latest version (v$currentVersion).")
                }
                is UpdateCheckResult.Available -> {
                    updateStatus = text.s("Pembaruan ${result.info.tagName} tersedia.", "Update ${result.info.tagName} is available.")
                    onUpdateFound(result.info)
                }
                is UpdateCheckResult.Error -> {
                    updateStatus = localizeErrorMessage(result.message, text.english)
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
                FeatureArea.APP,
                title = text.s("Pengaturan aplikasi", "App settings"),
                subtitle = text.s("Bacaan, tampilan, pengingat, dan backup", "Reading, display, reminders, and backup"),
                onBack = onBack
            )

            var tab by rememberSaveable { mutableStateOf(SettingsTab.READING) }
            SectionedList(
                tabs = listOf(
                    SettingsTab.READING to text.s("Bacaan", "Reading"),
                    SettingsTab.DISPLAY to text.s("Tampilan", "Display"),
                    SettingsTab.AUDIO to "Audio",
                    SettingsTab.REMINDERS to text.s("Pengingat", "Reminders"),
                    SettingsTab.APP to text.s("Aplikasi", "App")
                ),
                selected = tab, onSelect = { tab = it }
            ) { section ->
                if (section == SettingsTab.DISPLAY) item(key = "appearance-heading") {
                    EditorialHeading(
                        title = text.s("Tampilan", "Appearance"),
                        subtitle = text.s("Mode warna dan kenyamanan membaca", "Color mode and reading comfort")
                    )
                    Spacer(Modifier.height(10.dp))
                }

                if (section == SettingsTab.DISPLAY) item(key = "theme") {
                    SettingsCard(title = text.s("Mode tampilan", "Display mode")) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "system" to text.s("Sistem", "System"),
                                "light" to text.s("Terang", "Light"),
                                "dark" to text.s("Gelap", "Dark")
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

                if (section == SettingsTab.READING) item(key = "reading-heading") {
                    Spacer(Modifier.height(12.dp))
                    EditorialHeading(
                        title = text.s("Bacaan", "Reading"),
                        subtitle = text.s("Ukuran teks dan tampilan ayat", "Text size and verse display")
                    )
                    Spacer(Modifier.height(10.dp))
                }

                if (section == SettingsTab.READING) item(key = "reading-sizes") {
                    SettingsCard(title = text.s("Ukuran teks", "Text size")) {
                        SettingValueRow(
                            title = text.s("Teks Arab", "Arabic text"),
                            value = "${prefs.arabicSize.roundToInt()} sp"
                        )
                        Slider(
                            value = prefs.arabicSize,
                            onValueChange = { prefs.updateArabicSize(it) },
                            valueRange = 20f..44f
                        )
                        Spacer(Modifier.height(6.dp))
                        SettingValueRow(
                            title = text.s("Terjemahan", "Translation"),
                            value = "${prefs.translationSize.roundToInt()} sp"
                        )
                        Slider(
                            value = prefs.translationSize,
                            onValueChange = { prefs.updateTranslationSize(it) },
                            valueRange = 12f..24f
                        )
                        Spacer(Modifier.height(6.dp))
                        SettingValueRow(
                            title = text.s("Jarak baris Arab", "Arabic line spacing"),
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

                if (section == SettingsTab.READING) item(key = "translation") {
                    SettingsCard(title = text.s("Terjemahan", "Translation")) {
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
                                text.s("Terjemahan Kemenag RI tersedia offline.", "Kemenag RI translation is available offline.")
                            } else {
                                text.s(
                                    "Terjemahan tambahan diambil online saat membaca. Kemenag RI tetap menjadi cadangan offline.",
                                    "Additional translations are fetched online while reading. Kemenag RI remains available offline."
                                )
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        SettingsSwitchRow(
                            title = text.s("Tampilkan terjemahan", "Show translation"),
                            subtitle = text.s("Sembunyikan untuk mode fokus teks Arab", "Hide for Arabic-focused reading"),
                            checked = prefs.showTranslation,
                            onCheckedChange = { prefs.updateShowTranslation(it) }
                        )
                        SettingsSwitchRow(
                            title = text.s("Tajwid berwarna", "Color-coded tajweed"),
                            subtitle = text.s("Warna hukum tajwid pada teks Arab", "Color tajweed rules in Arabic text"),
                            checked = prefs.showTajweed,
                            onCheckedChange = { prefs.updateShowTajweed(it) }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }

                if (section == SettingsTab.READING) item(key = "reading-toggles") {
                    SettingsCard(title = text.s("Tampilan bacaan", "Reading display")) {
                        SettingsSwitchRow(
                            title = text.s("Kata per kata", "Word by word"),
                            subtitle = text.s("Terjemahan tiap kata di bawah ayat", "Translation for each word below the verse"),
                            checked = prefs.showWordByWord,
                            onCheckedChange = { prefs.updateShowWordByWord(it) }
                        )
                        SettingsSwitchRow(
                            title = text.s("Transliterasi Latin", "Latin transliteration"),
                            subtitle = text.s("Tampilkan transliterasi per kata", "Show transliteration for each word"),
                            checked = prefs.showTransliteration,
                            onCheckedChange = { prefs.updateShowTransliteration(it) }
                        )
                        SettingsSwitchRow(
                            title = text.s("Audio per ayat", "Audio per verse"),
                            subtitle = text.s("Putar per ayat untuk sorot dan lompat ayat", "Play by verse to highlight and skip verses"),
                            checked = prefs.ayahAudioMode,
                            onCheckedChange = { prefs.updateAyahAudioMode(it) }
                        )
                        SettingsSwitchRow(
                            title = text.s("Ikuti ayat diputar", "Follow played verse"),
                            subtitle = text.s("Gulir otomatis ke ayat yang sedang dibaca", "Auto-scroll to the verse being played"),
                            checked = prefs.autoScrollAudio,
                            onCheckedChange = { prefs.updateAutoScrollAudio(it) }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }

                if (section == SettingsTab.READING) item(key = "preview") {
                    PreviewCard(prefs)
                    Spacer(Modifier.height(10.dp))
                }

                if (section == SettingsTab.DISPLAY) item(key = "accessibility-heading") {
                    Spacer(Modifier.height(12.dp))
                    EditorialHeading(
                        title = text.s("Aksesibilitas", "Accessibility"),
                        subtitle = text.s("Kenyamanan tampilan dan kontrol", "Display and control comfort")
                    )
                    Spacer(Modifier.height(10.dp))
                }

                if (section == SettingsTab.DISPLAY) item(key = "accessibility") {
                    SettingsCard(title = text.s("Preferensi aksesibilitas", "Accessibility preferences")) {
                        SettingsSwitchRow(
                            title = text.s("Kontras tinggi", "High contrast"),
                            subtitle = text.s("Garis dan permukaan lebih tegas", "Stronger borders and surfaces"),
                            checked = prefs.highContrast,
                            onCheckedChange = { prefs.updateAccessibility(highContrast = it) }
                        )
                        SettingsSwitchRow(
                            title = text.s("Kontrol besar", "Large controls"),
                            subtitle = text.s("Teks dan tombol lebih mudah dijangkau", "Larger text and easier-to-reach buttons"),
                            checked = prefs.largeControls,
                            onCheckedChange = { prefs.updateAccessibility(largeControls = it) }
                        )
                        SettingsSwitchRow(
                            title = text.s("Kurangi animasi", "Reduce motion"),
                            subtitle = text.s("Transisi dibuat langsung tanpa gerak", "Transitions appear without motion"),
                            checked = prefs.reduceMotion,
                            onCheckedChange = { prefs.updateAccessibility(reduceMotion = it) }
                        )
                        SettingsSwitchRow(
                            title = text.s("Layar tetap menyala", "Keep screen on"),
                            subtitle = text.s("Cocok untuk membaca dan dzikir", "Useful for reading and dhikr"),
                            checked = prefs.keepScreenOn,
                            onCheckedChange = { prefs.updateAccessibility(keepScreenOn = it) }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }

                if (section == SettingsTab.REMINDERS) item(key = "reminder-heading") {
                    Spacer(Modifier.height(12.dp))
                    EditorialHeading(
                        title = text.s("Pengingat harian", "Daily reminder"),
                        subtitle = text.s("Jadwal notifikasi membaca Al-Qur'an", "Quran reading notification schedule")
                    )
                    Spacer(Modifier.height(10.dp))
                }

                if (section == SettingsTab.REMINDERS) item(key = "reminder") {
                    SettingsCard(title = text.s("Notifikasi baca harian", "Daily reading notifications")) {
                        SettingsSwitchRow(
                            title = text.s("Aktifkan pengingat", "Enable reminder"),
                            subtitle = if (prefs.reminderEnabled) {
                                text.s("Dijadwalkan setiap hari sekitar pukul %02d:%02d", "Scheduled daily at %02d:%02d").format(
                                    prefs.reminderHour,
                                    prefs.reminderMinute
                                )
                            } else {
                                text.s("Kirim pengingat harian untuk membaca Al-Qur'an", "Send a daily Quran reading reminder")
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
                                        text.s("Waktu pengingat", "Reminder time"),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.onSurface
                                    )
                                    Text(
                                        text.s("Ketuk untuk mengubah jam", "Tap to change the time"),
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
                                text.s(
                                    "Jadwal disimpan oleh sistem dan dipulihkan otomatis setelah perangkat dinyalakan ulang.",
                                    "The schedule is saved by the system and restored after your device restarts."
                                ),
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
                                            NotificationAccess.PERMISSION_MISSING -> text.s("Izin notifikasi belum diberikan.", "Notification permission has not been granted.")
                                            NotificationAccess.APP_BLOCKED -> text.s("Semua notifikasi Quriva diblokir oleh Android.", "All Quriva notifications are blocked by Android.")
                                            NotificationAccess.CHANNEL_BLOCKED -> text.s("Channel pengingat Quriva dinonaktifkan.", "Quriva's reminder channel is disabled.")
                                            NotificationAccess.GRANTED -> ""
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurface
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    TextButton(
                                        onClick = { NotificationCenter.openSettings(context) }
                                    ) {
                                        Text(text.s("Buka pengaturan notifikasi", "Open notification settings"))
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
                            Text(text.s("Kirim notifikasi uji", "Send test notification"))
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

                if (section == SettingsTab.DISPLAY) item(key = "language-heading") {
                    Spacer(Modifier.height(12.dp))
                    EditorialHeading(
                        title = text.s("Bahasa", "Language"),
                        subtitle = text.s("Bahasa antarmuka aplikasi", "App interface language")
                    )
                    Spacer(Modifier.height(10.dp))
                }

                if (section == SettingsTab.DISPLAY) item(key = "language") {
                    SettingsCard(title = text.s("Bahasa antarmuka", "Interface language")) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "id" to "Bahasa Indonesia",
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

                if (section == SettingsTab.AUDIO) item(key = "audio-heading") {
                    Spacer(Modifier.height(12.dp))
                    EditorialHeading(
                        title = text.s("Audio", "Audio"),
                        subtitle = text.s("Pengaturan unduhan murottal", "Recitation download settings")
                    )
                    Spacer(Modifier.height(10.dp))
                }

                if (section == SettingsTab.AUDIO) item(key = "audio") {
                    SettingsCard(title = text.s("Unduhan audio", "Audio downloads")) {
                        SettingsSwitchRow(
                            title = text.s("Hanya lewat Wi-Fi", "Wi-Fi only"),
                            subtitle = text.s("Hemat kuota seluler saat mengunduh", "Save mobile data when downloading"),
                            checked = prefs.audioWifiOnly,
                            onCheckedChange = { prefs.updateAudioWifiOnly(it) }
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }

                if (section == SettingsTab.AUDIO) item(key = "floating-island-heading") {
                    Spacer(Modifier.height(12.dp))
                    EditorialHeading(
                        title = text.s("Floating Dynamic Island", "Floating Dynamic Island"),
                        subtitle = text.s("Kontrol tilawah di atas aplikasi lain", "Recitation controls above other apps")
                    )
                    Spacer(Modifier.height(10.dp))
                }

                if (section == SettingsTab.AUDIO) item(key = "floating-island") {
                    SettingsCard(title = text.s("Floating Dynamic Island", "Floating Dynamic Island")) {
                        Text(
                            text.s(
                                "Tampilkan kontrol tilawah saat memakai aplikasi lain.",
                                "Keep your recitation controls visible while using other apps."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        SettingsSwitchRow(
                            title = text.s("Aktifkan Floating Island", "Enable Floating Island"),
                            subtitle = text.s("Pill kecil di atas aplikasi lain", "A small pill above other apps"),
                            checked = prefs.floatingIslandEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && !overlayGranted) {
                                    showOverlayOnboarding = true
                                } else {
                                    prefs.updateFloatingIslandEnabled(enabled)
                                }
                            }
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    when {
                                        overlayGranted -> text.s("Izin diberikan", "Permission granted")
                                        overlayDenied -> text.s("Izin ditolak", "Permission denied")
                                        else -> text.s("Izin diperlukan", "Permission required")
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = if (overlayGranted) colors.onSurface else colors.error
                                )
                                Text(
                                    text.s(
                                        "Hanya untuk menampilkan kontrol pemutar Quriva.",
                                        "Only used to show Quriva playback controls."
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = {
                                    pendingOverlayEnable = !overlayGranted
                                    overlayLauncher.launch(OverlayPermission.requestIntent(context))
                                }
                            ) {
                                Text(
                                    if (overlayGranted) text.s("Pengaturan", "Settings")
                                    else text.s("Izinkan", "Allow")
                                )
                            }
                        }
                        SectionVisibility(prefs.floatingIslandEnabled && overlayGranted) {
                            SettingsSwitchRow(
                                title = text.s("Tampilkan saat dijeda", "Show when paused"),
                                subtitle = text.s("Island tetap terlihat saat audio dijeda", "Keep the island visible while audio is paused"),
                                checked = prefs.floatingIslandShowWhenPaused,
                                onCheckedChange = { prefs.updateFloatingIslandShowWhenPaused(it) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }

                if (section == SettingsTab.APP) item(key = "backup-heading") {
                    Spacer(Modifier.height(12.dp))
                    EditorialHeading(
                        title = text.s("Backup & ekspor", "Backup & export"),
                        subtitle = text.s("Simpan bookmark, catatan, dan pengaturan", "Save bookmarks, notes, and settings")
                    )
                    Spacer(Modifier.height(10.dp))
                }

                if (section == SettingsTab.APP) item(key = "backup") {
                    SettingsCard(title = text.s("Data aplikasi", "App data")) {
                        BackupButton(text.s("Backup JSON", "Back up JSON")) {
                            exportJson.launch("Quriva-backup.json")
                        }
                        Spacer(Modifier.height(8.dp))
                        BackupButton(text.s("Ekspor PDF", "Export PDF")) {
                            exportPdf.launch("Quriva-catatan.pdf")
                        }
                        Spacer(Modifier.height(8.dp))
                        BackupButton(text.s("Pulihkan backup JSON", "Restore JSON backup")) {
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
                            Text(text.s("Backup lengkap", "Full backup"))
                        }
                        Spacer(Modifier.height(8.dp))
                        BackupButton(text.s("Pulihkan backup lengkap", "Restore full backup")) {
                            importComplete.launch(arrayOf("application/json", "text/plain"))
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text.s(
                                "Backup lengkap mencakup seluruh pengaturan dan progres. Audio/cache tidak ikut disalin.",
                                "Full backups include all settings and progress. Audio and cache are not copied."
                            ),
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

                if (section == SettingsTab.APP) item(key = "about-heading") {
                    Spacer(Modifier.height(12.dp))
                    EditorialHeading(
                        title = text.s("Tentang", "About"),
                        subtitle = text.s("Informasi aplikasi dan pembaruan", "App information and updates")
                    )
                    Spacer(Modifier.height(10.dp))
                }

                if (section == SettingsTab.APP) item(key = "about") {
                    SettingsCard(title = "Quriva") {
                        InfoRow(text.s("Versi", "Version"), "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
                        InfoRow(text.s("Paket", "Package"), context.packageName)
                        InfoRow(text.s("Pembuat", "Creator"), "Bang syaii")
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text.s(
                                "Aplikasi Al-Qur'an sederhana untuk membaca, mendengar, dan menjaga kebiasaan tilawah harian.",
                                "A simple Quran app for reading, listening, and building a daily recitation habit."
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        TextButton(
                            onClick = {
                                try {
                                    uriHandler.openUri(KOFI_URL)
                                } catch (_: IllegalArgumentException) {
                                    val message = text.s("Buka $KOFI_URL di browser.", "Open $KOFI_URL in a browser.")
                                    Toast.makeText(context, message, Toast.LENGTH_LONG).show()
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(text.s("Dukung Quriva di Ko-fi", "Support Quriva on Ko-fi"), textAlign = TextAlign.Center)
                                Image(
                                    painter = painterResource(R.drawable.support_me_on_kofi_dark),
                                    contentDescription = null,
                                    modifier = Modifier.widthIn(max = 200.dp)
                                )
                            }
                        }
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
                                Text(text.s("Memeriksa…", "Checking…"))
                            } else {
                                Icon(
                                    painter = painterResource(R.drawable.ic_arrow_forward),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(text.s("Periksa pembaruan", "Check for updates"))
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
                                text.s("Notifikasi pembaruan sedang diblokir oleh Android.", "Update notifications are blocked by Android."),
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
                                Text(text.s("Periksa channel pembaruan", "Check update channel"))
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text.s(
                                "Pembaruan diperiksa otomatis saat aplikasi dibuka. APK terbaru dapat diunduh dan dipasang langsung dari aplikasi.",
                                "Updates are checked automatically when the app opens. The latest APK can be downloaded and installed in the app."
                            ),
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
                            Text(text.s("Buka pengaturan Android", "Open Android settings"))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
    if (showOverlayOnboarding) {
        AlertDialog(
            onDismissRequest = { showOverlayOnboarding = false },
            title = { Text(text.s("Floating Dynamic Island", "Floating Dynamic Island")) },
            text = {
                Text(
                    text.s(
                        "Island melayang menampilkan kontrol tilawah Quriva di atas aplikasi lain. Fitur ini memerlukan izin \"Gambar di atas aplikasi lain\".\n\nIzin hanya dipakai untuk menampilkan pemutar Quriva: tidak membaca, merekam, atau mengambil tangkapan layar aplikasi lain.",
                        "The floating island shows your Quriva recitation controls above other apps. It needs the \"Display over other apps\" permission.\n\nThe permission is only used to show the Quriva player: it never reads, records, or captures other apps."
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showOverlayOnboarding = false
                        pendingOverlayEnable = true
                        overlayLauncher.launch(OverlayPermission.requestIntent(context))
                    }
                ) { Text(text.s("Buka pengaturan izin", "Open permission settings")) }
            },
            dismissButton = {
                TextButton(onClick = { showOverlayOnboarding = false }) {
                    Text(text.s("Nanti", "Later"))
                }
            }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    EditorialCard(radius = 22.dp) {
        Column(Modifier.animateSectionSize().padding(16.dp)) {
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
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .heightIn(min = 48.dp)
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
        Switch(checked = checked, onCheckedChange = null)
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
    val text = LocalAppText.current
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
            SectionVisibility(prefs.showTranslation) {
                Text(
                    text = text.s("Dengan nama Allah Yang Maha Pengasih, Maha Penyayang.", "In the name of Allah, the Most Gracious, the Most Merciful."),
                    modifier = Modifier.padding(top = 10.dp),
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
