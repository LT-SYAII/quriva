package com.quriva.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.quriva.app.R
import com.quriva.app.ui.LocalAppText
import com.quriva.app.ui.SectionVisibility
import com.quriva.app.ui.motionTween
import com.quriva.app.ui.pressScale
import com.quriva.app.ui.theme.DisplayFontFamily

private val HomeGold = Color(0xFFDEBE80)

/**
 * Section heading that mirrors Home's section header: a plain, high-contrast
 * headline with a readable supporting line. No glass, no faded typography.
 */
@Composable
fun EditorialHeading(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = modifier.fillMaxWidth()) {
        if (!eyebrow.isNullOrBlank()) {
            Text(
                text = eyebrow,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.height(5.dp))
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface
                )
                if (!subtitle.isNullOrBlank()) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(12.dp))
                trailing()
            }
        }
    }
}

/**
 * Raised paper for content, with Quriva's existing gold wash reserved for featured cards.
 */
@Composable
fun EditorialCard(
    modifier: Modifier = Modifier,
    radius: Dp = 24.dp,
    tint: Float = 0f,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.4f
    val shape = RoundedCornerShape(radius)
    val border = BorderStroke(1.dp, colors.outlineVariant)
    val body: @Composable () -> Unit = {
        Box(modifier = Modifier.fillMaxWidth()) {
            if (tint >= 0.14f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clip(shape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    HomeGold.copy(alpha = if (dark) 0.11f else 0.19f),
                                    Color.Transparent
                                )
                            )
                        )
                )
            }
            content()
        }
    }

    if (onClick != null) {
        val interaction = remember { MutableInteractionSource() }
        Surface(
            onClick = onClick,
            interactionSource = interaction,
            modifier = modifier.pressScale(interaction),
            shape = shape,
            color = colors.surface,
            contentColor = colors.onSurface,
            border = border
        ) {
            body()
        }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = colors.surface,
            contentColor = colors.onSurface,
            border = border
        ) {
            body()
        }
    }
}

/** Flat filter pill matching Baca's controls. */
@Composable
fun EditorialPill(
    text: String,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val shape = CircleShape
    val selection = animateFloatAsState(if (selected) 1f else 0f, motionTween(200), label = "filterSelection")
    val label: @Composable () -> Unit = {
        Box(contentAlignment = Alignment.Center) {
            val padding = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            val style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium)
            Text(text, padding, color = colors.onSurfaceVariant, style = style, maxLines = 1)
            // Reveal fill and lettering together so the label keeps its contrast through the wipe.
            Box(Modifier.matchParentSize().clearAndSetSemantics {}.drawWithContent {
                val width = size.width * selection.value
                val left = if (layoutDirection == LayoutDirection.Rtl) size.width - width else 0f
                clipRect(left = left, right = left + width) { this@drawWithContent.drawContent() }
            }.background(colors.onSurface), contentAlignment = Alignment.Center) {
                Text(text, padding, color = colors.surface, style = style, maxLines = 1)
            }
        }
    }

    if (onClick != null) {
        val interaction = remember { MutableInteractionSource() }
        Surface(
            selected = selected,
            onClick = onClick,
            interactionSource = interaction,
            modifier = modifier.pressScale(interaction, 0.95f),
            shape = shape,
            color = colors.surfaceVariant,
            border = BorderStroke(1.dp, colors.outlineVariant)
        ) { label() }
    } else {
        Surface(
            modifier = modifier,
            shape = shape,
            color = colors.surfaceVariant,
            border = BorderStroke(1.dp, colors.outlineVariant)
        ) { label() }
    }
}

/** The same search field for the Quran index, search tab, and libraries. */
@Composable
fun EditorialSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    onSearch: (() -> Unit)? = null,
    imeAction: ImeAction = ImeAction.Search
) {
    val colors = MaterialTheme.colorScheme
    val text = LocalAppText.current
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        placeholder = {
            Text(placeholder, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        },
        leadingIcon = {
            Icon(painterResource(R.drawable.ic_search), null, Modifier.size(19.dp), colors.onSurfaceVariant)
        },
        trailingIcon = {
            SectionVisibility(value.isNotEmpty()) {
                IconButton(onClick = { onValueChange("") }) {
                    Icon(
                        painterResource(R.drawable.ic_close), text.s("Hapus pencarian", "Clear search"),
                        Modifier.size(17.dp), tint = colors.onSurfaceVariant
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        keyboardOptions = KeyboardOptions(imeAction = imeAction),
        keyboardActions = KeyboardActions(onSearch = { if (onSearch != null) onSearch() else focus.clearFocus() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = colors.surface,
            unfocusedContainerColor = colors.surface,
            focusedBorderColor = colors.onSurfaceVariant,
            unfocusedBorderColor = colors.outlineVariant,
            cursorColor = colors.onSurface
        )
    )
}

/** Flat empty state using Home's card rhythm. */
@Composable
fun EmptyStatePanel(
    @DrawableRes icon: Int,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    EditorialCard(
        modifier = modifier.fillMaxWidth(),
        radius = 26.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = colors.surface,
                border = BorderStroke(1.dp, colors.outlineVariant)
            ) {
                Box(modifier = Modifier.size(52.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        painter = painterResource(icon),
                        contentDescription = null,
                        tint = colors.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(Modifier.height(15.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(16.dp))
                Surface(
                    onClick = onAction,
                    shape = CircleShape,
                    color = colors.onSurface
                ) {
                    Text(
                        text = actionLabel,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.surface
                    )
                }
            }
        }
    }
}
