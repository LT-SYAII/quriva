package com.quriva.app.ui.screens

import com.quriva.app.ui.components.LocalDockPadding
import com.quriva.app.ui.theme.fade

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.quriva.app.R
import com.quriva.app.data.AppPreferences
import com.quriva.app.ui.components.EmptyStatePanel
import com.quriva.app.ui.components.EditorialSearchField
import com.quriva.app.ui.components.EditorialCard
import com.quriva.app.ui.AnimatedListItem
import com.quriva.app.ui.listChangeMotion
import com.quriva.app.ui.interactiveClickable
import com.quriva.app.ui.LocalAppText

@Composable
fun NotesScreen(
    prefs: AppPreferences,
    onBack: () -> Unit,
    onOpenAyah: (surah: Int, ayah: Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val notes = prefs.notes
    var query by rememberSaveable { mutableStateOf("") }
    val visible = remember(notes, query) { notes.filter { query.isBlank() || it.surahName.contains(query, true) || it.text.contains(query, true) } }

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
                FeatureArea.PERSONAL,
                text.s("Catatan pribadi", "Personal notes"),
                if (notes.isEmpty()) text.s("Belum ada catatan", "No notes yet") else text.s(notes.size.toString() + " catatan", notes.size.toString() + " notes"),
                onBack
            )

            if (notes.isNotEmpty()) {
                EditorialSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = text.s("Cari catatan", "Search notes"),
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }

            LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = LocalDockPadding.current)) {
                if (notes.isEmpty()) {
                    item(key = "empty-library") {
                        EmptyStatePanel(
                            icon = R.drawable.ic_note,
                            title = text.s("Tulis refleksi Anda", "Write your reflection"),
                            message = text.s("Ketuk ikon catatan pada ayat aktif untuk menulis refleksi.", "Tap the note icon on the active verse to write a reflection."),
                            actionLabel = text.s("Buka bacaan", "Open reader"),
                            onAction = { onOpenAyah(prefs.lastRead?.surahNumber ?: 1, prefs.lastRead?.ayah ?: 1) },
                            modifier = Modifier.padding(horizontal = 20.dp).padding(top = 32.dp)
                        )
                    }
                } else {
                    if (visible.isEmpty()) item {
                        EmptyStatePanel(R.drawable.ic_search, text.s("Catatan tidak ditemukan", "No matching notes"),
                            text.s("Coba nama surah atau kata lain.", "Try another surah name or keyword."),
                            Modifier.padding(horizontal = 18.dp), text.s("Hapus pencarian", "Clear search"), { query = "" })
                    }
                    itemsIndexed(visible, key = { _, note -> "${note.surahNumber}:${note.ayahNumber}" }) { index, note ->
                        AnimatedListItem(index = index, modifier = listChangeMotion()) {
                            EditorialCard(
                                onClick = { onOpenAyah(note.surahNumber, note.ayahNumber) },
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
                                radius = 20.dp,
                                tint = 0.08f
                            ) {
                                Column(modifier = Modifier.fillMaxWidth().padding(start = 15.dp, end = 7.dp, top = 12.dp, bottom = 15.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(shape = CircleShape, color = colors.background, border = BorderStroke(1.dp, colors.outlineVariant)) {
                                            Text(
                                                "${note.surahNumber}:${note.ayahNumber}",
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Spacer(Modifier.width(9.dp))
                                        Text(note.surahName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.onBackground, modifier = Modifier.weight(1f))
                                        IconButton(onClick = { prefs.removeNote(note.surahNumber, note.ayahNumber) }, modifier = Modifier.size(48.dp)) {
                                            Icon(painter = painterResource(R.drawable.ic_delete), contentDescription = text.s("Hapus catatan", "Delete note"), tint = colors.onSurfaceVariant, modifier = Modifier.size(17.dp))
                                        }
                                    }
                                    Spacer(Modifier.height(5.dp))
                                    Text(note.text, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 4, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
