package com.quriva.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quriva.app.R
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.LocalReduceMotion
import com.quriva.app.ui.PaneSwitch
import com.quriva.app.ui.components.LocalDockPadding
import com.quriva.app.ui.components.PageIconButton
import com.quriva.app.ui.motionTween
import com.quriva.app.ui.theme.DisplaySerifStyle

internal enum class FeatureArea(val idLabel: String, val enLabel: String) {
    QURAN("PUSTAKA AL-QUR’AN", "QURAN LIBRARY"),
    LISTEN("DENGARKAN", "LISTEN"),
    PERSONAL("PUSTAKA SAYA", "MY LIBRARY"),
    PRACTICE("LATIHAN TILAWAH", "RECITATION PRACTICE"),
    WORSHIP("IBADAH", "WORSHIP"),
    APP("QURIVA", "QURIVA")
}

@Composable
internal fun FeatureTopBar(
    area: FeatureArea,
    title: String,
    subtitle: String,
    onBack: () -> Unit,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val compact = LocalConfiguration.current.screenHeightDp < 480
    Column(Modifier.fillMaxWidth().background(colors.background)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = if (compact) 2.dp else 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PageIconButton(R.drawable.ic_back, text.s("Kembali", "Back"), onBack)
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                if (!compact) {
                    Text(text.s(area.idLabel, area.enLabel), style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp, color = colors.onSurfaceVariant)
                }
                Text(title, Modifier.semantics { heading() },
                    style = DisplaySerifStyle.copy(fontSize = if (compact) 22.sp else 27.sp, lineHeight = if (compact) 26.sp else 32.sp),
                    color = colors.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (subtitle.isNotBlank()) {
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                        maxLines = if (compact) 1 else 2, overflow = TextOverflow.Ellipsis)
                }
            }
            actions()
        }
        HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = colors.outlineVariant)
    }
}

/** Text tabs leave the full row available for longer labels and larger accessibility fonts. */
@Composable
internal fun <T : Any> SectionTabs(tabs: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val list = rememberLazyListState()
    val reduce = LocalReduceMotion.current
    LaunchedEffect(selected) {
        val index = tabs.indexOfFirst { it.first == selected }
        val layout = list.layoutInfo
        val visible = layout.visibleItemsInfo.any { it.index == index && it.offset >= layout.viewportStartOffset && it.offset + it.size <= layout.viewportEndOffset }
        if (!visible && index >= 0) {
            if (reduce) list.scrollToItem(index) else list.animateScrollToItem(index)
        }
    }
    LazyRow(state = list, modifier = Modifier.fillMaxWidth().selectableGroup(),
        contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        items(tabs, key = { it.first.toString() }) { (tab, label) ->
            val active = tab == selected
            val underline = animateFloatAsState(if (active) 1f else 0f, motionTween(180), label = "tabUnderline")
            Box(Modifier.clip(RoundedCornerShape(8.dp)).selectable(active, role = Role.Tab, onClick = { onSelect(tab) })
                .heightIn(min = 48.dp).padding(horizontal = 12.dp).drawBehind {
                    val half = size.width * underline.value / 2f
                    val y = size.height - 3.dp.toPx()
                    if (half > 0f) drawLine(colors.onSurface, Offset(center.x - half, y), Offset(center.x + half, y), 2.dp.toPx(), StrokeCap.Round)
                }, contentAlignment = Alignment.Center) {
                Text(label, Modifier.padding(vertical = 6.dp), style = MaterialTheme.typography.labelLarge,
                    color = if (active) colors.onSurface else colors.onSurfaceVariant,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}

/** Each collection keeps its own scroll position, including when returning from a verse. */
@Composable
internal fun <T : Enum<T>> SectionedList(
    tabs: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    bottomContentPadding: Dp = LocalDockPadding.current,
    content: LazyListScope.(T) -> Unit
) {
    val saved = rememberSaveableStateHolder()
    Column(modifier.fillMaxSize()) {
        SectionTabs(tabs, selected, onSelect)
        PaneSwitch(selected, Modifier.weight(1f).fillMaxWidth().clipToBounds()) { section ->
            saved.SaveableStateProvider(section.name) {
                LazyColumn(modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 18.dp, top = 10.dp, end = 18.dp, bottom = bottomContentPadding)) {
                    content(section)
                }
            }
        }
    }
}
