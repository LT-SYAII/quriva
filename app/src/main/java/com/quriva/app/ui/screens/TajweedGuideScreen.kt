package com.quriva.app.ui.screens

import com.quriva.app.ui.components.LocalDockPadding
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.theme.fade

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quriva.app.R
import com.quriva.app.ui.components.EditorialHeading
import com.quriva.app.ui.components.EditorialCard
import com.quriva.app.ui.theme.DisplaySerifStyle
import com.quriva.app.ui.TajweedRules

@Composable
fun TajweedGuideScreen(onBack: () -> Unit) {
    val rules = remember { TajweedRules.all() }
    var expandedRule by remember { mutableStateOf<String?>(null) }
    var quiz by remember { mutableIntStateOf(0) }
    var selectedAnswer by remember { mutableStateOf<String?>(null) }
    var score by remember { mutableIntStateOf(0) }
    val current = rules[quiz % rules.size]
    val options = remember(quiz) {
        (rules.filterNot { it.first == current.first }.shuffled().take(3) + current).shuffled()
    }
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current

    Surface(Modifier.fillMaxSize(), color = colors.background.fade(0f)) {
        Column(
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        androidx.compose.foundation.layout.WindowInsetsSides.Top +
                            androidx.compose.foundation.layout.WindowInsetsSides.Horizontal
                    )
                )
        ) {
            FeatureTopBar(
                text.s("Belajar Tajwid", "Learn Tajweed"),
                text.s("Warna · penjelasan · latihan", "Colors · explanation · practice"),
                onBack
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = LocalDockPadding.current)
            ) {
                item(key = "tajweed-hero") {
                    EditorialCard(
                        radius = 27.dp,
                        tint = 0.20f,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(Modifier.fillMaxWidth()) {
                            Box(
                                Modifier.size(180.dp).align(Alignment.TopEnd).background(
                                    Brush.radialGradient(listOf(colors.onBackground.fade(.13f), Color.Transparent)),
                                    CircleShape
                                )
                            )
                            Column(Modifier.padding(20.dp)) {
                                Box(
                                    Modifier.size(42.dp).background(colors.onBackground.fade(.12f), RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("ن", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.height(14.dp))
                                Text(text.s("Warna yang bisa dijelaskan", "Colors you can understand"), style = DisplaySerifStyle.copy(fontSize = 26.sp, lineHeight = 32.sp), color = colors.onBackground)
                                Spacer(Modifier.height(5.dp))
                                Text(
                                    text.s(
                                        "Ketuk teks tajwid berwarna saat membaca. Quriva akan menjelaskan hukum dan cara membacanya.",
                                        "Tap colored tajweed text while reading. Quriva will explain the rule and how to recite it."
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(25.dp))
                    EditorialHeading(
                        title = text.s("Legenda Tajwid", "Tajweed legend"),
                        subtitle = text.s("Ketuk kartu untuk membuka penjelasan", "Tap a card to open the explanation")
                    )
                    Spacer(Modifier.height(10.dp))
                }

                items(rules, key = { it.first }) { (id, info) ->
                    val expanded = expandedRule == id
                    EditorialCard(
                        onClick = { expandedRule = if (expanded) null else id },
                        radius = 19.dp,
                        tint = if (expanded) 0.20f else 0.06f,
                        modifier = Modifier.fillMaxWidth().animateContentSize()
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier.size(34.dp).background(ruleColor(id), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Box(Modifier.size(11.dp).background(Color.White.copy(alpha = .85f), CircleShape))
                                }
                                Spacer(Modifier.width(12.dp))
                                Text(info.displayName(text.english), fontWeight = FontWeight.SemiBold, color = colors.onBackground, modifier = Modifier.weight(1f))
                                Text(
                                    if (expanded) text.s("Tutup", "Close") else text.s("Pelajari", "Learn"),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.onSurfaceVariant
                                )
                            }
                            AnimatedVisibility(
                                visible = expanded,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                Column {
                                    Spacer(Modifier.height(12.dp))
                                    androidx.compose.material3.HorizontalDivider(color = colors.onBackground.fade(.12f))
                                    Spacer(Modifier.height(11.dp))
                                    Text(info.displayExplanation(text.english), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                item(key = "tajweed-quiz") {
                    Spacer(Modifier.height(20.dp))
                    EditorialHeading(
                        title = text.s("Kuis Cepat", "Quick quiz"),
                        subtitle = text.s("Kenali hukum dari penjelasannya", "Identify the rule from its explanation"),
                        trailing = {
                            Text(text.s("Skor $score", "Score $score"), style = MaterialTheme.typography.labelLarge, color = colors.onBackground)
                        }
                    )
                    Spacer(Modifier.height(11.dp))
                    EditorialCard(
                        radius = 24.dp,
                        tint = 0.10f,
                        modifier = Modifier.fillMaxWidth().animateContentSize()
                    ) {
                        Column(Modifier.padding(17.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(text.s("SOAL ${(quiz % rules.size) + 1}", "QUESTION ${(quiz % rules.size) + 1}"), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, color = colors.onSurfaceVariant)
                                Spacer(Modifier.weight(1f))
                                Text(text.s("${rules.size} materi", "${rules.size} topics"), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(text.s("Hukum apakah yang berarti:", "Which rule means:"), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                            Spacer(Modifier.height(4.dp))
                            Text(current.second.displayExplanation(text.english), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.onBackground)
                            Spacer(Modifier.height(14.dp))
                            options.forEach { option ->
                                val chosen = selectedAnswer == option.first
                                val correct = option.first == current.first
                                val answered = selectedAnswer != null
                                val content = colors.onBackground
                                EditorialCard(
                                    onClick = {
                                        if (!answered) {
                                            selectedAnswer = option.first
                                            if (correct) score++
                                        }
                                    },
                                    radius = 16.dp,
                                    tint = when {
                                        answered && correct -> 0.24f
                                        chosen -> 0.16f
                                        else -> 0.04f
                                    },
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                                ) {
                                    Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            Modifier.size(9.dp).background(if (answered && correct) content else ruleColor(option.first), CircleShape)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text(option.second.displayName(text.english), style = MaterialTheme.typography.labelLarge, color = colors.onBackground, modifier = Modifier.weight(1f))
                                        if (answered && correct) Icon(painterResource(R.drawable.ic_check), null, tint = colors.onBackground, modifier = Modifier.size(17.dp))
                                    }
                                }
                            }
                            AnimatedVisibility(selectedAnswer != null) {
                                Column {
                                    val correct = selectedAnswer == current.first
                                    val answerName = current.second.displayName(text.english)
                                    Text(
                                        if (correct) text.s("Benar — kamu mengenali hukumnya.", "Correct — you identified the rule.")
                                        else text.s("Belum tepat. Jawabannya $answerName.", "Not quite. The answer is $answerName."),
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.onBackground,
                                        textAlign = TextAlign.Center
                                    )
                                    Button(
                                        onClick = { quiz++; selectedAnswer = null },
                                        modifier = Modifier.fillMaxWidth().height(50.dp),
                                        shape = CircleShape
                                    ) {
                                        Text(text.s("Soal berikutnya", "Next question"))
                                        Spacer(Modifier.width(7.dp))
                                        Icon(painterResource(R.drawable.ic_arrow_forward), null, Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun ruleColor(id: String): Color {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.4f
    return if (dark) {
        when {
            "madda" in id -> Color(0xFFF2F2F2)
            "ghunnah" in id -> Color(0xFFC9C9C9)
            "ikhafa" in id -> Color(0xFFA3A3A3)
            "idgham" in id -> Color(0xFF858585)
            "qalqalah" in id -> Color(0xFF6E6E6E)
            else -> Color(0xFFB8B8B8)
        }
    } else {
        when {
            "madda" in id -> Color(0xFF1F1F1F)
            "ghunnah" in id -> Color(0xFF3D3D3D)
            "ikhafa" in id -> Color(0xFF5A5A5A)
            "idgham" in id -> Color(0xFF737373)
            "qalqalah" in id -> Color(0xFF8C8C8C)
            else -> Color(0xFF4A4A4A)
        }
    }
}
