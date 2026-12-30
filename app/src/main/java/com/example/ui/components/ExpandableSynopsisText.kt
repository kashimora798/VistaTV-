package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import com.example.ui.theme.NovaTheme

/**
 * Displays a synopsis clamped to [collapsedMaxLines] (default 3) with an inline highlighted
 * "Show more" / "Show less" text link (no pill or button background) when the text overflows.
 */
@Composable
fun ExpandableSynopsisText(
  text: String,
  style: TextStyle,
  color: Color,
  modifier: Modifier = Modifier,
  collapsedMaxLines: Int = 3,
  highlightColor: Color? = null,
  onDarkBackground: Boolean = false,
  testTag: String = "expandable_synopsis_text",
) {
  val colors = NovaTheme.colors
  val cleaned = remember(text) { text.trim() }
  if (cleaned.isEmpty()) return

  val resolvedHighlight =
    highlightColor
      ?: when {
        onDarkBackground ->
          if (colors.accentBlue.luminance() < 0.16f) Color.White else colors.accentBlue
        colors.isDark ->
          if (colors.accentBlue.luminance() < 0.16f) Color.White else colors.accentBlue
        else ->
          if (colors.accentBlue.luminance() > 0.78f) colors.textPrimary else colors.accentBlue
      }

  var expanded by remember(cleaned) { mutableStateOf(false) }
  val textMeasurer = rememberTextMeasurer()

  BoxWithConstraints(
    modifier =
      modifier
        .fillMaxWidth()
        .animateContentSize(
          animationSpec =
            spring(
              dampingRatio = Spring.DampingRatioNoBouncy,
              stiffness = Spring.StiffnessMedium,
            )
        ),
  ) {
    val maxWidthPx = constraints.maxWidth
    val layoutData =
      remember(cleaned, style, resolvedHighlight, maxWidthPx, collapsedMaxLines) {
        if (maxWidthPx <= 0) {
          Triple(false, buildAnnotatedString { append(cleaned) }, buildAnnotatedString { append(cleaned) })
        } else {
          val baseResult =
            textMeasurer.measure(
              text = cleaned,
              style = style,
              maxLines = collapsedMaxLines,
              constraints = Constraints(maxWidth = maxWidthPx),
            )
          val overflows = baseResult.hasVisualOverflow
          if (!overflows) {
            val plain = buildAnnotatedString { append(cleaned) }
            Triple(false, plain, plain)
          } else {
            val showMoreSuffix = "… Show more"
            val lastLineIdx = (baseResult.lineCount - 1).coerceAtLeast(0)
            var endIdx =
              baseResult.getLineEnd(lastLineIdx, visibleEnd = true).coerceIn(0, cleaned.length)
            var collapsedStr =
              buildAnnotatedString {
                append(cleaned.substring(0, endIdx).trimEnd(' ', ',', ';', ':', '-', '—'))
                append("… ")
                withStyle(
                  SpanStyle(
                    color = resolvedHighlight,
                    fontWeight = FontWeight.SemiBold,
                  )
                ) {
                  append("Show more")
                }
              }

            // Trim characters until the inline "… Show more" fits cleanly inside collapsedMaxLines.
            while (endIdx > 0) {
              val candidate =
                textMeasurer.measure(
                  text = collapsedStr,
                  style = style,
                  maxLines = collapsedMaxLines,
                  constraints = Constraints(maxWidth = maxWidthPx),
                )
              if (!candidate.hasVisualOverflow && candidate.lineCount <= collapsedMaxLines) {
                break
              }
              val step =
                if (endIdx > showMoreSuffix.length + 12) 4 else 1
              val nextIdx = (endIdx - step).coerceAtLeast(0)
              // Prefer snapping back to a clean word boundary when close.
              val boundaryIdx =
                cleaned.lastIndexOf(' ', startIndex = nextIdx).takeIf { it > nextIdx - 12 && it > 0 }
                  ?: nextIdx
              endIdx = boundaryIdx
              collapsedStr =
                buildAnnotatedString {
                  append(cleaned.substring(0, endIdx).trimEnd(' ', ',', ';', ':', '-', '—'))
                  append("… ")
                  withStyle(
                    SpanStyle(
                      color = resolvedHighlight,
                      fontWeight = FontWeight.SemiBold,
                    )
                  ) {
                    append("Show more")
                  }
                }
            }

            val expandedStr =
              buildAnnotatedString {
                append(cleaned)
                append(" ")
                withStyle(
                  SpanStyle(
                    color = resolvedHighlight,
                    fontWeight = FontWeight.SemiBold,
                  )
                ) {
                  append("Show less")
                }
              }
            Triple(true, collapsedStr, expandedStr)
          }
        }
      }

    val (canExpand, collapsedText, expandedText) = layoutData
    val displayed = if (canExpand && expanded) expandedText else collapsedText

    Text(
      text = displayed,
      style = style,
      color = color,
      maxLines = if (expanded) Int.MAX_VALUE else collapsedMaxLines,
      modifier =
        Modifier.fillMaxWidth()
          .then(
            if (canExpand) {
              Modifier.clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = { expanded = !expanded },
              )
            } else {
              Modifier
            }
          )
          .testTag(testTag),
    )
  }
}
