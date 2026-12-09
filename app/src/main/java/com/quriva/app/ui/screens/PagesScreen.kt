package com.quriva.app.ui.screens

import com.quriva.app.ui.components.LocalDockPadding
import com.quriva.app.ui.theme.fade

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.quriva.app.R
import com.quriva.app.ui.components.EditorialCard
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.AnimatedListItem

@Composable
fun PagesScreen(
    onBack: () -> Unit,
    onOpenPage: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    var query by rememberSaveable { mutableStateOf("") }
    val target = query.toIntOrNull()?.takeIf { it in 1..604 }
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
                FeatureArea.QURAN,
                text.s("Halaman Mushaf", "Mushaf pages"),
                text.s("604 halaman · Madinah", "604 pages · Madinah"),
                onBack
            )
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 72.dp),
                modifier = Modifier.fillMaxSize().imePadding(),
                contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = LocalDockPadding.current),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "page-jump", span = { GridItemSpan(maxLineSpan) }) {
                    OutlinedTextField(
                        value = query, onValueChange = { query = it }, singleLine = true,
                        label = { Text(text.s("Ke halaman (1–604)", "Go to page (1–604)")) },
                        isError = query.isNotEmpty() && target == null,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), shape = RoundedCornerShape(18.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { target?.let(onOpenPage) }),
                        trailingIcon = {
                            IconButton(enabled = target != null, onClick = { target?.let(onOpenPage) }) {
                                Icon(painterResource(R.drawable.ic_arrow_forward), text.s("Buka halaman", "Open page"))
                            }
                        }
                    )
                }
                items(count = 604, key = { it + 1 }) { index ->
                    val page = index + 1
                    AnimatedListItem(index = index) {
                        EditorialCard(
                            onClick = { onOpenPage(page) },
                            modifier = Modifier.fillMaxWidth(),
                            radius = 16.dp,
                            tint = 0.04f
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    "$page",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Text(text.s("Hal.", "Page"), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}
