package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.engine.Formatters
import com.example.domain.model.FinancialGoal
import com.example.domain.model.buildSixMonthSavingsTrend
import com.example.ui.theme.LocalAuctumTokens
import com.example.ui.theme.LocalPreferredCurrency
import com.example.ui.theme.SpaceGroteskFontFamily
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberAxisLabelComponent
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.compose.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.compose.cartesian.data.lineSeries
import com.patrykandpatrick.vico.compose.cartesian.layer.LineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLine
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.Fill
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun GoalCircularProgressRing(
    progressFraction: Float,
    progressPercent: Double,
    isFunded: Boolean,
    isOnPace: Boolean,
    modifier: Modifier = Modifier,
    ringSize: Dp = 84.dp,
    strokeWidth: Dp = 8.dp
) {
    val tokens = LocalAuctumTokens.current
    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 320f),
        label = "goal_ring_progress"
    )
    val arcColor = when {
        isFunded -> tokens.ok
        isOnPace -> tokens.accent
        progressFraction >= 0.4f -> tokens.gold
        else -> tokens.warn
    }

    Box(
        modifier = modifier
            .size(ringSize)
            .semantics {
                contentDescription = "${progressPercent.roundToInt()} percent funded"
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(ringSize)) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            val topLeft = Offset(inset, inset)

            // Recessed track
            drawArc(
                color = tokens.wellHi,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx)
            )
            // Subtle outer rim
            drawCircle(
                color = tokens.rule,
                radius = (size.minDimension / 2f),
                style = Stroke(width = 1.dp.toPx())
            )
            // Precision quarter tick marks
            val center = Offset(size.width / 2f, size.height / 2f)
            val outerR = size.minDimension / 2f
            val innerR = outerR - strokePx
            for (q in 0 until 4) {
                val rad = Math.toRadians((q * 90 - 90).toDouble())
                drawLine(
                    color = tokens.faint.copy(alpha = 0.35f),
                    start = Offset(
                        center.x + (innerR * cos(rad)).toFloat(),
                        center.y + (innerR * sin(rad)).toFloat()
                    ),
                    end = Offset(
                        center.x + (outerR * cos(rad)).toFloat(),
                        center.y + (outerR * sin(rad)).toFloat()
                    ),
                    strokeWidth = 1.dp.toPx()
                )
            }
            // Active progress arc
            if (animatedProgress > 0.002f) {
                drawArc(
                    brush = Brush.linearGradient(listOf(arcColor, tokens.cyan)),
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${progressPercent.roundToInt()}%",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = arcColor
            )
            Text(
                text = if (isFunded) "FUNDED" else "PROGRESS",
                style = MaterialTheme.typography.labelSmall,
                color = tokens.faint
            )
        }
    }
}

@Composable
fun GoalProgressBarChart(
    goals: List<FinancialGoal>,
    selectedGoalId: String?,
    onSelectGoal: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalAuctumTokens.current
    val currency = LocalPreferredCurrency.current
    if (goals.isEmpty()) return

    val totalTarget = goals.sumOf { it.targetAmount }.coerceAtLeast(1.0)
    val totalCurrent = goals.sumOf { it.currentAmount }.coerceAtLeast(0.0)
    val overallFraction = (totalCurrent / totalTarget).coerceIn(0.0, 1.0).toFloat()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("goals_bar_chart"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        goals.forEach { goal ->
            val isSelected = goal.id == selectedGoalId
            val barFraction by animateFloatAsState(
                targetValue = goal.progressFraction,
                animationSpec = spring(dampingRatio = 0.85f, stiffness = 300f),
                label = "goal_bar_${goal.id}"
            )
            val barColor = when {
                goal.isGoalFunded() -> tokens.ok
                goal.isOnPace() -> tokens.accent
                goal.progressFraction >= 0.4f -> tokens.gold
                else -> tokens.warn
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSelected) tokens.wellLo else Color.Transparent)
                    .border(
                        width = 1.dp,
                        color = if (isSelected) tokens.accent.copy(alpha = 0.55f) else Color.Transparent,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .clickable { onSelectGoal(goal.id) }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .testTag("chart_bar_${goal.id}"),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(barColor)
                        )
                        Text(
                            text = goal.name,
                            style = MaterialTheme.typography.titleSmall,
                            color = tokens.ink,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${Formatters.money(goal.currentAmount, currency = currency)} / ${Formatters.money(goal.targetAmount, currency = currency)} (${Formatters.pct(goal.progressPercent, 0)})",
                        style = MaterialTheme.typography.labelMedium,
                        color = barColor
                    )
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp)
                        .clip(RoundedCornerShape(999.dp))
                ) {
                    val w = size.width
                    val h = size.height
                    val radius = CornerRadius(h / 2f, h / 2f)

                    drawRoundRect(
                        color = tokens.wellHi,
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = radius
                    )
                    for (step in 1..3) {
                        val tx = w * (step / 4f)
                        drawLine(
                            color = tokens.rule.copy(alpha = 0.55f),
                            start = Offset(tx, 2.dp.toPx()),
                            end = Offset(tx, h - 2.dp.toPx()),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                    val filledW = (w * barFraction).coerceAtLeast(if (barFraction > 0f) h else 0f)
                    if (filledW > 0f) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(listOf(barColor, tokens.cyan)),
                            topLeft = Offset.Zero,
                            size = Size(filledW.coerceAtMost(w), h),
                            cornerRadius = radius
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(tokens.wellHi)
                .border(1.dp, tokens.rule, RoundedCornerShape(10.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "AGGREGATE GOAL FUNDING",
                    style = MaterialTheme.typography.labelSmall,
                    color = tokens.muted
                )
                Text(
                    text = "${Formatters.money(totalCurrent, currency = currency)} saved of ${Formatters.money(totalTarget, currency = currency)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.ink2
                )
            }
            Text(
                text = Formatters.pct(overallFraction * 100.0, 1),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = tokens.accent
            )
        }
        Spacer(Modifier.height(2.dp))
    }
}

@Composable
fun SixMonthSavingsLineChart(
    goals: List<FinancialGoal>,
    modifier: Modifier = Modifier
) {
    val tokens = LocalAuctumTokens.current
    val currency = LocalPreferredCurrency.current
    if (goals.isEmpty()) return

    val trendPoints = remember(goals) { buildSixMonthSavingsTrend(goals) }
    val modelProducer = remember { CartesianChartModelProducer() }

    LaunchedEffect(trendPoints) {
        modelProducer.runTransaction {
            lineSeries {
                series(trendPoints.map { it.actualSavings })
                series(trendPoints.map { it.targetTrajectory })
            }
        }
    }

    val monthFormatter = remember(trendPoints) {
        CartesianValueFormatter { _, value, _ ->
            val idx = value.roundToInt().coerceIn(0, trendPoints.lastIndex)
            trendPoints[idx].monthLabel
        }
    }
    val yAxisFormatter = remember(currency) {
        CartesianValueFormatter { _, value, _ ->
            Formatters.compactMoney(value, currency)
        }
    }

    val latestActual = trendPoints.lastOrNull()?.actualSavings ?: 0.0
    val latestTarget = trendPoints.lastOrNull()?.targetTrajectory ?: 0.0
    val paceDelta = latestActual - latestTarget

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("six_month_savings_line_chart"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Legend pills
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendItem(
                color = tokens.accent,
                label = "Actual (${Formatters.compactMoney(latestActual, currency)})"
            )
            LegendItem(
                color = tokens.gold,
                label = "Target Pace (${Formatters.compactMoney(latestTarget, currency)})"
            )
        }

        CartesianChartHost(
            chart = rememberCartesianChart(
                rememberLineCartesianLayer(
                    lineProvider = LineCartesianLayer.LineProvider.series(
                        LineCartesianLayer.rememberLine(
                            fill = LineCartesianLayer.LineFill.single(Fill(tokens.accent)),
                            areaFill = LineCartesianLayer.AreaFill.single(
                                Fill(tokens.accent.copy(alpha = 0.16f))
                            )
                        ),
                        LineCartesianLayer.rememberLine(
                            fill = LineCartesianLayer.LineFill.single(Fill(tokens.gold))
                        )
                    )
                ),
                startAxis = VerticalAxis.rememberStart(
                    label = rememberAxisLabelComponent(style = MaterialTheme.typography.labelSmall.copy(color = tokens.muted)),
                    valueFormatter = yAxisFormatter
                ),
                bottomAxis = HorizontalAxis.rememberBottom(
                    label = rememberAxisLabelComponent(style = MaterialTheme.typography.labelSmall.copy(color = tokens.muted)),
                    valueFormatter = monthFormatter
                )
            ),
            modelProducer = modelProducer,
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
        )

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = tokens.wellHi,
            border = BorderStroke(1.dp, tokens.rule),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "6-MONTH PACE VARIANCE",
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.muted
                    )
                    Text(
                        text = if (paceDelta >= -0.5) {
                            "Tracking on or ahead of required goal pace"
                        } else {
                            "Trailing required target trajectory"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.ink2
                    )
                }
                Text(
                    text = Formatters.money(paceDelta, showPositiveSign = true, currency = currency),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (paceDelta >= -0.5) tokens.ok else tokens.warn
                )
            }
        }
    }
}

@Composable
private fun LegendItem(
    color: Color,
    label: String
) {
    val tokens = LocalAuctumTokens.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = tokens.ink2
        )
    }
}
