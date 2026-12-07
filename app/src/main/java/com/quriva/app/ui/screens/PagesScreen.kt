package com.quriva.app.ui.screens

import com.quriva.app.ui.components.LocalDockPadding
import com.quriva.app.ui.theme.fade

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quriva.app.R
import com.quriva.app.ui.components.EditorialCard
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.theme.DisplaySerifStyle
import com.quriva.app.ui.AnimatedListItem

@Composable
fun PagesScreen(
    onBack: () -> Unit,
    onOpenPage: (Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val pages = (1..604).toList()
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
                text.s("Halaman Mushaf", "Mushaf pages"),
                text.s("604 halaman · Madinah", "604 pages · Madinah"),
                onBack
            )
            EditorialCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(top = 10.dp, bottom = 4.dp),
                radius = 24.dp,
                tint = 0.14f
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "MUSHAF MADINAH",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.3.sp,
                            color = colors.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(text.s("604 halaman", "604 pages"), style = DisplaySerifStyle.copy(fontSize = 28.sp, lineHeight = 34.sp), color = colors.onBackground)
                        Text(text.s("Ketuk nomor untuk membuka halaman", "Tap a number to open a page"), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    Text("604", style = DisplaySerifStyle.copy(fontSize = 48.sp, lineHeight = 52.sp), color = colors.onBackground)
                }
            }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 72.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = LocalDockPadding.current),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(pages, key = { _, page -> page }) { index, page ->
                    AnimatedListItem(index = index) {
                        EditorialCard(
                            onClick = { onOpenPage(page) },
                            modifier = Modifier.fillMaxWidth(),
                            radius = 16.dp,
                            tint = 0.04f
                        ) {
                            Column(modifier = Modifier.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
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
