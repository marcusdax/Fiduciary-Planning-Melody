package com.example.ui.components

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.engine.Formatters
import com.example.domain.engine.PropertyUnderwritingEngine.ProjectionYear
import com.example.ui.theme.LocalAuctumTokens
import com.example.ui.theme.LocalPreferredCurrency
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlin.math.max
import kotlin.math.min

/**
 * Subtle radial circuit trace substrate matching AUCTUM's PCB board design language.
 */
@Composable
fun CircuitBoardBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val tokens = LocalAuctumTokens.current
    val animatedPaper = androidx.compose.animation.animateColorAsState(
        targetValue = tokens.paper,
        label = "circuit_board_paper"
    ).value
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(animatedPaper)
            .drawBehind {
                val traceColor = tokens.circuitTrace
                val viaColor = tokens.circuitVia
                val cx = size.width * 0.85f
                val cy = size.height * 0.12f

                // Subtle architectural grid
                val gridStep = 56.dp.toPx()
                val gridColor = tokens.rule.copy(alpha = 0.14f)
                var x = 0f
                while (x < size.width) {
                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                    x += gridStep
                }
                var y = 0f
                while (y < size.height) {
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    y += gridStep
                }

                // Concentric precision arcs & gold vias
                for (ring in 1..4) {
                    val radius = ring * 110.dp.toPx()
                    drawCircle(
                        color = traceColor.copy(alpha = 0.20f / ring),
                        radius = radius,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.2.dp.toPx())
                    )
                    val angle = ring * 0.65f
                    val vx = cx - kotlin.math.cos(angle) * radius
                    val vy = cy + kotlin.math.sin(angle) * radius
                    drawCircle(
                        color = viaColor.copy(alpha = 0.45f),
                        radius = 3.dp.toPx(),
                        center = Offset(vx, vy)
                    )
                }
            }
    ) {
        content()
    }
}

/**
 * Machined plate: brushed gradient surface with specular top rim and hairline border.
 */
@Composable
fun MachinedPlate(
    modifier: Modifier = Modifier,
    accentRim: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val tokens = LocalAuctumTokens.current
    val shape = RoundedCornerShape(14.dp)
    val borderColor = if (accentRim) tokens.accent.copy(alpha = 0.55f) else tokens.rule

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(tokens.plateHi, tokens.plateMid, tokens.plateLo)
                )
            )
            .border(1.dp, borderColor, shape)
            .drawBehind {
                drawLine(
                    color = tokens.rimHi,
                    start = Offset(14.dp.toPx(), 1f),
                    end = Offset(size.width - 14.dp.toPx(), 1f),
                    strokeWidth = 1.2.dp.toPx()
                )
            }
            .padding(16.dp),
        content = content
    )
}

/**
 * Recessed instrument well: mono label, tabular numeral, and mandatory assumption receipt.
 */
@Composable
fun RecessedWell(
    label: String,
    value: String,
    receipt: String,
    modifier: Modifier = Modifier,
    valueColor: Color? = null
) {
    val tokens = LocalAuctumTokens.current
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(Brush.verticalGradient(listOf(tokens.wellHi, tokens.wellLo)))
            .border(1.dp, tokens.rule, shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = tokens.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = valueColor ?: tokens.ink,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = receipt,
            style = MaterialTheme.typography.bodySmall,
            color = tokens.faint,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun EtchedSectionHeader(
    index: String,
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    val tokens = LocalAuctumTokens.current
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = index,
                style = MaterialTheme.typography.labelMedium,
                color = tokens.gold
            )
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = tokens.muted
            )
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                thickness = 1.dp,
                color = tokens.rule
            )
        }
        if (subtitle != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.muted
            )
        }
    }
}

enum class SignalTone { OK, WARN, CRIT, ILLUSTRATIVE, ACCENT }

@Composable
fun StatusReadoutPill(
    label: String,
    tone: SignalTone,
    modifier: Modifier = Modifier
) {
    val tokens = LocalAuctumTokens.current
    val (dotColor, bgColor, textColor) = when (tone) {
        SignalTone.OK -> Triple(tokens.ok, tokens.okSoft, tokens.ok)
        SignalTone.WARN -> Triple(tokens.warn, tokens.warnSoft, tokens.warn)
        SignalTone.CRIT -> Triple(tokens.crit, tokens.critSoft, tokens.crit)
        SignalTone.ILLUSTRATIVE -> Triple(tokens.gold, tokens.gold.copy(alpha = 0.14f), tokens.gold)
        SignalTone.ACCENT -> Triple(tokens.accent, tokens.accent.copy(alpha = 0.14f), tokens.accent)
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .background(bgColor)
            .border(1.dp, dotColor.copy(alpha = 0.35f), RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun <T> SegmentedSelector(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    tagPrefix: String = "seg"
) {
    val tokens = LocalAuctumTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(999.dp))
            .background(tokens.wellHi)
            .border(1.dp, tokens.rule, RoundedCornerShape(999.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { index, option ->
            val isSelected = option == selected
            Box(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (isSelected) tokens.accent else Color.Transparent)
                    .clickable(role = Role.RadioButton) { onSelect(option) }
                    .semantics {
                        stateDescription = if (isSelected) "Selected" else "Not selected"
                    }
                    .testTag("${tagPrefix}_$index")
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = labelOf(option),
                    style = MaterialTheme.typography.labelLarge,
                    color = if (isSelected) tokens.accentInk else tokens.ink2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun PlanningSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    teachNote: String? = null,
    showTeach: Boolean = false,
    testTag: String,
    onValueChange: (Float) -> Unit
) {
    val tokens = LocalAuctumTokens.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.ink2
            )
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleSmall.copy(fontFamily = SpaceGroteskFontFamily),
                color = tokens.accent
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            steps = steps,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag),
            colors = SliderDefaults.colors(
                thumbColor = tokens.accent,
                activeTrackColor = tokens.accent,
                inactiveTrackColor = tokens.wellLo
            )
        )
        if (showTeach && !teachNote.isNullOrBlank()) {
            Text(
                text = teachNote,
                style = MaterialTheme.typography.bodySmall,
                color = tokens.muted,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
    }
}

@Composable
fun FactorProgressRow(
    label: String,
    value: Double,
    weightPct: Int,
    modifier: Modifier = Modifier
) {
    val tokens = LocalAuctumTokens.current
    val pct = (value / 100.0).coerceIn(0.0, 1.0).toFloat()
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "$label ($weightPct%)",
            style = MaterialTheme.typography.bodySmall,
            color = tokens.ink2,
            modifier = Modifier.width(136.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(tokens.wellHi)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(pct)
                    .height(8.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(tokens.accent)
            )
        }
        Text(
            text = "${value.toInt()}",
            style = MaterialTheme.typography.labelMedium,
            color = tokens.ink,
            modifier = Modifier.width(30.dp)
        )
    }
}

@Composable
fun TenYearEquityChart(
    projection: List<ProjectionYear>,
    modifier: Modifier = Modifier
) {
    val tokens = LocalAuctumTokens.current
    val currency = LocalPreferredCurrency.current
    if (projection.isEmpty()) return

    val maxVal = max(
        1.0,
        projection.maxOf { max(it.equity, max(it.loanBalance, it.cumulativeCashFlow)) }
    )
    val minVal = min(0.0, projection.minOf { min(it.equity, it.cumulativeCashFlow) })
    val span = max(1.0, maxVal - minVal)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(tokens.wellHi)
                .border(1.dp, tokens.rule, RoundedCornerShape(10.dp))
                .padding(12.dp)
        ) {
            val w = size.width
            val h = size.height
            val stepX = if (projection.size > 1) w / (projection.size - 1) else w

            fun yFor(v: Double): Float {
                val norm = ((v - minVal) / span).toFloat().coerceIn(0f, 1f)
                return h - norm * h
            }

            // Grid lines
            for (g in 0..3) {
                val gy = h * (g / 3f)
                drawLine(tokens.rule.copy(alpha = 0.4f), Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
            }

            // Equity path & fill
            val equityPath = Path()
            val equityFill = Path()
            val cashPath = Path()
            val debtPath = Path()

            projection.forEachIndexed { idx, row ->
                val x = idx * stepX
                val ey = yFor(row.equity)
                val cy = yFor(row.cumulativeCashFlow)
                val dy = yFor(row.loanBalance)
                if (idx == 0) {
                    equityPath.moveTo(x, ey)
                    equityFill.moveTo(x, h)
                    equityFill.lineTo(x, ey)
                    cashPath.moveTo(x, cy)
                    debtPath.moveTo(x, dy)
                } else {
                    equityPath.lineTo(x, ey)
                    equityFill.lineTo(x, ey)
                    cashPath.lineTo(x, cy)
                    debtPath.lineTo(x, dy)
                }
                if (idx == projection.lastIndex) {
                    equityFill.lineTo(x, h)
                    equityFill.close()
                }
            }

            drawPath(
                path = equityFill,
                brush = Brush.verticalGradient(
                    colors = listOf(tokens.accent.copy(alpha = 0.28f), Color.Transparent)
                )
            )
            drawPath(
                path = equityPath,
                color = tokens.accent,
                style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
            )
            drawPath(
                path = cashPath,
                color = tokens.ok,
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round)
            )
            drawPath(
                path = debtPath,
                color = tokens.gold,
                style = Stroke(
                    width = 1.8.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                )
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            LegendItem("Equity", tokens.accent)
            LegendItem("Cum. Cash", tokens.ok)
            LegendItem("Loan Bal.", tokens.gold)
            Text(
                text = "Yr 10: ${Formatters.money(projection.last().equity, currency = currency)}",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.muted
            )
        }
    }
}

@Composable
private fun LegendItem(label: String, color: Color) {
    val tokens = LocalAuctumTokens.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = tokens.ink2)
    }
}

@Composable
fun DisclosureFooter(text: String, modifier: Modifier = Modifier) {
    val tokens = LocalAuctumTokens.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = tokens.wellLo,
        border = androidx.compose.foundation.BorderStroke(1.dp, tokens.rule)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = tokens.muted,
            modifier = Modifier.padding(12.dp)
        )
    }
}
