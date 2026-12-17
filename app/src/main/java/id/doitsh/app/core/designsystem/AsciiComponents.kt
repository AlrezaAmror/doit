package id.doitsh.app.core.designsystem

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * Kontainer berbingkai 1px dengan header ASCII gaya terminal (┌─ TITLE ───┐ ... └───────────┘).
 * Tanpa rounded corners dan tanpa shadow.
 */
@Composable
fun AsciiBox(
    title: String,
    modifier: Modifier = Modifier,
    borderColor: Color = TerminalColors.Border,
    titleColor: Color = TerminalColors.PhosphorGreen,
    trailingHeaderText: String? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(TerminalColors.Surface)
            .border(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(TerminalColors.SurfaceElevated)
                .border(1.dp, borderColor)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "┌─ $title",
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = titleColor
            )
            if (trailingHeaderText != null) {
                Text(
                    text = "$trailingHeaderText ─┐",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 11.sp,
                    color = TerminalColors.MutedText
                )
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            content = content
        )
    }
}

@Composable
fun TerminalButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = TerminalColors.PhosphorGreen,
    filled: Boolean = false
) {
    Box(
        modifier = modifier
            .background(if (filled) accentColor else TerminalColors.Background)
            .border(1.dp, accentColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "[$label]",
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = if (filled) TerminalColors.Background else accentColor
        )
    }
}

@Composable
fun ShellPromptHeader(
    path: String,
    modifier: Modifier = Modifier,
    userHandle: String = "user"
) {
    val transition = rememberInfiniteTransition(label = "cursor")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "cursor_alpha"
    )
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$userHandle@ledger:~/$path$ ",
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = TerminalColors.PhosphorGreen
        )
        Box(
            modifier = Modifier
                .width(7.dp)
                .height(14.dp)
                .background(TerminalColors.PhosphorGreen.copy(alpha = alpha))
        )
    }
}

/**
 * Grafik bar ASCII: contoh `food ████████░░ 80%`
 */
@Composable
fun AsciiProgressBar(
    label: String,
    percent: Int,
    trailingText: String,
    barColor: Color = TerminalColors.PhosphorGreen,
    blocks: Int = 12
) {
    val clamped = percent.coerceIn(0, 100)
    val filledCount = ((clamped / 100.0) * blocks).toInt().coerceIn(0, blocks)
    val emptyCount = blocks - filledCount
    val barString = "█".repeat(filledCount) + "░".repeat(emptyCount)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label.padEnd(11).take(11),
            fontFamily = JetBrainsMonoFamily,
            fontSize = 12.sp,
            color = TerminalColors.PhosphorDim
        )
        Text(
            text = "$barString ${percent.toString().padStart(3)}%",
            fontFamily = JetBrainsMonoFamily,
            fontSize = 12.sp,
            color = barColor
        )
        Text(
            text = trailingText,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 11.sp,
            color = TerminalColors.Cyan
        )
    }
}

@Composable
fun CommandBar(
    value: String,
    onValueChange: (String) -> Unit,
    onExecute: () -> Unit,
    modifier: Modifier = Modifier,
    userHandle: String = "user"
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(TerminalColors.SurfaceElevated)
            .border(1.dp, TerminalColors.BorderActive)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "$userHandle@ledger:~$ ",
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            color = TerminalColors.PhosphorGreen
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            textStyle = TextStyle(
                fontFamily = JetBrainsMonoFamily,
                fontSize = 12.sp,
                color = TerminalColors.Cyan
            ),
            cursorBrush = SolidColor(TerminalColors.PhosphorGreen),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onExecute() }),
            decorationBox = { innerTextField ->
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (value.isEmpty()) {
                        Text(
                            text = "add -50000 makan #food | help",
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 12.sp,
                            color = TerminalColors.MutedText
                        )
                    }
                    innerTextField()
                }
            },
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(8.dp))
        TerminalButton(label = "RUN", onClick = onExecute)
    }
}

@Composable
fun ScanlineOverlay(enabled: Boolean) {
    if (!enabled) return
    Canvas(modifier = Modifier.fillMaxSize()) {
        var y = 0f
        val step = 6f
        while (y < size.height) {
            drawLine(
                color = Color.Black.copy(alpha = 0.14f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1.5f
            )
            y += step
        }
    }
}

@Composable
fun TypewriterText(
    fullText: String,
    enabled: Boolean,
    charDelayMs: Long = 10L,
    color: Color = TerminalColors.PhosphorGreen,
    onFinished: () -> Unit = {}
) {
    var visibleCount by remember(fullText, enabled) {
        mutableStateOf(if (enabled) 0 else fullText.length)
    }

    LaunchedEffect(fullText, enabled) {
        if (!enabled) {
            visibleCount = fullText.length
            onFinished()
            return@LaunchedEffect
        }
        for (i in 1..fullText.length) {
            visibleCount = i
            delay(charDelayMs)
        }
        onFinished()
    }

    Text(
        text = fullText.take(visibleCount),
        fontFamily = JetBrainsMonoFamily,
        fontSize = 12.sp,
        lineHeight = 18.sp,
        color = color
    )
}
