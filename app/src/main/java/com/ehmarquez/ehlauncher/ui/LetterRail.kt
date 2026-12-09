package com.ehmarquez.ehlauncher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemGestureExclusion
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ehmarquez.ehlauncher.search.LetterIndex
import com.ehmarquez.ehlauncher.search.Letters

/**
 * Right-edge letter strip: "#" at the top, then A to Z.
 *
 * Touching or dragging along it calls [onJump] straight away with the first
 * position of that letter, with no animation. Letters with no apps are dimmed and
 * jump to the next letter that has some. A big letter bubble and a haptic tick
 * mark each letter change.
 */
@Composable
fun LetterRail(
    index: LetterIndex,
    current: Char?,
    onJump: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    var size by remember { mutableStateOf(IntSize.Zero) }
    var touched by remember { mutableStateOf<Char?>(null) }
    val letters = Letters.ALL

    fun letterAt(y: Float): Char {
        val slot = (y / size.height.coerceAtLeast(1) * letters.size).toInt()
        return letters[slot.coerceIn(0, letters.lastIndex)]
    }

    Box(modifier) {
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight()
                .width(32.dp)
                .padding(end = 4.dp, top = 4.dp, bottom = 4.dp)
                // Keep Android's edge back-gesture off the rail.
                .systemGestureExclusion()
                .onSizeChanged { size = it }
                .pointerInput(index) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        var last: Char? = null
                        fun handle(y: Float) {
                            val letter = letterAt(y)
                            if (letter != last) {
                                last = letter
                                touched = letter
                                haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                                index.indexFor(letter)?.let(onJump)
                            }
                        }
                        handle(down.position.y)
                        do {
                            val event = awaitPointerEvent()
                            event.changes.firstOrNull()?.let {
                                handle(it.position.y)
                                it.consume()
                            }
                        } while (event.changes.any { it.pressed })
                        touched = null
                    }
                },
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            for (letter in letters) {
                val active = letter == (touched ?: current)
                Text(
                    text = letter.toString(),
                    fontSize = 11.sp,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                    color = if (active) MaterialTheme.colorScheme.primary else Color.White,
                    modifier = Modifier.alpha(if (index.hasApps(letter)) 1f else 0.3f),
                )
            }
        }

        touched?.let { letter ->
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 56.dp)
                    .size(72.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    letter.toString(),
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
        }
    }
}
