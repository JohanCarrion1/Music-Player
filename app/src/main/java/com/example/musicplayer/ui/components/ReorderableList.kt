package com.example.musicplayer.ui.components

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

@Composable
fun <T> ReorderableList(
    items: List<T>,
    itemKey: (T) -> Any,
    rowHeightDp: Float = 72f,
    onMove: (from: Int, to: Int) -> Unit,
    content: @Composable (index: Int, item: T) -> Unit,
) {
    val density = LocalDensity.current
    val rowHeightPx = with(density) { rowHeightDp.dp.toPx() }
    var draggedIndex by remember { mutableStateOf<Int?>(null) }
    var dragAccumulator by remember { mutableStateOf(0f) }

    LazyColumn(modifier = Modifier.fillMaxWidth()) {
        itemsIndexed(items, key = { index, item -> itemKey(item) }) { index, item ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(index) {
                        detectDragGesturesAfterLongPress(
                            onDragStart = {
                                draggedIndex = index
                                dragAccumulator = 0f
                            },
                            onDragEnd = {
                                draggedIndex = null
                                dragAccumulator = 0f
                            },
                            onDragCancel = {
                                draggedIndex = null
                                dragAccumulator = 0f
                            },
                        ) { change, dragAmount ->
                            change.consume()
                            dragAccumulator += dragAmount.y
                            val maxSteps = (dragAccumulator / rowHeightPx).toInt()
                            if (maxSteps != 0) {
                                val newIndex = (index + maxSteps).coerceIn(0, items.lastIndex)
                                if (newIndex != index) {
                                    onMove(index, newIndex)
                                    dragAccumulator -= maxSteps * rowHeightPx
                                } else {
                                    dragAccumulator = 0f
                                }
                            }
                        }
                    },
            ) {
                content(index, item)
            }
        }
    }
}