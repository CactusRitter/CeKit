package com.ce.kit.widget

import android.appwidget.AppWidgetManager
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.core.os.BundleCompat
import androidx.glance.GlanceModifier
import androidx.glance.appwidget.LocalAppWidgetOptions
import androidx.glance.appwidget.lazy.LazyListScope
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height

/**
 * The sizes the launcher reports for a widget in its [options]; in `SizeMode.Exact` Glance renders one layout per
 * distinct size. From Android 12 on the launcher lists them (foldables up to four), before that they are portrait and
 * landscape. Empty when the launcher reports nothing.
 */
fun reportedSizes(options: Bundle): List<DpSize> {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val sizes = BundleCompat.getParcelableArrayList(options, AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
        if (!sizes.isNullOrEmpty()) return sizes.map { DpSize(it.width.dp, it.height.dp) }.distinct()
    }
    val minWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
    val maxWidth = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
    val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
    val maxHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
    if (minWidth == 0 || maxWidth == 0 || minHeight == 0 || maxHeight == 0) return emptyList()
    return listOf(DpSize(minWidth.dp, maxHeight.dp), DpSize(maxWidth.dp, minHeight.dp)).distinct()
}

/**
 * Rows a widget list holds at most. From Android 12 on a list goes to the launcher in one binder transaction with all
 * its rows, which fails above about a megabyte.
 */
const val MAX_LIST_ROWS = 60

/** [MAX_LIST_ROWS] shared by the layouts of [layouts] sizes, as `SizeMode.Exact` sends a list for each. */
fun listRowLimit(layouts: Int): Int = (MAX_LIST_ROWS / layouts.coerceAtLeast(1)).coerceAtLeast(MIN_LIST_ROWS)

/** The rows a list of the widget being composed (in `SizeMode.Exact`) may have. */
@Composable
fun widgetRowLimit(): Int = listRowLimit(reportedSizes(LocalAppWidgetOptions.current).size)

private const val MIN_LIST_ROWS = 10

/** Item ids of the last lines of a list: below the ids an app gives, above the range Glance reserves for items without one. */
const val MORE_ROW_ID = -(1L shl 40)
private const val END_ROW_ID = -(1L shl 41)

/** Some air after the last row: the list itself runs down to the card's edge. */
fun LazyListScope.widgetListEnd() = item(itemId = END_ROW_ID) { Box(GlanceModifier.fillMaxWidth().height(10.dp)) {} }
