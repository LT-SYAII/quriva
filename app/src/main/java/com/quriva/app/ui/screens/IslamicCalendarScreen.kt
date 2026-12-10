package com.quriva.app.ui.screens

import com.quriva.app.ui.components.LocalDockPadding
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.theme.fade

import android.app.TimePickerDialog
import com.quriva.app.ui.SectionVisibility
import com.quriva.app.ui.animateSectionSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quriva.app.R
import com.quriva.app.data.AppPreferences
import com.quriva.app.data.IslamicCalendar
import com.quriva.app.data.IslamicCalendar.calendarDaysUntil
import com.quriva.app.data.IslamicReminderScheduler
import com.quriva.app.data.NotificationCenter
import com.quriva.app.model.UpcomingIslamicEvent
import com.quriva.app.ui.components.EditorialHeading
import com.quriva.app.ui.components.EditorialPill
import com.quriva.app.ui.components.EditorialCard
import com.quriva.app.ui.theme.DisplaySerifStyle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private enum class CalendarTab { AGENDA, FASTING, SETTINGS }
private enum class FridayTab { PRACTICES, REMINDERS }

@Composable
fun IslamicCalendarScreen(prefs: AppPreferences, onBack: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(CalendarTab.AGENDA) }
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            now = System.currentTimeMillis()
        }
    }
    val today = remember(now, prefs.hijriAdjustment) { IslamicCalendar.today(prefs.hijriAdjustment) }
    val events = remember(now, prefs.hijriAdjustment) { IslamicCalendar.upcoming(prefs.hijriAdjustment) }
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current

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
                    FeatureArea.WORSHIP,
                    title = text.s("Kalender Islam", "Islamic calendar"),
                    subtitle = text.s("Indonesia · tanggal perkiraan", "Indonesia · estimated dates"),
                    onBack = onBack
                )
            }
        ) { padding ->
            SectionedList(
                tabs = listOf(CalendarTab.AGENDA to "Agenda", CalendarTab.FASTING to text.s("Puasa", "Fasting"),
                    CalendarTab.SETTINGS to text.s("Pengaturan", "Settings")),
                selected = tab, onSelect = { tab = it }, modifier = Modifier.padding(top = padding.calculateTopPadding())
            ) { section ->
                if (section == CalendarTab.AGENDA) item(key = "date-hero") {
                    HijriDateHero(
                        hijri = IslamicCalendar.hijriLabel(today, text.english),
                        gregorian = SimpleDateFormat(
                            "EEEE, d MMMM yyyy",
                            Locale.forLanguageTag(if (text.english) "en" else "id-ID")
                        ).format(Date(now)),
                        nextEvent = events.firstOrNull(),
                        now = now
                    )
                    Spacer(Modifier.height(14.dp))
                }

                if (section == CalendarTab.SETTINGS) item(key = "calendar-settings") {
                    CalendarSettingsCard(
                        adjustment = prefs.hijriAdjustment,
                        notifications = prefs.islamicEventNotifications,
                        onAdjustment = { adjustment ->
                            prefs.updateIslamicEvents(prefs.islamicEventNotifications, adjustment)
                            if (prefs.islamicEventNotifications) IslamicReminderScheduler.scheduleEvents(context)
                        },
                        onNotifications = { enabled ->
                            prefs.updateIslamicEvents(enabled)
                            if (enabled) IslamicReminderScheduler.scheduleEvents(context)
                            else IslamicReminderScheduler.cancelEvents(context)
                        }
                    )
                    Spacer(Modifier.height(18.dp))
                }

                if (section == CalendarTab.FASTING) item(key = "weekly-fasts") {
                    EditorialHeading(
                        title = text.s("Puasa Pekanan", "Weekly fasts"),
                        subtitle = text.s("Persiapan puasa sunah terdekat", "Upcoming recommended fasts")
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
                        FastDayCard(
                            day = text.s("Senin", "Monday"),
                            days = calendarDaysUntil(now, IslamicCalendar.nextWeekday(Calendar.MONDAY)),
                            modifier = Modifier.weight(1f)
                        )
                        FastDayCard(
                            day = text.s("Kamis", "Thursday"),
                            days = calendarDaysUntil(now, IslamicCalendar.nextWeekday(Calendar.THURSDAY)),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(26.dp))
                }

                if (section == CalendarTab.AGENDA) item(key = "event-heading") {
                    EditorialHeading(
                        title = text.s("Peristiwa Mendatang", "Upcoming events"),
                        subtitle = text.s("Disusun menurut tanggal terdekat", "Sorted by nearest date"),
                        trailing = {
                            EditorialPill(text = events.size.toString())
                        }
                    )
                    Spacer(Modifier.height(11.dp))
                }

                if (section == CalendarTab.AGENDA) items(events, key = { it.event.id + it.hijriYear }) { event ->
                    EventCard(event = event, now = now)
                    Spacer(Modifier.height(9.dp))
                }

                if (section == CalendarTab.SETTINGS) item(key = "calendar-note") {
                    Spacer(Modifier.height(8.dp))
                    EditorialCard(
                        radius = 18.dp,
                        tint = 0.06f,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text.s(
                                "Tanggal Hijriah adalah perhitungan offline. Awal Ramadan, Idulfitri, dan Iduladha tetap mengikuti pengumuman resmi.",
                                "Hijri dates are calculated offline. The start of Ramadan, Eid al-Fitr, and Eid al-Adha still follow official announcements."
                            ),
                            modifier = Modifier.padding(16.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HijriDateHero(
    hijri: String,
    gregorian: String,
    nextEvent: UpcomingIslamicEvent?,
    now: Long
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
                Modifier.size(210.dp).align(Alignment.TopEnd).background(
                    Brush.radialGradient(
                        listOf(colors.onBackground.fade(.14f), Color.Transparent)
                    ),
                    CircleShape
                )
            )
            Column(Modifier.padding(21.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = colors.onBackground.fade(.11f)) {
                        Text(
                            text.s("PERKIRAAN", "ESTIMATE"),
                            Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = .9.sp
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Icon(painterResource(R.drawable.ic_schedule), null, Modifier.size(21.dp), tint = colors.onBackground.fade(.78f))
                }
                Spacer(Modifier.height(18.dp))
                Text(hijri, style = DisplaySerifStyle.copy(fontSize = 28.sp, lineHeight = 35.sp), color = colors.onBackground, maxLines = 2)
                Spacer(Modifier.height(4.dp))
                Text(gregorian, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                if (nextEvent != null) {
                    Spacer(Modifier.height(19.dp))
                    HorizontalDivider(color = colors.onBackground.fade(.12f))
                    Spacer(Modifier.height(13.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(text.s("Berikutnya", "Next"), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                            Text(nextEvent.event.displayName(text.english), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.onBackground, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        Text(
                            countdownLabel(calendarDaysUntil(now, nextEvent.targetMillis), text.english),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarSettingsCard(
    adjustment: Int,
    notifications: Boolean,
    onAdjustment: (Int) -> Unit,
    onNotifications: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    EditorialCard(
        radius = 22.dp,
        tint = 0.08f,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Row(Modifier.padding(start = 16.dp, end = 8.dp, top = 13.dp, bottom = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(text.s("Koreksi kalender", "Calendar adjustment"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(text.s("Sesuaikan hingga ±2 hari", "Adjust up to ±2 days"), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
                IconButton(
                    onClick = { onAdjustment(adjustment - 1) },
                    enabled = adjustment > -2,
                    modifier = Modifier.size(48.dp)
                ) { Text("−", style = MaterialTheme.typography.titleLarge) }
                Surface(shape = CircleShape, color = colors.background, border = BorderStroke(1.dp, colors.outlineVariant)) {
                    Text(
                        if (adjustment > 0) "+$adjustment" else adjustment.toString(),
                        Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
                IconButton(
                    onClick = { onAdjustment(adjustment + 1) },
                    enabled = adjustment < 2,
                    modifier = Modifier.size(48.dp)
                ) { Text("+", style = MaterialTheme.typography.titleLarge) }
            }
            HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.outlineVariant)
            Row(Modifier.padding(start = 16.dp, end = 11.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(text.s("Pengingat peristiwa", "Event reminders"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(text.s("H-7, H-1, dan hari berlangsung", "7 days before, 1 day before, and on the day"), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                }
                Switch(checked = notifications, onCheckedChange = onNotifications)
            }
        }
    }
}

@Composable
private fun FastDayCard(day: String, days: Long, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    EditorialCard(
        modifier = modifier,
        radius = 20.dp,
        tint = 0.08f
    ) {
        Column(Modifier.padding(15.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(7.dp).background(colors.onBackground, CircleShape))
                Spacer(Modifier.width(7.dp))
                Text(day.uppercase(Locale.forLanguageTag(if (text.english) "en" else "id-ID")), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = .8.sp)
            }
            Spacer(Modifier.height(10.dp))
            Text(countdownLabel(days, text.english), style = MaterialTheme.typography.titleLarge)
            Text(text.s("Puasa sunah", "Voluntary fast"), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun EventCard(event: UpcomingIslamicEvent, now: Long) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val days = calendarDaysUntil(now, event.targetMillis)
    val date = IslamicCalendar.HijriDate(event.hijriYear, event.event.hijriMonth, event.event.hijriDay)
    val month = IslamicCalendar.monthName(date.month, text.english)
    EditorialCard(
        radius = 21.dp,
        tint = 0.08f,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (days == 0L) colors.onBackground else colors.background,
                contentColor = if (days == 0L) colors.background else colors.onBackground,
                border = if (days == 0L) null else BorderStroke(1.dp, colors.outlineVariant),
                modifier = Modifier.size(58.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Text(event.event.hijriDay.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(month.take(3).uppercase(Locale.forLanguageTag(if (text.english) "en" else "id-ID")), style = MaterialTheme.typography.labelSmall)
                }
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(event.event.displayName(text.english), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(IslamicCalendar.hijriLabel(date, text.english), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                Spacer(Modifier.height(3.dp))
                Text(event.event.displayDescription(text.english), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            Surface(shape = CircleShape, color = colors.background) {
                Text(
                    countdownLabel(days, text.english),
                    Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun FridayScreen(prefs: AppPreferences, onBack: () -> Unit, onOpenKahf: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf(FridayTab.PRACTICES) }
    val context = LocalContext.current
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var completed by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            now = System.currentTimeMillis()
        }
    }

    val target = IslamicCalendar.nextFriday(prefs.fridayReminderHour, prefs.fridayReminderMinute)
    val remaining = (target - now).coerceAtLeast(0)
    val days = TimeUnit.MILLISECONDS.toDays(remaining)
    val hours = TimeUnit.MILLISECONDS.toHours(remaining) % 24
    val minutes = TimeUnit.MILLISECONDS.toMinutes(remaining) % 60
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val practices = listOf(
        "kahf" to text.s("Sudah membaca Al-Kahf", "Finished reading Al-Kahf"),
        "selawat" to text.s("Memperbanyak selawat", "Increase salawat"),
        "doa" to text.s("Memperbanyak doa dan istigfar", "Increase du'a and istighfar"),
        "jumat" to text.s("Mempersiapkan salat Jumat", "Prepare for Friday prayer")
    )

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
                    FeatureArea.WORSHIP,
                    title = text.s("Hari Jumat", "Friday"),
                    subtitle = text.s("Al-Kahf · doa · selawat", "Al-Kahf · du'a · salawat"),
                    onBack = onBack
                )
            }
        ) { padding ->
            SectionedList(
                tabs = listOf(FridayTab.PRACTICES to text.s("Amalan", "Practices"), FridayTab.REMINDERS to text.s("Pengingat", "Reminders")),
                selected = tab,
                onSelect = { tab = it },
                modifier = Modifier.padding(top = padding.calculateTopPadding(), bottom = LocalDockPadding.current),
                bottomContentPadding = 0.dp
            ) { section ->
                if (section == FridayTab.PRACTICES) item(key = "friday-countdown") {
                    FridayCountdownHero(days = days, hours = hours, minutes = minutes)
                    Spacer(Modifier.height(13.dp))
                    Button(
                        onClick = onOpenKahf,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
                        shape = CircleShape
                    ) {
                        Icon(painterResource(R.drawable.ic_book_open), null, Modifier.size(19.dp))
                        Spacer(Modifier.width(9.dp))
                        Text(text.s("Baca Surah Al-Kahf", "Recite Surah Al-Kahf"), textAlign = TextAlign.Center)
                    }
                    Spacer(Modifier.height(20.dp))
                }

                if (section == FridayTab.PRACTICES) item(key = "practice-heading") {
                    EditorialHeading(
                        title = text.s("Amalan Jumat", "Friday practices"),
                        subtitle = text.s("Ketuk untuk menandai yang sudah dilakukan", "Tap to mark what you have done"),
                        trailing = {
                            Text("${completed.size}/${practices.size}", style = MaterialTheme.typography.labelLarge, color = colors.onBackground)
                        }
                    )
                    Spacer(Modifier.height(11.dp))
                }

                if (section == FridayTab.PRACTICES) items(practices, key = { it.first }) { practice ->
                    FridayPracticeCard(
                        text = practice.second,
                        checked = practice.first in completed,
                        onClick = {
                            completed = if (practice.first in completed) completed - practice.first else completed + practice.first
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                }

                if (section == FridayTab.REMINDERS) item(key = "reminders") {
                    Spacer(Modifier.height(18.dp))
                    EditorialHeading(
                        title = text.s("Pengingat", "Reminders"),
                        subtitle = text.s("Atur waktu yang paling nyaman", "Set the most convenient time")
                    )
                    Spacer(Modifier.height(10.dp))
                    EditorialCard(
                        radius = 23.dp,
                        tint = 0.08f,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Row(Modifier.padding(start = 16.dp, end = 11.dp, top = 11.dp, bottom = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(text.s("Jumat pagi", "Friday morning"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        text.s(
                                            "Setiap Jumat · %02d:%02d".format(prefs.fridayReminderHour, prefs.fridayReminderMinute),
                                            "Every Friday · %02d:%02d".format(prefs.fridayReminderHour, prefs.fridayReminderMinute)
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onSurfaceVariant
                                    )
                                }
                                Switch(checked = prefs.fridayReminderEnabled, onCheckedChange = { enabled ->
                                    prefs.updateFridayReminder(enabled)
                                    if (enabled) IslamicReminderScheduler.scheduleFriday(context, prefs.fridayReminderHour, prefs.fridayReminderMinute)
                                    else IslamicReminderScheduler.cancelFriday(context)
                                })
                            }
                            SectionVisibility(prefs.fridayReminderEnabled) {
                                Column {
                                    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.outlineVariant)
                                    TextButton(
                                        onClick = {
                                            TimePickerDialog(
                                                context,
                                                { _, hour, minute ->
                                                    prefs.updateFridayReminder(true, hour, minute)
                                                    IslamicReminderScheduler.scheduleFriday(context, hour, minute)
                                                },
                                                prefs.fridayReminderHour,
                                                prefs.fridayReminderMinute,
                                                true
                                            ).show()
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Icon(painterResource(R.drawable.ic_schedule), null, Modifier.size(17.dp))
                                        Spacer(Modifier.width(7.dp))
                                        Text(text.s("Ubah waktu pengingat", "Change reminder time"))
                                    }
                                }
                            }
                            HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = colors.outlineVariant)
                            Row(Modifier.padding(start = 16.dp, end = 11.dp, top = 11.dp, bottom = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(text.s("Kamis malam", "Thursday night"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text(text.s("Setiap Kamis · 18:00", "Every Thursday · 18:00"), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                                }
                                Switch(prefs.thursdayNightReminder, { enabled ->
                                    prefs.updateFridayReminder(prefs.fridayReminderEnabled, thursdayNight = enabled)
                                    if (enabled) IslamicReminderScheduler.scheduleThursdayNight(context)
                                    else IslamicReminderScheduler.cancelThursdayNight(context)
                                })
                            }
                        }
                    }
                    Spacer(Modifier.height(9.dp))
                    OutlinedButton(
                        onClick = {
                            val sent = NotificationCenter.notifyFriday(context)
                            scope.launch {
                                snackbar.showSnackbar(
                                    if (sent) text.s("Notifikasi uji dikirim", "Test notification sent")
                                    else text.s("Izinkan notifikasi Quriva terlebih dahulu", "Allow Quriva notifications first")
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                        shape = CircleShape
                    ) {
                        Icon(painterResource(R.drawable.ic_notification), null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(text.s("Kirim notifikasi uji", "Send test notification"))
                    }
                }
            }
        }
    }
}

@Composable
internal fun FridayCountdownHero(days: Long, hours: Long, minutes: Long) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    EditorialCard(
        modifier = Modifier.fillMaxWidth(),
        radius = 28.dp,
        tint = 0.18f
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                text.s("JUMAT BERIKUTNYA", "NEXT FRIDAY"), Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold,
                letterSpacing = 1.3.sp, color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            val unitSize = with(LocalDensity.current) { MaterialTheme.typography.labelSmall.fontSize.toDp() }
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Leave room for “minutes” plus the tile's side padding as the font grows.
                val tile = Modifier.weight(1f).widthIn(min = unitSize * 4.5f + 12.dp)
                CountdownMetric(days.toString(), text.s("hari", if (days == 1L) "day" else "days"), tile)
                CountdownMetric(hours.toString().padStart(2, '0'), text.s("jam", if (hours == 1L) "hour" else "hours"), tile)
                CountdownMetric(minutes.toString().padStart(2, '0'), text.s("menit", if (minutes == 1L) "minute" else "minutes"), tile)
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text.s("Siapkan ruang untuk Al-Kahf, selawat, dan doa.", "Make room for Al-Kahf, salawat, and du'a."),
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun CountdownMetric(value: String, label: String, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    EditorialCard(modifier = modifier.semantics(mergeDescendants = true) {}, radius = 18.dp, tint = 0.06f) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 10.dp)) {
            Text(
                value, Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, color = colors.onSurface
            )
            Text(
                label, Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun FridayPracticeCard(text: String, checked: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val appText = LocalAppText.current
    EditorialCard(
        onClick = onClick,
        radius = 18.dp,
        tint = if (checked) 0.24f else 0.06f,
        modifier = Modifier.fillMaxWidth().animateSectionSize()
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(34.dp).background(
                    colors.onBackground.fade(.10f),
                    CircleShape
                ),
                contentAlignment = Alignment.Center
            ) {
                if (checked) Icon(painterResource(R.drawable.ic_check), null, tint = colors.onBackground, modifier = Modifier.size(17.dp))
                else Box(Modifier.size(9.dp).background(colors.outline, CircleShape))
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = text,
                modifier = Modifier.weight(1f).padding(end = 8.dp),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = colors.onBackground
            )
            Text(
                if (checked) appText.s("Selesai", "Done") else appText.s("Tandai", "Mark"),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}

private fun countdownLabel(days: Long, english: Boolean = false): String = when (days) {
    0L -> if (english) "Today" else "Hari ini"
    1L -> if (english) "Tomorrow" else "Besok"
    else -> if (english) "$days days" else "$days hari"
}
