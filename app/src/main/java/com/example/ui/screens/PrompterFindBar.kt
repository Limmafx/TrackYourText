package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.i18n.LocalStrings
import com.example.data.local.ScrollMode
import com.example.domain.ScriptBlock
import com.example.domain.ScriptSearchMatch
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StudioAmber
import com.example.ui.theme.StudioBg
import com.example.ui.theme.StudioCyan
import com.example.ui.theme.StudioOutline
import com.example.ui.theme.StudioPrimaryBlue
import com.example.ui.theme.StudioRecRed
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioTextPrimary
import com.example.ui.theme.StudioTextSecondary

/**
 * Floating Word-style Find & Jump bar inside PrompterScreen.
 * Users can type any word, phrase, or sentence and step Up/Down through all matches
 * with live match counter ("2 / 7") and instant scroll alignment to the Reading Guide Line.
 */
@Composable
fun PrompterFindBar(
    query: String,
    activeMatchIndex: Int,
    totalMatches: Int,
    onQueryChange: (String) -> Unit,
    onPrevMatch: () -> Unit,
    onNextMatch: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalStrings.current
    val focusRequester = remember { FocusRequester() }
    val hasMatches = totalMatches > 0

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = StudioSurface.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, StudioPrimaryBlue.copy(alpha = 0.55f)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 640.dp)
                .testTag("prompter_find_bar")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = s.findInScriptBtn,
                    tint = StudioPrimaryBlue,
                    modifier = Modifier
                        .padding(start = 6.dp, end = 6.dp)
                        .size(20.dp)
                )

                // Compact borderless studio input field
                Surface(
                    color = StudioBg,
                    border = BorderStroke(1.dp, StudioOutline.copy(alpha = 0.7f)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.CenterStart,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        if (query.isEmpty()) {
                            Text(
                                text = s.findInScriptHint,
                                style = MaterialTheme.typography.bodyMedium,
                                color = StudioTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = query,
                            onValueChange = onQueryChange,
                            singleLine = true,
                            textStyle = TextStyle(
                                color = StudioTextPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            cursorBrush = SolidColor(StudioPrimaryBlue),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(
                                onSearch = { if (hasMatches) onNextMatch() }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(focusRequester)
                                .testTag("prompter_find_input")
                        )
                    }
                }

                // Live Match Counter Pill ("2 / 7" or "0 / 0")
                if (query.isNotBlank()) {
                    Surface(
                        color = if (hasMatches) StudioAmber.copy(alpha = 0.16f) else StudioRecRed.copy(alpha = 0.15f),
                        border = BorderStroke(
                            1.dp,
                            if (hasMatches) StudioAmber.copy(alpha = 0.55f) else StudioRecRed.copy(alpha = 0.5f)
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.padding(start = 4.dp)
                    ) {
                        val label = if (hasMatches) {
                            "${activeMatchIndex + 1}/$totalMatches"
                        } else {
                            "0/0"
                        }
                        Text(
                            text = label,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (hasMatches) StudioAmber else StudioRecRed,
                            maxLines = 1,
                            modifier = Modifier
                                .padding(horizontal = 7.dp, vertical = 5.dp)
                                .testTag("prompter_find_counter")
                        )
                    }
                }

                // Up arrow -> previous occurrence (Word-style)
                IconButton(
                    onClick = onPrevMatch,
                    enabled = hasMatches,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("prompter_find_prev")
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowUp,
                        contentDescription = s.findPrevMatch,
                        tint = if (hasMatches) StudioTextPrimary else StudioTextSecondary.copy(alpha = 0.4f)
                    )
                }

                // Down arrow -> next occurrence (Word-style)
                IconButton(
                    onClick = onNextMatch,
                    enabled = hasMatches,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("prompter_find_next")
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = s.findNextMatch,
                        tint = if (hasMatches) StudioTextPrimary else StudioTextSecondary.copy(alpha = 0.4f)
                    )
                }

                // Close search bar
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("prompter_find_close")
                ) {
                    Surface(
                        color = StudioSurfaceElevated,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = s.close,
                            tint = StudioTextPrimary,
                            modifier = Modifier
                                .padding(5.dp)
                                .size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Renders a single [ScriptBlock] inside PrompterScreen (reused across Pass 1 and Circular Loop Pass 2)
 * with live Voice Tracking word highlight and Word-style Find match highlighting.
 */
@Composable
fun PrompterScriptBlockView(
    block: ScriptBlock,
    isBroadcastClean: Boolean,
    scrollMode: ScrollMode,
    activeTokenIndex: Int,
    fontFamily: FontFamily,
    effectiveFontSizeSp: Float,
    lineSpacingMultiplier: Float,
    textColor: Color,
    cueColor: Color,
    blockMatches: List<ScriptSearchMatch>,
    activeMatchIndex: Int,
    onTextLayout: ((TextLayoutResult) -> Unit)?
) {
    when (block) {
        is ScriptBlock.SectionHeader -> {
            if (!isBroadcastClean) {
                val prefix = "▸ "
                val body = block.title.uppercase()
                val fullLen = prefix.length + body.length
                val annotated = buildAnnotatedString {
                    append(prefix)
                    append(body)
                    blockMatches.forEach { m ->
                        val start = (prefix.length + m.startCharInBlock).coerceIn(0, fullLen)
                        val end = (prefix.length + m.endCharInBlock).coerceIn(start, fullLen)
                        if (end > start) {
                            val isActive = m.matchIndex == activeMatchIndex
                            addStyle(
                                style = SpanStyle(
                                    color = if (isActive) Color.Black else StudioTextPrimary,
                                    background = if (isActive) StudioAmber else StudioAmber.copy(alpha = 0.34f),
                                    fontWeight = FontWeight.Bold
                                ),
                                start = start,
                                end = end
                            )
                        }
                    }
                }
                Surface(
                    color = StudioPrimaryBlue.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, StudioPrimaryBlue.copy(alpha = 0.42f)),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = annotated,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = StudioCyan,
                        onTextLayout = { layout -> onTextLayout?.invoke(layout) },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        is ScriptBlock.StageCue -> {
            if (!isBroadcastClean) {
                val raw = "(${block.text})"
                val annotated = buildAnnotatedString {
                    append(raw)
                    blockMatches.forEach { m ->
                        val start = (1 + m.startCharInBlock).coerceIn(0, raw.length)
                        val end = (1 + m.endCharInBlock).coerceIn(start, raw.length)
                        if (end > start) {
                            val isActive = m.matchIndex == activeMatchIndex
                            addStyle(
                                style = SpanStyle(
                                    color = if (isActive) Color.Black else StudioTextPrimary,
                                    background = if (isActive) StudioAmber else StudioAmber.copy(alpha = 0.34f),
                                    fontWeight = FontWeight.Bold
                                ),
                                start = start,
                                end = end
                            )
                        }
                    }
                }
                Text(
                    text = annotated,
                    fontFamily = fontFamily,
                    fontSize = (effectiveFontSizeSp * 0.62f).coerceAtLeast(15f).sp,
                    fontStyle = FontStyle.Italic,
                    color = cueColor.copy(alpha = 0.72f),
                    onTextLayout = { layout -> onTextLayout?.invoke(layout) }
                )
            }
        }

        is ScriptBlock.SpokenParagraph -> {
            val annotated = buildAnnotatedString {
                block.spans.forEach { span ->
                    when {
                        span.isCue -> if (!isBroadcastClean) {
                            withStyle(
                                SpanStyle(
                                    color = cueColor.copy(alpha = 0.68f),
                                    fontStyle = FontStyle.Italic,
                                    fontSize = (effectiveFontSizeSp * 0.65f).sp
                                )
                            ) { append(span.text) }
                        }

                        scrollMode == ScrollMode.VOICE &&
                            span.tokenIndex == activeTokenIndex -> {
                            withStyle(SpanStyle(color = Color.White, background = StudioPrimaryBlue)) {
                                append(span.text)
                            }
                        }

                        scrollMode == ScrollMode.VOICE &&
                            span.tokenIndex != null &&
                            span.tokenIndex < activeTokenIndex -> {
                            withStyle(SpanStyle(color = textColor.copy(alpha = 0.45f))) {
                                append(span.text)
                            }
                        }

                        else -> withStyle(SpanStyle(color = textColor)) { append(span.text) }
                    }
                }
                val totalLen = length
                blockMatches.forEach { m ->
                    val start = m.startCharInBlock.coerceIn(0, totalLen)
                    val end = m.endCharInBlock.coerceIn(start, totalLen)
                    if (end > start) {
                        val isActive = m.matchIndex == activeMatchIndex
                        addStyle(
                            style = SpanStyle(
                                color = if (isActive) Color.Black else textColor,
                                background = if (isActive) StudioAmber else StudioAmber.copy(alpha = 0.34f),
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold
                            ),
                            start = start,
                            end = end
                        )
                    }
                }
            }
            Text(
                text = annotated,
                fontFamily = fontFamily,
                fontSize = effectiveFontSizeSp.sp,
                lineHeight = (effectiveFontSizeSp * lineSpacingMultiplier).sp,
                fontWeight = FontWeight.Medium,
                onTextLayout = { layout -> onTextLayout?.invoke(layout) }
            )
        }
    }
}
