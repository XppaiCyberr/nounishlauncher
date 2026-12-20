package com.nounish.launcher.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import kotlin.math.abs

@Composable
fun Modifier.launcherGestures(
    onSwipeUp: () -> Unit = {},
    onSwipeDown: () -> Unit = {},
    onSwipeLeft: () -> Unit = {},
    onSwipeRight: () -> Unit = {},
    onDoubleTap: (() -> Unit)? = null,
    onLongPress: () -> Unit = {},
    onTap: () -> Unit = {},
    onPullDownDelta: ((Float) -> Unit)? = null,
    onPullDownRelease: (() -> Unit)? = null,
    enableSwipeLeftGesture: Boolean = true,
    enableSwipeRightGesture: Boolean = true
): Modifier {
    val currentOnSwipeUp by rememberUpdatedState(onSwipeUp)
    val currentOnSwipeDown by rememberUpdatedState(onSwipeDown)
    val currentOnSwipeLeft by rememberUpdatedState(onSwipeLeft)
    val currentOnSwipeRight by rememberUpdatedState(onSwipeRight)
    val currentOnDoubleTap by rememberUpdatedState(onDoubleTap)
    val currentOnLongPress by rememberUpdatedState(onLongPress)
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnPullDownDelta by rememberUpdatedState(onPullDownDelta)
    val currentOnPullDownRelease by rememberUpdatedState(onPullDownRelease)

    return this
        .pointerInput(onDoubleTap != null) {
            detectTapGestures(
                onTap = { currentOnTap() },
                onDoubleTap = if (onDoubleTap != null) {
                    { currentOnDoubleTap?.invoke() }
                } else {
                    null
                },
                onLongPress = { currentOnLongPress() }
            )
        }
        .pointerInput(Unit) {
            var totalY = 0f
            val swipeThreshold = 80f

            detectVerticalDragGestures(
                onDragStart = {
                    totalY = 0f
                },
                onDragEnd = {
                    currentOnPullDownRelease?.invoke()
                    if (totalY < -swipeThreshold) {
                        currentOnSwipeUp()
                    } else if (totalY > swipeThreshold) {
                        currentOnSwipeDown()
                    }
                },
                onDragCancel = {
                    currentOnPullDownRelease?.invoke()
                },
                onVerticalDrag = { change, dragAmount ->
                    change.consume()
                    totalY += dragAmount
                    if (totalY > 0f) {
                        currentOnPullDownDelta?.invoke(totalY)
                    } else {
                        currentOnPullDownDelta?.invoke(0f)
                    }
                }
            )
        }
        .then(
            if (enableSwipeLeftGesture || enableSwipeRightGesture) {
                Modifier.pointerInput(enableSwipeLeftGesture, enableSwipeRightGesture) {
                    val swipeThreshold = 80f
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var totalX = 0f
                        val dragChange = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
                            val wantsDirection = (overSlop < 0f && enableSwipeLeftGesture) ||
                                (overSlop > 0f && enableSwipeRightGesture)
                            if (wantsDirection) {
                                totalX = overSlop
                                change.consume()
                            }
                        }
                        if (dragChange != null) {
                            val finished = horizontalDrag(dragChange.id) { change ->
                                val dx = change.positionChange().x
                                totalX += dx
                                change.consume()
                            }
                            if (finished && abs(totalX) > swipeThreshold) {
                                if (totalX < -swipeThreshold && enableSwipeLeftGesture) {
                                    currentOnSwipeLeft()
                                } else if (totalX > swipeThreshold && enableSwipeRightGesture) {
                                    currentOnSwipeRight()
                                }
                            }
                        }
                    }
                }
            } else {
                Modifier
            }
        )
}
