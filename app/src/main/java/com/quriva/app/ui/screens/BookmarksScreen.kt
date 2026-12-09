package com.quriva.app.ui.screens

import com.quriva.app.ui.components.LocalDockPadding
import com.quriva.app.ui.theme.fade

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quriva.app.R
import com.quriva.app.data.AppPreferences
import com.quriva.app.model.Bookmark
import com.quriva.app.ui.components.EmptyStatePanel
import com.quriva.app.ui.components.GlassIconButton
import com.quriva.app.ui.components.EditorialPill
import com.quriva.app.ui.components.EditorialSearchField
import com.quriva.app.ui.components.EditorialCard
import com.quriva.app.ui.AnimatedListItem
import com.quriva.app.ui.listChangeMotion
import com.quriva.app.ui.interactiveClickable
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.theme.ArabicFontFamily

@Composable
fun BookmarksScreen(
    prefs: AppPreferences,
    onBack: () -> Unit,
    onOpenAyah: (surah: Int, ayah: Int) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val bookmarks = prefs.bookmarks
    var showClearDialog by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var folder by rememberSaveable { mutableStateOf("") }
    var editBookmark by remember { mutableStateOf<Bookmark?>(null) }
    val folders = remember(bookmarks) { prefs.bookmarkFolders() }
    val visible = remember(bookmarks, query, folder) {
        bookmarks.filter { b ->
            (folder.isBlank() || b.folder == folder) &&
                (query.isBlank() || b.surahName.contains(query, true) || b.translation.contains(query, true) || b.tags.any { it.contains(query, true) })
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = colors.background.fade(0f)
    ) {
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
                title = text.s("Bookmark", "Bookmarks"),
                subtitle = if (bookmarks.isEmpty()) text.s("Belum ada ayat tersimpan", "No saved verses") else text.s(bookmarks.size.toString() + " ayat tersimpan", bookmarks.size.toString() + " saved verses"),
                onBack = onBack,
                actions = {
                    if (bookmarks.isNotEmpty()) {
                        GlassIconButton(
                            icon = R.drawable.ic_delete,
                            contentDescription = text.s("Hapus semua bookmark", "Delete all bookmarks"),
                            onClick = { showClearDialog = true },
                            tint = colors.onSurfaceVariant,
                            iconSize = 18.dp
                        )
                    }
                }
            )

            if (bookmarks.isNotEmpty()) {
                EditorialSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = text.s("Cari bookmark atau tag", "Search bookmarks or tags"),
                    modifier = Modifier.padding(horizontal = 18.dp)
                )
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 8.dp),
                    horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(7.dp)
                ) {
                    EditorialPill(text = text.s("Semua", "All"), selected = folder.isBlank(), onClick = { folder = "" })
                    folders.forEach { name ->
                        EditorialPill(text = name, selected = folder == name, onClick = { folder = name })
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 10.dp, bottom = LocalDockPadding.current)
            ) {
                if (bookmarks.isEmpty()) {
                    item(key = "empty-library") {
                        EmptyBookmarks { onOpenAyah(prefs.lastRead?.surahNumber ?: 1, prefs.lastRead?.ayah ?: 1) }
                    }
                } else {
                    if (visible.isEmpty()) item {
                        EmptyStatePanel(R.drawable.ic_search, text.s("Bookmark tidak ditemukan", "No matching bookmarks"),
                            text.s("Coba kata lain atau tampilkan semua folder.", "Try another keyword or show all folders."),
                            Modifier.padding(horizontal = 18.dp), text.s("Hapus filter", "Clear filters"), { query = ""; folder = "" })
                    }
                    itemsIndexed(
                        items = visible,
                        key = { _, bookmark -> "${bookmark.surahNumber}:${bookmark.ayahNumber}" },
                        contentType = { _, _ -> "bookmark" }
                    ) { index, bookmark ->
                        AnimatedListItem(index = index, modifier = listChangeMotion()) {
                            BookmarkRow(
                                bookmark = bookmark,
                                onClick = { onOpenAyah(bookmark.surahNumber, bookmark.ayahNumber) },
                                onRemove = {
                                    prefs.removeBookmark(bookmark.surahNumber, bookmark.ayahNumber)
                                },
                                onEdit = { editBookmark = bookmark }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(text.s("Hapus semua bookmark?", "Delete all bookmarks?")) },
            text = { Text(text.s("Semua ayat yang Anda simpan akan dihapus. Tindakan ini tidak dapat dibatalkan.", "All saved verses will be deleted. This cannot be undone.")) },
            confirmButton = {
                TextButton(
                    onClick = {
                        prefs.clearBookmarks()
                        showClearDialog = false
                    }
                ) {
                    Text(text.s("Hapus", "Delete"), color = colors.onBackground)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text(text.s("Batal", "Cancel"), color = colors.onSurfaceVariant)
                }
            },
            containerColor = colors.surface,
            titleContentColor = colors.onBackground,
            textContentColor = colors.onSurfaceVariant
        )
    }
    editBookmark?.let { item ->
        var folderText by remember(item) { mutableStateOf(item.folder) }
        var tagText by remember(item) { mutableStateOf(item.tags.joinToString(", ")) }
        AlertDialog(onDismissRequest = { editBookmark = null }, title = { Text(text.s("Folder & tag", "Folder & tags")) }, text = {
            Column {
                OutlinedTextField(folderText, { folderText = it }, label = { Text(text.s("Folder", "Folder")) }, singleLine = true)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(tagText, { tagText = it }, label = { Text(text.s("Tag, pisahkan dengan koma", "Tags, comma-separated")) })
            }
        }, confirmButton = { TextButton(onClick = {
            prefs.updateBookmarkMeta(item.surahNumber, item.ayahNumber, folderText.trim(), tagText.split(',').map { it.trim() }.filter { it.isNotBlank() })
            editBookmark = null
        }) { Text(text.s("Simpan", "Save")) } }, dismissButton = { TextButton(onClick = { editBookmark = null }) { Text(text.s("Batal", "Cancel")) } })
    }
}

@Composable
private fun BookmarkRow(
    bookmark: Bookmark,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    onEdit: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    EditorialCard(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
        radius = 21.dp,
        tint = 0.08f
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 7.dp, top = 13.dp, bottom = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = colors.background,
                    border = BorderStroke(1.dp, colors.outlineVariant)
                ) {
                    Text(
                        text = "${bookmark.surahNumber}:${bookmark.ayahNumber}",
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.width(9.dp))
                Text(
                    text = bookmark.surahName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onBackground,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                    Icon(painterResource(R.drawable.ic_tune), text.s("Atur folder dan tag", "Edit folder and tags"), Modifier.size(17.dp))
                }
                IconButton(onClick = onRemove, modifier = Modifier.size(48.dp)) {
                    Icon(
                        painter = painterResource(R.drawable.ic_bookmark_filled),
                        contentDescription = text.s("Hapus bookmark", "Delete bookmark"),
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Spacer(Modifier.height(4.dp))
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                Text(
                    text = bookmark.arabic,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 9.dp),
                    fontFamily = ArabicFontFamily,
                    fontSize = 23.sp,
                    lineHeight = 38.sp,
                    color = colors.onBackground,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Start
                )
            }
            Spacer(Modifier.height(7.dp))
            if (bookmark.folder.isNotBlank() || bookmark.tags.isNotEmpty()) {
                Text(
                    (listOfNotNull(bookmark.folder.takeIf { it.isNotBlank() }) + bookmark.tags).joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onBackground
                )
                Spacer(Modifier.height(4.dp))
            }
            Text(
                text = bookmark.translation,
                modifier = Modifier.padding(end = 9.dp),
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                color = colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmptyBookmarks(onOpen: () -> Unit) {
    EmptyStatePanel(
        icon = R.drawable.ic_bookmark,
        title = LocalAppText.current.s("Simpan ayat yang bermakna", "Save meaningful verses"),
        message = LocalAppText.current.s("Tekan ikon bookmark di samping ayat saat membaca. Semua bookmark tersimpan di perangkat ini.", "Tap the bookmark icon beside a verse while reading. Bookmarks are saved on this device."),
        actionLabel = LocalAppText.current.s("Buka bacaan", "Open reader"),
        onAction = onOpen,
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .padding(top = 32.dp)
    )
}
