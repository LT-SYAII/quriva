package com.quriva.app.ui.screens

import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.theme.fade

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quriva.app.R
import com.quriva.app.data.AppPreferences
import com.quriva.app.ui.components.EditorialCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class WorshipItem(val id: String, val label: String, val labelEn: String) {
    fun displayLabel(english: Boolean): String = if (english) labelEn else label
}

private val prayerItems = listOf(
    WorshipItem("subuh", "Subuh", "Fajr"),
    WorshipItem("dzuhur", "Dzuhur", "Dhuhr"),
    WorshipItem("ashar", "Ashar", "Asr"),
    WorshipItem("maghrib", "Maghrib", "Maghrib"),
    WorshipItem("isya", "Isya", "Isha")
)

private val practiceItems = listOf(
    WorshipItem("dzikir_pagi", "Dzikir pagi", "Morning dhikr"),
    WorshipItem("dzikir_petang", "Dzikir petang", "Evening dhikr"),
    WorshipItem("tilawah", "Tilawah", "Recitation"),
    WorshipItem("hafalan", "Hafalan", "Memorization")
)

@Composable
fun WorshipTrackerCard(
    prefs: AppPreferences,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val allItems = remember { prayerItems + practiceItems }
    val done = allItems.count { prefs.isWorshipDone(it.id) }
    val dateLabel = remember(text.english) {
        SimpleDateFormat(
            "EEEE, d MMMM",
            Locale.forLanguageTag(if (text.english) "en" else "id-ID")
        ).format(Date())
    }

    EditorialCard(
        modifier = modifier.fillMaxWidth(),
        radius = 24.dp
    ) {
        Column(Modifier.padding(16.dp).animateContentSize()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text.s("Ibadah hari ini", "Worship today"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        dateLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                }
                Surface(shape = CircleShape, color = colors.onBackground.copy(alpha = 0.10f)) {
                    Text(
                        "$done/${allItems.size}",
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.onBackground
                    )
                }
            }
            Spacer(Modifier.height(11.dp))
            LinearProgressIndicator(
                progress = { done.toFloat() / allItems.size },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                color = colors.onBackground,
                trackColor = colors.outlineVariant.copy(alpha = 0.55f)
            )
            Spacer(Modifier.height(13.dp))
            WorshipRow(label = text.s("SALAT", "PRAYER"), items = prayerItems, prefs = prefs)
            Spacer(Modifier.height(8.dp))
            WorshipRow(label = text.s("AMALAN", "PRACTICES"), items = practiceItems, prefs = prefs)
            Spacer(Modifier.height(7.dp))
            Text(
                text.s("Ketuk untuk menandai yang sudah dilakukan hari ini.", "Tap to mark what you have done today."),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun WorshipRow(
    label: String,
    items: List<WorshipItem>,
    prefs: AppPreferences
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    Column {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = colors.onSurfaceVariant,
            letterSpacing = 0.9.sp
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            items.forEach { item ->
                val done = prefs.isWorshipDone(item.id)
                Surface(
                    onClick = { prefs.toggleWorship(item.id) },
                    shape = RoundedCornerShape(15.dp),
                    color = if (done) colors.inverseSurface else colors.surface.copy(alpha = 0.45f),
                    contentColor = if (done) colors.inverseOnSurface else colors.onBackground,
                    border = if (done) null else BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.55f))
                ) {
                    Row(
                        Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .background(
                                    if (done) colors.inverseOnSurface.fade(.16f)
                                    else Color.Transparent,
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (done) {
                                Icon(
                                    painterResource(R.drawable.ic_check),
                                    contentDescription = null,
                                    modifier = Modifier.size(12.dp),
                                    tint = colors.inverseOnSurface
                                )
                            } else {
                                Box(
                                    Modifier
                                        .size(8.dp)
                                        .background(colors.outline, CircleShape)
                                )
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            item.displayLabel(text.english),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (done) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}
