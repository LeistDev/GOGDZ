package io.github.leistdev.gogdz.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import androidx.wear.compose.foundation.rotary.RotaryScrollableDefaults
import androidx.wear.compose.foundation.rotary.rotaryScrollable

/**
 * Прокручиваемый список экранов GOGDZ: foundation LazyColumn с отступами под круглый экран
 * и поддержкой поворотного безеля/короны через Wear rotaryScrollable.
 * Позиция прокрутки сохраняется между переходами (rememberLazyListState).
 */
@Composable
fun WearLazyColumn(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = ScreenContentPadding,
    verticalArrangement: Arrangement.Vertical = Arrangement.spacedBy(10.dp),
    content: LazyListScope.() -> Unit,
) {
    val state = rememberLazyListState()
    val focusRequester = remember { FocusRequester() }
    val rotaryBehavior = RotaryScrollableDefaults.behavior(scrollableState = state)
    LazyColumn(
        state = state,
        modifier = modifier
            .fillMaxSize()
            .rotaryScrollable(behavior = rotaryBehavior, focusRequester = focusRequester),
        contentPadding = contentPadding,
        verticalArrangement = verticalArrangement,
        content = content,
    )
}
