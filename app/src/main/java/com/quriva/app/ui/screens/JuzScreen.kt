package com.quriva.app.ui.screens

import com.quriva.app.ui.components.LocalDockPadding
import com.quriva.app.ui.theme.fade

import android.app.Application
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.quriva.app.R
import com.quriva.app.model.JuzMeta
import com.quriva.app.model.LastRead
import com.quriva.app.ui.components.EditorialCard
import com.quriva.app.ui.theme.DisplaySerifStyle
import com.quriva.app.ui.JuzUiState
import com.quriva.app.ui.JuzViewModel
import com.quriva.app.ui.JuzViewModelFactory
import com.quriva.app.ui.AnimatedListItem
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.localizeErrorMessage
import com.quriva.app.ui.interactiveClickable

@Composable
fun JuzScreen(
    lastRead: LastRead?,
    onBack: () -> Unit,
    onOpenAyah: (surah: Int, ayah: Int) -> Unit
) {
    val application = LocalContext.current.applicationContext as Application
    val viewModel: JuzViewModel = viewModel(factory = JuzViewModelFactory(application, LocalAppText.current.english))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current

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
            FeatureTopBar(FeatureArea.QURAN, "Juz", text.s("30 bagian Al-Qur'an", "30 parts of the Quran"), onBack)

            when (val current = state) {
                is JuzUiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            color = colors.onBackground,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                is JuzUiState.Error -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 32.dp)
                            .padding(top = 56.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = text.s("Daftar juz gagal dimuat", "Failed to load the juz list"),
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.onBackground,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = localizeErrorMessage(current.message, text.english) ?: current.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(20.dp))
                        Button(
                            onClick = viewModel::load,
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.onBackground,
                                contentColor = colors.background
                            )
                        ) {
                            Text(text.s("Coba lagi", "Try again"))
                        }
                    }
                }

                is JuzUiState.Success -> {
                    val names = remember(current.surahs) { current.surahs.associateBy { it.number } }
                    val surah = lastRead?.surahNumber ?: 1
                    val ayah = lastRead?.ayah ?: 1
                    val juz = current.juzs.lastOrNull {
                        it.startSurah < surah || (it.startSurah == surah && it.startAyah <= ayah)
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = LocalDockPadding.current)
                    ) {
                        if (juz != null) item(key = "current-juz") {
                            JuzIntro(juz.number, "${names[surah]?.latinName.orEmpty()} · $surah:$ayah", lastRead != null) {
                                onOpenAyah(surah, ayah)
                            }
                        }
                        itemsIndexed(
                            items = current.juzs,
                            key = { _, juz -> juz.number },
                            contentType = { _, _ -> "juz" }
                        ) { index, juz ->
                            AnimatedListItem(index = index) {
                                JuzRow(
                                    juz = juz,
                                    startName = names[juz.startSurah]?.latinName ?: "Surah ${juz.startSurah}",
                                    endName = names[juz.endSurah]?.latinName ?: "Surah ${juz.endSurah}",
                                    onClick = { onOpenAyah(juz.startSurah, juz.startAyah) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun JuzIntro(number: Int, verse: String, resume: Boolean, onOpen: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    EditorialCard(
        onClick = onOpen,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(top = 10.dp, bottom = 18.dp),
        radius = 26.dp,
        tint = 0.18f
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (resume) text.s("LANJUTKAN BACAAN", "CONTINUE READING") else text.s("MULAI MEMBACA", "START READING"),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.8.sp,
                    color = colors.onSurfaceVariant
                )
                Spacer(Modifier.height(7.dp))
                Text(
                    text = "Juz $number",
                    style = DisplaySerifStyle.copy(fontSize = 27.sp, lineHeight = 33.sp),
                    color = colors.onBackground
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = verse,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant
                )
            }
            Icon(painterResource(R.drawable.ic_book_open), text.s("Buka bacaan", "Open reader"), tint = colors.onBackground)
        }
    }
}

@Composable
private fun JuzRow(
    juz: JuzMeta,
    startName: String,
    endName: String,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    EditorialCard(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
        radius = 20.dp,
        tint = 0.04f
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(52.dp)
                    .height(48.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = juz.number.toString().padStart(2, '0'),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Juz ${juz.number}",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onBackground
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "$startName ${juz.startAyah} — $endName ${juz.endAyah}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = text.s("${juz.ayahCount} ayat", "${juz.ayahCount} verses"),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }
            Surface(
                shape = CircleShape,
                color = Color.Transparent,
                border = BorderStroke(1.dp, colors.outlineVariant)
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_forward),
                    contentDescription = text.s("Buka juz", "Open juz"),
                    tint = colors.onBackground,
                    modifier = Modifier
                        .padding(8.dp)
                        .size(15.dp)
                )
            }
        }
    }
}
