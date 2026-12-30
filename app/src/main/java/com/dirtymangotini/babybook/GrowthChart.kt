package com.dirtymangotini.babybook

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import com.dirtymangotini.babybook.core.model.AgeRules
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun GrowthChartCard(
    geometry: ChartResolver.ChartGeometry,
    imperial: Boolean,
    locale: Locale,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val title = stringResource(geometry.group.titleRes)
    val sourceLabels = geometry.segments.map { segment ->
        ChartResolver.sourceLabelRes(segment.sourceId)?.let { stringResource(it) } ?: segment.sourceId
    }.distinct()
    val lineCount = geometry.segments.sumOf { it.lineFractions.size }
    var selectedId by remember(geometry.group) { mutableStateOf<String?>(null) }
    val selected = geometry.points.firstOrNull { it.measurement.id == selectedId }
    val selectedText = selected?.let { point ->
        val date = ChartResolver.measurementDate(point.measurement)
        "${measurementValueText(point.measurement.type, point.measurement.valueMilli, imperial, locale)} ${formatIsoDate(date.toString(), locale)}"
    }
    val baseDescription = stringResource(
        R.string.growth_chart_description,
        title,
        lineCount,
        geometry.points.size,
    )
    val description = if (selectedText == null) baseDescription else "$baseDescription ${stringResource(R.string.growth_chart_selected, selectedText)}"

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
            if (sourceLabels.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.growth_chart_sources, sourceLabels.joinToString(" · ")),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            GrowthChartCanvas(
                geometry = geometry,
                imperial = imperial,
                locale = locale,
                title = title,
                description = description,
                selectedId = selectedId,
                onSelect = { selectedId = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1.1f)
                    .testTag("growth_chart_${geometry.group.name}"),
            )
            geometry.switch?.let { switch ->
                val fromLabel = ChartResolver.sourceLabelRes(switch.fromSourceId)?.let { stringResource(it) } ?: switch.fromSourceId
                val toLabel = ChartResolver.sourceLabelRes(switch.toSourceId)?.let { stringResource(it) } ?: switch.toSourceId
                val years = switch.x / 365.25
                val ageLabel = stringResource(
                    R.string.chart_age_years_label,
                    formatNumber(years, locale, if (abs(years - years.roundToInt()) < 0.05) 0 else 1),
                )
                Text(
                    text = stringResource(R.string.growth_switch_note, fromLabel, toLabel, ageLabel),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (geometry.pretermNotPlotted) {
                Text(
                    text = stringResource(R.string.growth_preterm_not_plotted),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (geometry.points.isEmpty()) {
                Text(
                    text = stringResource(R.string.growth_chart_no_points),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val point = selected
            if (point != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite },
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        val date = ChartResolver.measurementDate(point.measurement)
                        Text(
                            text = measurementValueText(point.measurement.type, point.measurement.valueMilli, imperial, locale),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = formatIsoDate(date.toString(), locale),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (point.centile != null && point.zScore != null) {
                            Text(
                                text = "${stringResource(R.string.growth_centile_label)}: ${formatNumber(point.centile * 100.0, locale, 0)}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                text = "${stringResource(R.string.growth_z_label)}: ${formatSignedNumber(point.zScore, locale)}",
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.growth_no_stat),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GrowthChartCanvas(
    geometry: ChartResolver.ChartGeometry,
    imperial: Boolean,
    locale: Locale,
    title: String,
    description: String,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val textMeasurer = rememberTextMeasurer()
    val config = LocalConfiguration.current
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val textStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurface)
    val lineColor = MaterialTheme.colorScheme.onSurfaceVariant
    val meanColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val pointColor = MaterialTheme.colorScheme.primary
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainerLow
    val switchColor = MaterialTheme.colorScheme.tertiary
    val factor = ChartResolver.displayFactor(geometry.group, imperial)
    val weight = geometry.group == ChartMeasure.WEIGHT
    val unit = com.dirtymangotini.babybook.core.model.Units.unitFor(
        if (weight) com.dirtymangotini.babybook.core.model.MeasurementType.WEIGHT
        else com.dirtymangotini.babybook.core.model.MeasurementType.LENGTH,
        imperial,
    )
    val ageTicksYears = remember(geometry.xMax) {
        val maxYears = geometry.xMax / 365.25
        val step = when {
            maxYears <= 5.0 -> 1
            maxYears <= 12.0 -> 2
            else -> 5
        }
        val ticks = mutableListOf(0)
        var year = step
        while (year < maxYears - step * 0.4) {
            ticks += year
            year += step
        }
        if (maxYears - ticks.last() > step * 0.4) ticks += maxYears.roundToInt()
        ticks
    }
    val curves = remember(geometry, factor) {
        geometry.segments.map { segment ->
            segment.lineFractions.map { fraction ->
                ChartResolver.curveValues(segment, fraction, 72).map { (x, value) -> x to value * factor }
            }
        }
    }
    val yBounds = remember(geometry, curves) {
        val values = curves.flatten().flatten().map { it.second }.toMutableList()
        geometry.points.forEach { values += it.displayValue }
        if (values.isEmpty()) 0.0..1.0 else {
            val low = values.min()
            val high = values.max()
            val span = max(high - low, if (weight) 1.0 else 5.0)
            val pad = span * 0.06
            (low - pad).coerceAtLeast(0.0)..(high + pad)
        }
    }
    val labelStrings = geometry.segments.map { segment ->
        segment.lineFractions.map { fraction -> stringResource(centileLineLabelRes(fraction)) }
    }
    val xTickLabels = ageTicksYears.map { year ->
        if (year == 0) formatNumber(0, locale, 0)
        else context.getString(R.string.chart_years_short, formatNumber(year, locale, 0))
    }
    val yTickCount = 5
    val yTickValues = (0 until yTickCount).map { index ->
        yBounds.start + (yBounds.endInclusive - yBounds.start) * index / (yTickCount - 1)
    }
    val yTickLabels = yTickValues.map { value ->
        formatNumber(value, locale, if (yBounds.endInclusive - yBounds.start < 6.0) 2 else 1)
    }

    val selectedPoint = geometry.points.firstOrNull { it.measurement.id == selectedId }
    Canvas(
        modifier = modifier
            .semantics { contentDescription = description }
            .pointerInput(geometry, selectedId) {
                detectTapGestures { tap ->
                    val bounds = ChartPlotBounds(size.width.toFloat(), size.height.toFloat(), this)
                    val hit = geometry.points
                        .map { point ->
                            val offset = bounds.pointOffset(point, geometry, yBounds)
                            point to ((offset.x - tap.x) * (offset.x - tap.x) + (offset.y - tap.y) * (offset.y - tap.y))
                        }
                        .filter { it.second <= (26.dp.toPx() * 26.dp.toPx()) }
                        .minByOrNull { it.second }
                    onSelect(if (hit != null && hit.first.measurement.id != selectedId) hit.first.measurement.id else null)
                }
            },
    ) {
        val bounds = ChartPlotBounds(size.width, size.height, this)
        clipRect(left = 0f, top = 0f, right = size.width, bottom = size.height) {
        // grid and axes
        yTickValues.forEachIndexed { index, value ->
            val y = bounds.y(value, yBounds)
            drawLine(gridColor, Offset(bounds.left, y), Offset(bounds.right, y), strokeWidth = 1.dp.toPx())
            val layout = textMeasurer.measure(yTickLabels[index], labelStyle)
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(max(2.dp.toPx(), bounds.left - layout.size.width - 6.dp.toPx()), y - layout.size.height / 2f),
            )
        }
        ageTicksYears.forEachIndexed { index, year ->
            val x = bounds.x(year * 365.25, geometry)
            drawLine(gridColor, Offset(x, bounds.top), Offset(x, bounds.bottom), strokeWidth = 1.dp.toPx())
            val layout = textMeasurer.measure(xTickLabels[index], labelStyle)
            drawText(
                textLayoutResult = layout,
                topLeft = Offset(
                    (x - layout.size.width / 2f).coerceIn(2.dp.toPx(), max(2.dp.toPx(), size.width - layout.size.width - 2.dp.toPx())),
                    bounds.bottom + 4.dp.toPx(),
                ),
            )
        }
        val unitLayout = textMeasurer.measure(unit, labelStyle)
        drawText(
            textLayoutResult = unitLayout,
            topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
        )

        if (geometry.switch != null) {
            val x = bounds.x(geometry.switch.x, geometry)
            drawLine(
                switchColor,
                Offset(x, bounds.top),
                Offset(x, bounds.bottom),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
            )
        }

        // centile lines with line style as a second cue, not colour alone
        val labels = mutableListOf<Triple<String, Offset, Color>>()
        geometry.segments.forEachIndexed { segmentIndex, segment ->
            val segmentCurves = curves[segmentIndex]
            segmentCurves.forEachIndexed { lineIndex, curve ->
                if (curve.size < 2) {
                    return@forEachIndexed
                }
                val fraction = segment.lineFractions[lineIndex]
                val path = Path()
                curve.forEachIndexed { index, (x, value) ->
                    val px = bounds.x(x, geometry)
                    val py = bounds.y(value, yBounds)
                    if (index == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                val isMean = abs(fraction - 0.5) < 0.001
                val isOuter = fraction <= 0.02 + 0.0001 || fraction >= 0.98 - 0.0001
                val effect = when {
                    isMean -> null
                    isOuter -> PathEffect.dashPathEffect(floatArrayOf(3f, 6f))
                    else -> PathEffect.dashPathEffect(floatArrayOf(12f, 7f))
                }
                drawPath(
                    path = path,
                    color = if (isMean) meanColor else lineColor,
                    style = Stroke(
                        width = if (isMean) 2.4.dp.toPx() else 1.4.dp.toPx(),
                        cap = StrokeCap.Round,
                        pathEffect = effect,
                    ),
                )
                val last = curve.last()
                if (segmentIndex == geometry.segments.lastIndex) {
                    labels += Triple(labelStrings[segmentIndex][lineIndex], Offset(bounds.x(last.first, geometry), bounds.y(last.second, yBounds)), if (isMean) meanColor else lineColor)
                }
            }
        }

        // centile labels at the right end of the last segment, with vertical spacing so they do not overlap
        if (labels.isNotEmpty()) {
            val measured = labels.map { (text, offset, color) ->
                Triple(text, offset, textMeasurer.measure(text, textStyle.copy(color = color)))
            }.sortedBy { it.second.y }
            val labelHeight = measured.first().third.size.height
            val minY = bounds.top + labelHeight / 2f
            val maxY = bounds.bottom - labelHeight / 2f
            val gap = if (measured.size > 1) {
                minOf(labelHeight + 2.dp.toPx(), (maxY - minY) / (measured.size - 1))
            } else {
                0f
            }
            val ys = FloatArray(measured.size)
            var previous = minY - gap
            measured.forEachIndexed { index, item ->
                val wanted = item.second.y.coerceIn(minY, maxY)
                val y = maxOf(wanted, previous + gap)
                ys[index] = y
                previous = y
            }
            val overflow = (ys.lastOrNull() ?: 0f) - maxY
            if (overflow > 0f) {
                for (i in ys.indices) ys[i] -= overflow
                if (ys.first() < minY) {
                    val shift = minY - ys.first()
                    for (i in ys.indices) ys[i] += shift
                }
            }
            measured.forEachIndexed { index, item ->
                val layout = item.third
                val y = ys[index]
                val curveX = item.second.x
                val left = (bounds.right - layout.size.width - 2.dp.toPx()).coerceAtLeast(bounds.left + 2.dp.toPx())
                drawLine(
                    color = lineColor,
                    start = Offset(curveX, y),
                    end = Offset(left, y),
                    strokeWidth = 1.dp.toPx(),
                )
                drawRoundRect(
                    color = surfaceColor,
                    topLeft = Offset(left - 2.dp.toPx(), y - labelHeight / 2f - 1.dp.toPx()),
                    size = Size(layout.size.width + 4.dp.toPx(), labelHeight + 2.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
                drawText(
                    textLayoutResult = layout,
                    topLeft = Offset(left, y - labelHeight / 2f),
                )
            }
        }

        // child line and points
        geometry.points.forEachIndexed { index, point ->
            if (index > 0) {
                val previous = geometry.points[index - 1]
                if (ChartResolver.joinAcross(geometry.segments, previous, point) && previous.x <= point.x) {
                    drawLine(
                        color = pointColor,
                        start = bounds.pointOffset(previous, geometry, yBounds),
                        end = bounds.pointOffset(point, geometry, yBounds),
                        strokeWidth = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                    )
                }
            }
        }
        geometry.points.forEach { point ->
            val center = bounds.pointOffset(point, geometry, yBounds)
            val isSelected = point.measurement.id == selectedId
            val radius = (if (isSelected) 7.5.dp else 5.dp).toPx()
            drawCircle(color = surfaceColor, radius = radius + 2.dp.toPx(), center = center)
            drawCircle(color = pointColor, radius = radius, center = center)
            if (isSelected) {
                drawCircle(color = surfaceColor, radius = radius * 0.38f, center = center)
            }
        }
        }
    }
}

private class ChartPlotBounds(
    width: Float,
    height: Float,
    density: androidx.compose.ui.unit.Density,
) {
    val left: Float = with(density) { 56.dp.toPx() }.coerceAtMost(width * 0.28f)
    val right: Float = width - with(density) { 72.dp.toPx() }
    val top: Float = with(density) { 40.dp.toPx() }
    val bottom: Float = height - with(density) { 36.dp.toPx() }

    fun x(xValue: Double, geometry: ChartResolver.ChartGeometry): Float {
        val span = (geometry.xMax - geometry.xMin).takeIf { it > 0.0 } ?: 1.0
        return left + ((xValue - geometry.xMin) / span * (right - left)).toFloat()
    }

    fun y(yValue: Double, bounds: ClosedFloatingPointRange<Double>): Float {
        val span = (bounds.endInclusive - bounds.start).takeIf { it > 0.0 } ?: 1.0
        return bottom - ((yValue - bounds.start) / span * (bottom - top)).toFloat()
    }

    fun pointOffset(
        point: ChartResolver.PlottedPoint,
        geometry: ChartResolver.ChartGeometry,
        yBounds: ClosedFloatingPointRange<Double>,
    ): Offset = Offset(x(point.x, geometry), y(point.displayValue, yBounds))
}
