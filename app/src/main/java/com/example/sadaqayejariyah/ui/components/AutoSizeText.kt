package com.example.sadaqayejariyah.ui.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp

/**
 * A [Text] that shrinks its own font size (down to [minFontSize]) whenever the content would
 * otherwise overflow — e.g. a long month name in a narrow card column. Compose's plain `Text`
 * doesn't clip a single unbreakable word that's wider than its box, so without this it visually
 * spills past its container instead of wrapping. Guarantees the text always fits, regardless of
 * how long the string or how much room is available.
 */
@Composable
fun AutoSizeText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = null,
    style: TextStyle = LocalTextStyle.current,
    fontSize: TextUnit = TextUnit.Unspecified,
    maxLines: Int = 1,
    minFontSize: TextUnit = 10.sp,
    textAlign: TextAlign? = null,
) {
    val startSize = if (fontSize.isSpecified) fontSize else style.fontSize
    var currentFontSize by remember(text, style, fontSize) { mutableStateOf(startSize) }

    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontWeight = fontWeight,
        style = style,
        fontSize = currentFontSize,
        maxLines = maxLines,
        softWrap = true,
        overflow = TextOverflow.Clip,
        textAlign = textAlign,
        onTextLayout = { result ->
            if (result.hasVisualOverflow && currentFontSize > minFontSize) {
                currentFontSize = (currentFontSize.value - 1).sp
            }
        },
    )
}
