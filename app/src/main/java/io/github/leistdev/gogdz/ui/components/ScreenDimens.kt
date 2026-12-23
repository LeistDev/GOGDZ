package io.github.leistdev.gogdz.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp

/**
 * Отступы прокручиваемых экранов под круглый экран 432×432 (≈203 dp):
 * сверху и снизу оставляем место, чтобы заголовок и нижние элементы не срезались дугой.
 */
val ScreenContentPadding = PaddingValues(start = 16.dp, top = 44.dp, end = 16.dp, bottom = 40.dp)
