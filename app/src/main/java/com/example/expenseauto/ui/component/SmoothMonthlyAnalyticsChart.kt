package com.example.expenseauto.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.expenseauto.core.model.Money
import com.example.expenseauto.core.model.Transaction
import com.example.expenseauto.core.model.TransactionType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

enum class ChartFilter {
    ALL,
    EXPENSES,
    INCOME,
    NET
}

enum class ChartMode {
    BANK_DEBIT,
    CREDIT_CARD
}

data class DailyData(
    val dayOfMonth: Int,
    val dateLabel: String,
    val incomePaise: Long,
    val expensePaise: Long,
    val netPaise: Long
)

private data class ChartScale(
    val minPaise: Long,
    val maxPaise: Long,
    val tickValues: List<Long>
)

@Composable
fun SmoothMonthlyAnalyticsChart(
    transactions: List<Transaction>,
    mode: ChartMode = ChartMode.BANK_DEBIT,
    modifier: Modifier = Modifier
) {
    val isCreditCardMode = mode == ChartMode.CREDIT_CARD
    val trendSubtitle = if (isCreditCardMode) {
        "Credit card expenses & repayments"
    } else {
        "Bank & debit daily trend"
    }
    val expenseLabel = if (isCreditCardMode) "Card Spend" else "Expenses"
    val incomeLabel = if (isCreditCardMode) "Repayments" else "Income"
    val expenseShortLabel = if (isCreditCardMode) "Spent" else "Exp"
    val incomeShortLabel = if (isCreditCardMode) "Repaid" else "Inc"
    val netLabel = if (isCreditCardMode) "Net (Repaid - Spend)" else "Net (Inc - Exp)"
    val maxCal = remember { Calendar.getInstance() }
    val maxYear = maxCal.get(Calendar.YEAR)
    val maxMonth = maxCal.get(Calendar.MONTH)

    val minCal = remember(transactions) {
        val earliestTxTime = transactions.minOfOrNull { it.occurredAt }
        Calendar.getInstance().apply {
            if (earliestTxTime != null) {
                timeInMillis = earliestTxTime
            }
        }
    }
    val minYear = minCal.get(Calendar.YEAR)
    val minMonth = minCal.get(Calendar.MONTH)

    var selectedYear by remember { mutableIntStateOf(maxYear) }
    var selectedMonth by remember { mutableIntStateOf(maxMonth) }

    val canGoNext = (selectedYear < maxYear) || (selectedYear == maxYear && selectedMonth < maxMonth)
    val canGoPrev = (selectedYear > minYear) || (selectedYear == minYear && selectedMonth > minMonth)

    var selectedFilter by remember { mutableStateOf(ChartFilter.ALL) }
    var selectedDayIndex by remember { mutableStateOf<Int?>(null) }

    val dailyDataList = remember(transactions, selectedYear, selectedMonth) {
        computeDailyData(transactions, selectedYear, selectedMonth)
    }

    val selectedDayData = selectedDayIndex?.let { idx -> dailyDataList.getOrNull(idx) }

    val monthNameFormatted = remember(selectedYear, selectedMonth) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, selectedYear)
            set(Calendar.MONTH, selectedMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
    }

    val totalMonthExpense = remember(dailyDataList) { dailyDataList.sumOf { it.expensePaise } }
    val totalMonthIncome = remember(dailyDataList) { dailyDataList.sumOf { it.incomePaise } }

    val hasAnyActivityForFilter = remember(dailyDataList, selectedFilter) {
        dailyDataList.any { data ->
            when (selectedFilter) {
                ChartFilter.ALL -> data.expensePaise > 0L || data.incomePaise > 0L
                ChartFilter.EXPENSES -> data.expensePaise > 0L
                ChartFilter.INCOME -> data.incomePaise > 0L
                ChartFilter.NET -> data.netPaise != 0L
            }
        }
    }

    val chartScale = remember(dailyDataList, selectedFilter) {
        computeChartScale(dailyDataList, selectedFilter)
    }

    FlatCard(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FlatTokens.HeroPadding)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FlatIconTile(
                        icon = Icons.AutoMirrored.Filled.ShowChart,
                        contentDescription = "Monthly trend chart",
                        size = FlatTokens.CompactTileSize,
                        iconSize = 20.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = monthNameFormatted,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = trendSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (canGoPrev) {
                                val cal = Calendar.getInstance().apply {
                                    set(Calendar.YEAR, selectedYear)
                                    set(Calendar.MONTH, selectedMonth)
                                    add(Calendar.MONTH, -1)
                                }
                                selectedYear = cal.get(Calendar.YEAR)
                                selectedMonth = cal.get(Calendar.MONTH)
                                selectedDayIndex = null
                            }
                        },
                        enabled = canGoPrev,
                        modifier = Modifier.size(FlatTokens.TouchTargetMin)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(FlatTokens.ControlRadius))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(FlatTokens.ControlRadius)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.ChevronLeft,
                                contentDescription = "Previous Month",
                                tint = if (canGoPrev) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            if (canGoNext) {
                                val cal = Calendar.getInstance().apply {
                                    set(Calendar.YEAR, selectedYear)
                                    set(Calendar.MONTH, selectedMonth)
                                    add(Calendar.MONTH, 1)
                                }
                                selectedYear = cal.get(Calendar.YEAR)
                                selectedMonth = cal.get(Calendar.MONTH)
                                selectedDayIndex = null
                            }
                        },
                        enabled = canGoNext,
                        modifier = Modifier.size(FlatTokens.TouchTargetMin)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(FlatTokens.ControlRadius))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(FlatTokens.ControlRadius)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.ChevronRight,
                                contentDescription = "Next Month",
                                tint = if (canGoNext) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Quick Month Summary Strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.TrendingUp,
                        contentDescription = "Expenses",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "$expenseShortLabel ${Money.formatPaise(totalMonthExpense)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.TrendingDown,
                        contentDescription = incomeLabel,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "$incomeShortLabel ${Money.formatPaise(totalMonthIncome)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            FlatSegmentedControl(
                options = ChartFilter.entries,
                selectedOption = selectedFilter,
                onOptionSelected = { selectedFilter = it },
                labelProvider = { filter ->
                    when (filter) {
                        ChartFilter.ALL -> "All"
                        ChartFilter.EXPENSES -> expenseLabel
                        ChartFilter.INCOME -> incomeLabel
                        ChartFilter.NET -> "Net"
                    }
                },
                activeColorProvider = { filter ->
                    when (filter) {
                        ChartFilter.ALL, ChartFilter.NET -> MaterialTheme.colorScheme.primary
                        ChartFilter.EXPENSES -> MaterialTheme.colorScheme.error
                        ChartFilter.INCOME -> MaterialTheme.colorScheme.secondary
                    }
                },
                activeTextColorProvider = { filter ->
                    when (filter) {
                        ChartFilter.ALL, ChartFilter.NET -> MaterialTheme.colorScheme.onPrimary
                        ChartFilter.EXPENSES -> MaterialTheme.colorScheme.onError
                        ChartFilter.INCOME -> MaterialTheme.colorScheme.onSecondary
                    }
                }
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Concise Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (selectedFilter == ChartFilter.ALL || selectedFilter == ChartFilter.EXPENSES) {
                    ChartLegendItem(label = expenseLabel, color = MaterialTheme.colorScheme.error)
                }
                if (selectedFilter == ChartFilter.ALL || selectedFilter == ChartFilter.INCOME) {
                    ChartLegendItem(label = incomeLabel, color = MaterialTheme.colorScheme.secondary)
                }
                if (selectedFilter == ChartFilter.NET) {
                    ChartLegendItem(label = netLabel, color = MaterialTheme.colorScheme.primary)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (selectedDayData != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(FlatTokens.ControlRadius),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = selectedDayData.dateLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        val detailText = if (selectedFilter == ChartFilter.NET) {
                            val netPrefix = if (selectedDayData.netPaise >= 0) "+" else "-"
                            "Net $netPrefix${Money.formatPaise(abs(selectedDayData.netPaise))}"
                        } else {
                            "$expenseShortLabel ${Money.formatPaise(selectedDayData.expensePaise)} · $incomeShortLabel ${Money.formatPaise(selectedDayData.incomePaise)}"
                        }
                        Text(
                            text = detailText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            // Pinned Y-Axis + Scrollable Plot Canvas with aligned X-Axis Day Ticks
            val scrollState = rememberScrollState()
            val canvasWidthDp = (dailyDataList.size * 24).dp.coerceAtLeast(280.dp)
            val plotHeight = 168.dp
            val totalCanvasHeight = 192.dp // 168dp plot + 24dp X-axis labels
            val gridColor = MaterialTheme.colorScheme.outlineVariant
            val zeroAxisColor = MaterialTheme.colorScheme.outline
            val surfaceColor = MaterialTheme.colorScheme.surface
            val expenseLineColor = MaterialTheme.colorScheme.error
            val incomeLineColor = MaterialTheme.colorScheme.secondary
            val netLineColor = MaterialTheme.colorScheme.primary
            val labelTextColor = MaterialTheme.colorScheme.onSurfaceVariant
            val labelStyle = MaterialTheme.typography.labelSmall
            val textMeasurer = rememberTextMeasurer()

            Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    // Left Pinned Y-Axis Labels
                    Column(
                        modifier = Modifier
                            .width(48.dp)
                            .height(plotHeight)
                            .padding(end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        chartScale.tickValues.forEach { tick ->
                            Text(
                                text = formatCompactRupees(tick),
                                style = labelStyle,
                                color = labelTextColor,
                                textAlign = TextAlign.End,
                                maxLines = 1
                            )
                        }
                    }

                    // Scrollable Canvas (Plot + Aligned X-Axis Ticks inside one Canvas)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(scrollState)
                    ) {
                        FlatDailyChartCanvas(
                            dataList = dailyDataList,
                            filter = selectedFilter,
                            scale = chartScale,
                            selectedIndex = selectedDayIndex,
                            gridColor = gridColor,
                            zeroAxisColor = zeroAxisColor,
                            nodeCenterColor = surfaceColor,
                            expenseColor = expenseLineColor,
                            incomeColor = incomeLineColor,
                            netColor = netLineColor,
                            axisLabelColor = labelTextColor,
                            axisLabelStyle = labelStyle,
                            textMeasurer = textMeasurer,
                            onPointSelected = { idx ->
                                selectedDayIndex = if (selectedDayIndex == idx) null else idx
                            },
                            modifier = Modifier
                                .width(canvasWidthDp)
                                .height(totalCanvasHeight)
                        )
                    }
                }

                if (!hasAnyActivityForFilter) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 48.dp)
                            .height(plotHeight),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(FlatTokens.ControlRadius),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = "No activity in $monthNameFormatted",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChartLegendItem(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun FlatDailyChartCanvas(
    dataList: List<DailyData>,
    filter: ChartFilter,
    scale: ChartScale,
    selectedIndex: Int?,
    gridColor: Color,
    zeroAxisColor: Color,
    nodeCenterColor: Color,
    expenseColor: Color,
    incomeColor: Color,
    netColor: Color,
    axisLabelColor: Color,
    axisLabelStyle: TextStyle,
    textMeasurer: TextMeasurer,
    onPointSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier.pointerInput(dataList) {
            detectTapGestures { offset ->
                if (dataList.isEmpty()) return@detectTapGestures
                val padX = 12.dp.toPx()
                val usableWidth = (size.width - padX * 2).coerceAtLeast(1f)
                val stepX = usableWidth / (dataList.size - 1).coerceAtLeast(1)
                val tappedIndex = ((offset.x - padX + stepX / 2f) / stepX)
                    .toInt()
                    .coerceIn(0, dataList.size - 1)
                onPointSelected(tappedIndex)
            }
        }
    ) {
        if (dataList.isEmpty()) return@Canvas

        val padX = 12.dp.toPx()
        val padTop = 10.dp.toPx()
        val axisAreaHeight = 24.dp.toPx()
        val plotBottom = size.height - axisAreaHeight - 8.dp.toPx()
        val usableHeight = (plotBottom - padTop).coerceAtLeast(1f)
        val usableWidth = (size.width - padX * 2).coerceAtLeast(1f)
        val stepX = usableWidth / (dataList.size - 1).coerceAtLeast(1)

        val span = (scale.maxPaise - scale.minPaise).coerceAtLeast(1L).toFloat()

        fun getY(value: Long): Float {
            val fraction = ((value - scale.minPaise).toFloat() / span).coerceIn(0f, 1f)
            return plotBottom - (fraction * usableHeight)
        }

        // Grid lines aligned with Y-axis ticks
        val gridStroke = 1.dp.toPx()
        scale.tickValues.forEach { tick ->
            val y = getY(tick)
            val isZeroLine = tick == 0L && scale.minPaise < 0L
            drawLine(
                color = if (isZeroLine) zeroAxisColor else gridColor,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = gridStroke,
                pathEffect = if (isZeroLine) PathEffect.dashPathEffect(floatArrayOf(8f, 6f)) else null
            )
        }

        // Selected day vertical guide
        if (selectedIndex != null && selectedIndex in dataList.indices) {
            val x = padX + selectedIndex * stepX
            drawLine(
                color = netColor.copy(alpha = 0.6f),
                start = Offset(x, padTop),
                end = Offset(x, plotBottom),
                strokeWidth = 1.5.dp.toPx()
            )
        }

        // Series curves & non-zero data nodes
        if (filter == ChartFilter.ALL || filter == ChartFilter.EXPENSES) {
            val values = dataList.map { it.expensePaise }
            val points = values.mapIndexed { idx, v -> Offset(padX + idx * stepX, getY(v)) }
            drawFlatSeries(points, values, expenseColor, nodeCenterColor, selectedIndex)
        }

        if (filter == ChartFilter.ALL || filter == ChartFilter.INCOME) {
            val values = dataList.map { it.incomePaise }
            val points = values.mapIndexed { idx, v -> Offset(padX + idx * stepX, getY(v)) }
            drawFlatSeries(points, values, incomeColor, nodeCenterColor, selectedIndex)
        }

        if (filter == ChartFilter.NET) {
            val values = dataList.map { it.netPaise }
            val points = values.mapIndexed { idx, v -> Offset(padX + idx * stepX, getY(v)) }
            drawFlatSeries(points, values, netColor, nodeCenterColor, selectedIndex)
        }

        // Aligned X-Axis Day Ticks drawn at exact plot X coordinates
        val labelY = size.height - axisAreaHeight + 4.dp.toPx()
        dataList.forEachIndexed { idx, data ->
            val dayNum = data.dayOfMonth
            val isSelected = selectedIndex == idx
            if (dayNum == 1 || dayNum % 5 == 0 || dayNum == dataList.size || isSelected) {
                val measured = textMeasurer.measure(
                    text = "$dayNum",
                    style = axisLabelStyle.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) netColor else axisLabelColor
                    )
                )
                val x = (padX + idx * stepX - measured.size.width / 2f)
                    .coerceIn(0f, (size.width - measured.size.width).coerceAtLeast(0f))
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(x, labelY)
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawFlatSeries(
    points: List<Offset>,
    values: List<Long>,
    color: Color,
    nodeCenterColor: Color,
    selectedIndex: Int?
) {
    if (points.size < 2) return

    val path = Path()
    path.moveTo(points[0].x, points[0].y)

    for (i in 0 until points.size - 1) {
        val p0 = points[i]
        val p1 = points[i + 1]
        val controlX = p0.x + (p1.x - p0.x) / 2f
        path.cubicTo(controlX, p0.y, controlX, p1.y, p1.x, p1.y)
    }

    drawPath(
        path = path,
        color = color,
        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
    )

    points.forEachIndexed { idx, point ->
        val isSelected = selectedIndex == idx
        val hasValue = values[idx] != 0L
        if (hasValue || isSelected) {
            val outerRadius = if (isSelected) 5.dp.toPx() else 3.5.dp.toPx()
            val innerRadius = if (isSelected) 2.5.dp.toPx() else 1.75.dp.toPx()
            drawCircle(color = color, radius = outerRadius, center = point)
            drawCircle(color = nodeCenterColor, radius = innerRadius, center = point)
        }
    }
}

private fun computeChartScale(dataList: List<DailyData>, filter: ChartFilter): ChartScale {
    if (filter == ChartFilter.NET) {
        val maxPos = dataList.maxOfOrNull { it.netPaise }?.coerceAtLeast(0L) ?: 0L
        val minNeg = dataList.minOfOrNull { it.netPaise }?.coerceAtMost(0L) ?: 0L
        val peak = maxOf(maxPos, abs(minNeg)).coerceAtLeast(100000L) // at least ₹1,000
        val niceHalf = roundUpNice(peak)
        val hasNeg = minNeg < 0L
        val hasPos = maxPos > 0L
        return when {
            hasNeg && hasPos -> ChartScale(
                minPaise = -niceHalf,
                maxPaise = niceHalf,
                tickValues = listOf(niceHalf, niceHalf / 2L, 0L, -niceHalf / 2L, -niceHalf)
            )
            hasNeg -> ChartScale(
                minPaise = -niceHalf,
                maxPaise = 0L,
                tickValues = listOf(0L, -niceHalf / 2L, -niceHalf)
            )
            else -> ChartScale(
                minPaise = 0L,
                maxPaise = niceHalf,
                tickValues = listOf(niceHalf, niceHalf / 2L, 0L)
            )
        }
    }

    val rawMax = dataList.maxOfOrNull { data ->
        when (filter) {
            ChartFilter.ALL -> maxOf(data.expensePaise, data.incomePaise)
            ChartFilter.EXPENSES -> data.expensePaise
            ChartFilter.INCOME -> data.incomePaise
            ChartFilter.NET -> 0L
        }
    }?.coerceAtLeast(100000L) ?: 100000L

    val niceMax = roundUpNice(rawMax)
    val step = niceMax / 4L
    return ChartScale(
        minPaise = 0L,
        maxPaise = niceMax,
        tickValues = listOf(niceMax, step * 3L, step * 2L, step, 0L)
    )
}

private fun roundUpNice(valuePaise: Long): Long {
    val niceCeilings = longArrayOf(
        100_000L,       // ₹1k
        200_000L,       // ₹2k
        500_000L,       // ₹5k
        1_000_000L,     // ₹10k
        2_000_000L,     // ₹20k
        5_000_000L,     // ₹50k
        10_000_000L,    // ₹1L
        20_000_000L,    // ₹2L
        50_000_000L,    // ₹5L
        100_000_000L    // ₹10L
    )
    return niceCeilings.firstOrNull { it >= valuePaise }
        ?: (ceil(valuePaise / 10_000_000.0).toLong() * 10_000_000L)
}

private fun formatCompactRupees(paise: Long): String {
    if (paise == 0L) return "₹0"
    val sign = if (paise < 0L) "-" else ""
    val rupees = abs(paise) / 100.0
    val formatted = when {
        rupees >= 100_000.0 -> {
            val lakhs = rupees / 100_000.0
            if (lakhs % 1.0 == 0.0) "${lakhs.toInt()}L" else String.format(Locale.US, "%.1fL", lakhs)
        }
        rupees >= 1_000.0 -> {
            val k = rupees / 1_000.0
            if (k % 1.0 == 0.0) "${k.toInt()}k" else String.format(Locale.US, "%.1fk", k)
        }
        else -> "${rupees.toInt()}"
    }
    return "${sign}₹$formatted"
}

private fun computeDailyData(
    transactions: List<Transaction>,
    year: Int,
    month: Int
): List<DailyData> {
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month)
        set(Calendar.DAY_OF_MONTH, 1)
    }

    val maxDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    val dailyMap = mutableMapOf<Int, MutableList<Transaction>>()

    for (d in 1..maxDays) {
        dailyMap[d] = mutableListOf()
    }

    val monthName = SimpleDateFormat("MMM", Locale.getDefault()).format(cal.time)

    transactions.forEach { tx ->
        val txCal = Calendar.getInstance().apply { timeInMillis = tx.occurredAt }
        if (txCal.get(Calendar.YEAR) == year && txCal.get(Calendar.MONTH) == month) {
            val day = txCal.get(Calendar.DAY_OF_MONTH)
            if (day in 1..maxDays) {
                dailyMap[day]?.add(tx)
            }
        }
    }

    return (1..maxDays).map { day ->
        val list = dailyMap[day] ?: emptyList()
        val income = list.filter { it.type == TransactionType.INCOME }.sumOf { it.amountPaise }
        val expense = list.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountPaise }
        val net = income - expense
        DailyData(
            dayOfMonth = day,
            dateLabel = "$day $monthName",
            incomePaise = income,
            expensePaise = expense,
            netPaise = net
        )
    }
}
