package com.ce.kit.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Build
import android.util.TypedValue
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.ce.kit.R
import com.ce.kit.ui.glass.GlassTokens
import com.ce.kit.ui.theme.CeAppearance
import com.ce.kit.ui.theme.ThemeMode
import com.ce.kit.ui.theme.glassColors
import com.ce.kit.ui.theme.glassScheme
import androidx.glance.color.ColorProvider as DayNightColorProvider

/** Sizes and type of the home screen widgets of every Ce app: those of Celander, which are the model for the rest. */
object WidgetTokens {
    val corner = 24.dp
    val padding = 16.dp

    /** The header of a widget that sizes its drawing by it (a month, a year). */
    val headerHeight = 48.dp

    /** What a tap on a header button reaches. */
    val iconTarget = 40.dp
    val icon = 22.dp

    /** The disc of the main button and the icon on it. */
    val mainButton = 30.dp
    val mainIcon = 18.dp

    /** The colour bar in front of a row (its calendar, its mail account). */
    val bar = 4.dp
    val barHeight = 16.dp
    val titleSize = 17.sp
    val titleSizeNarrow = 15.sp
    val subtitleSize = 13.sp
    val bodySize = 14.sp
    val smallSize = 12.sp
    val sectionSize = 13.sp
}

/** Up to this width a widget is narrow: it leaves out what does not fit instead of cutting it. */
val NARROW_WIDGET = 230.dp

/** The card's colour, before its opacity. */
val WidgetCardLight = Color.White
val WidgetCardDark = Color(0xFF121318)

/**
 * The colours of a widget, from the look chosen in the app ([look]: theme and accent). Following the system, every
 * colour is a day and night pair the launcher switches by itself; with a fixed theme it is a single one. [transparency]
 * is the widgets' own (0 to 1), apart from the app's glass.
 */
open class WidgetColors(look: CeAppearance, private val transparency: Float = GlassTokens.DEFAULT_TRANSPARENCY) {
    private val mode = look.themeMode
    private val palette = look.accentPalette
    private val glassLight = glassColors(dark = false, look.transparency, palette)
    private val glassDark = glassColors(dark = true, look.transparency, palette)
    protected val light = glassScheme(dark = false, palette, glassLight)
    protected val dark = glassScheme(dark = true, palette, glassDark)

    protected fun pair(day: Color, night: Color): ColorProvider = when (mode) {
        ThemeMode.SYSTEM -> DayNightColorProvider(day = day, night = night)
        ThemeMode.LIGHT -> ColorProvider(day)
        ThemeMode.DARK -> ColorProvider(night)
    }

    val card = pair(
        WidgetCardLight.copy(alpha = GlassTokens.widgetAlpha(transparency, dark = false)),
        WidgetCardDark.copy(alpha = GlassTokens.widgetAlpha(transparency, dark = true)),
    )
    val ink = pair(light.onSurface, dark.onSurface)
    val secondary = pair(light.onSurfaceVariant, dark.onSurfaceVariant)
    val accent = pair(light.primary, dark.primary)
    val onAccent = pair(light.onPrimary, dark.onPrimary)
    val danger = pair(light.error, dark.error)
    val divider = pair(light.onSurface.copy(alpha = 0.08f), dark.onSurface.copy(alpha = 0.08f))

    /** A tile on the card, and the same when what it stands for is on. */
    val chip = pair(light.onSurface.copy(alpha = 0.07f), dark.onSurface.copy(alpha = 0.10f))
    val chipOn = pair(palette.lightContainer, palette.darkContainer)
    val transparent = ColorProvider(Color.Transparent)

    /** The card's thin light edge. A widget has no blur to set its edge off, so on a dark card it shines brighter than in the app. */
    internal val rim = pair(glassLight.borderTop, glassDark.borderTop.copy(alpha = 0.4f))

    /** The sheen from above of the app's glass, for the day or night card. */
    internal val sheen: Int = when (mode) {
        ThemeMode.SYSTEM -> R.drawable.ce_widget_glass
        ThemeMode.LIGHT -> R.drawable.ce_widget_glass_light
        ThemeMode.DARK -> R.drawable.ce_widget_glass_dark
    }

    /** The card before Android 12, which cannot switch colours by itself: the one for the theme the system shows now. */
    internal fun legacyCard(context: Context): Color {
        val dark = when (mode) {
            ThemeMode.SYSTEM -> context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }
        return (if (dark) WidgetCardDark else WidgetCardLight).copy(alpha = GlassTokens.widgetAlpha(transparency, dark))
    }
}

/**
 * The glass card every widget sits on: a translucent fill, a sheen from above and a light rim. It fills the whole
 * widget: a widget cannot blur what is behind it, and a shadow outside the card shows as a dark frame on light
 * wallpapers. Before Android 12 there is no rounded clipping, so a rounded drawable is used instead.
 */
@Composable
fun WidgetCard(colors: WidgetColors, modifier: GlanceModifier = GlanceModifier, content: @Composable () -> Unit) {
    val surface = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        GlanceModifier.background(colors.card).cornerRadius(WidgetTokens.corner)
    } else {
        GlanceModifier.background(ImageProvider(R.drawable.ce_widget_card), colorFilter = ColorFilter.tint(ColorProvider(colors.legacyCard(LocalContext.current))))
    }
    val fill = GlanceModifier.fillMaxSize()
    Box(modifier.fillMaxSize().appWidgetBackground().then(surface)) {
        Image(ImageProvider(colors.sheen), contentDescription = null, modifier = fill, contentScale = ContentScale.FillBounds)
        Image(ImageProvider(R.drawable.ce_widget_rim), contentDescription = null, modifier = fill, contentScale = ContentScale.FillBounds, colorFilter = ColorFilter.tint(colors.rim))
        content()
    }
}

/**
 * A widget with a header and a list: the card with the common margins. The list runs down to the card's edge and ends
 * with [widgetListEnd].
 */
@Composable
fun WidgetPage(colors: WidgetColors, content: @Composable ColumnScope.() -> Unit) = WidgetCard(colors) {
    Column(GlanceModifier.fillMaxSize().padding(start = WidgetTokens.padding, end = WidgetTokens.padding, top = 6.dp), content = content)
}

/**
 * Centred heading with an optional second line. [leading] and [trailing] get the same width on both sides ([sideSlots]
 * icon buttons each), so the heading stays in the middle; without a [leading] button a widget too narrow for that gives
 * its place to the title. Grids pass a fixed [height] because they size their drawing by it; lists let the header grow
 * with the font.
 */
@Composable
fun WidgetHeader(
    title: String,
    colors: WidgetColors,
    onTitle: Action,
    sideSlots: Int,
    subtitle: String? = null,
    height: Dp? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: @Composable () -> Unit = {},
) {
    val narrow = LocalSize.current.width < NARROW_WIDGET
    val side = WidgetTokens.iconTarget * sideSlots
    val rowModifier = if (height != null) GlanceModifier.fillMaxWidth().height(height) else GlanceModifier.fillMaxWidth().padding(vertical = 4.dp)
    Row(rowModifier, verticalAlignment = Alignment.CenterVertically) {
        if (leading != null || !narrow) Row(GlanceModifier.width(side), verticalAlignment = Alignment.CenterVertically) { leading?.invoke() }
        Column(GlanceModifier.defaultWeight().clickable(onTitle), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                title,
                style = TextStyle(
                    color = colors.ink,
                    fontSize = if (narrow) WidgetTokens.titleSizeNarrow else WidgetTokens.titleSize,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                ),
                maxLines = 1,
            )
            if (!subtitle.isNullOrEmpty()) {
                Text(
                    subtitle,
                    style = TextStyle(color = colors.secondary, fontSize = WidgetTokens.subtitleSize, textAlign = TextAlign.Center),
                    maxLines = 1,
                )
            }
        }
        Row(GlanceModifier.width(side), horizontalAlignment = Alignment.End, verticalAlignment = Alignment.CenterVertically) { trailing() }
    }
}

/** A plain icon of the header (an arrow, the search). */
@Composable
fun WidgetIconButton(@DrawableRes icon: Int, description: String, tint: ColorProvider, onClick: Action, width: Dp = WidgetTokens.iconTarget) {
    Box(
        GlanceModifier.width(width).height(WidgetTokens.iconTarget).clickable(onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Image(ImageProvider(icon), contentDescription = null, modifier = GlanceModifier.size(WidgetTokens.icon), colorFilter = ColorFilter.tint(tint))
    }
}

/** The main button of a widget: its [icon] on a round disc in the app's accent, at the right of the header. */
@Composable
fun WidgetMainButton(@DrawableRes icon: Int, description: String, colors: WidgetColors, onClick: Action) {
    Box(
        GlanceModifier.size(WidgetTokens.iconTarget).clickable(onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Image(ImageProvider(R.drawable.ce_widget_circle), contentDescription = null, modifier = GlanceModifier.size(WidgetTokens.mainButton), colorFilter = ColorFilter.tint(colors.accent))
            Image(ImageProvider(icon), contentDescription = null, modifier = GlanceModifier.size(WidgetTokens.mainIcon), colorFilter = ColorFilter.tint(colors.onAccent))
        }
    }
}

/** The round "+", the main button of most widgets. */
@Composable
fun WidgetAddButton(description: String, colors: WidgetColors, onClick: Action) =
    WidgetMainButton(R.drawable.ce_widget_add, description, colors, onClick)

/** The colour bar in front of a row, beside its first line. */
@Composable
fun WidgetBar(color: ColorProvider, height: Dp = WidgetTokens.barHeight) {
    Box(GlanceModifier.padding(top = 2.dp)) {
        Box(GlanceModifier.width(WidgetTokens.bar).height(height).background(color).cornerRadius(2.dp)) {}
    }
}

/** Header height for the drawn grids: one title line, grown with the font scale. */
fun gridHeaderHeight(fontScale: Float): Dp = maxOf(WidgetTokens.headerHeight, (WidgetTokens.titleSize.value * fontScale * 1.35f + 8f).dp)

/**
 * The first of [options] (longest first) that fits [width] as a title of [size], or the last one: "December 2026", "Dec 2026",
 * "Dec". A widget cannot measure its text by itself.
 */
fun fittingTitle(context: Context, width: Dp, size: TextUnit, vararg options: String): String {
    val metrics = context.resources.displayMetrics
    val paint = Paint().apply {
        typeface = Typeface.DEFAULT_BOLD
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, size.value, metrics)
    }
    return options.firstOrNull { paint.measureText(it) <= width.value * metrics.density } ?: options.last()
}
