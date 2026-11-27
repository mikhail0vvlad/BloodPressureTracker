package app.bpdiary.mom.entry

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.drop
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun WheelPicker(
    range: IntRange,
    value: Int,
    onValueChange: (Int) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    onScrollingChange: (Boolean) -> Unit = {},
) {
    val rowHeight = 62.dp
    val list = rememberLazyListState(initialFirstVisibleItemIndex = value - range.first)
    val onChange by rememberUpdatedState(onValueChange)
    val onScroll by rememberUpdatedState(onScrollingChange)
    val center by remember {
        derivedStateOf {
            val layout = list.layoutInfo
            val midpoint = (layout.viewportStartOffset + layout.viewportEndOffset) / 2
            layout.visibleItemsInfo.minByOrNull { abs(it.offset + it.size / 2 - midpoint) }?.index
        }
    }

    LaunchedEffect(value) {
        val index = value - range.first
        if (!list.isScrollInProgress && center != index) list.scrollToItem(index)
    }
    LaunchedEffect(list, range) {
        snapshotFlow { list.isScrollInProgress }.drop(1).collect { scrolling ->
            if (!scrolling) center?.let { onChange(range.first + it) }
            onScroll(scrolling)
        }
    }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, fontSize = 22.sp, fontWeight = FontWeight.Medium, maxLines = 1)
        Box(
            Modifier.fillMaxWidth().height(rowHeight * 3).semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(
                    value.toFloat(), range.first.toFloat()..range.last.toFloat(), range.last - range.first - 1,
                )
                setProgress {
                    onChange(it.roundToInt().coerceIn(range))
                    true
                }
            },
        ) {
            Box(
                Modifier.align(Alignment.Center).fillMaxWidth().height(rowHeight)
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(16.dp)),
            )
            LazyColumn(
                state = list,
                contentPadding = PaddingValues(vertical = rowHeight),
                flingBehavior = rememberSnapFlingBehavior(list),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(range.last - range.first + 1) { index ->
                    val number = range.first + index
                    val selected = index == (center ?: value - range.first)
                    Box(
                        Modifier.fillMaxWidth().height(rowHeight).clickable { onChange(number) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            number.toString(),
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = if (selected) 48.sp else 28.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }
        }
    }
}
