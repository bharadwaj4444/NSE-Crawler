package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StockPriceHistory
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun StockChart(
    history: List<StockPriceHistory>,
    modifier: Modifier = Modifier,
    isPositive: Boolean = true
) {
    if (history.size < 2) {
        Box(
            modifier = modifier,
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Awaiting Crawl History",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Perform periodic crawls to generate price points.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
        return
    }

    // Sort by timestamp asc
    val sortedPoints = remember(history) { history.sortedBy { it.timestamp } }
    
    // Y Sizing calculations
    val prices = sortedPoints.map { it.price }
    val maxPrice = remember(prices) { prices.maxOrNull() ?: 1.0 }
    val minPrice = remember(prices) { prices.minOrNull() ?: 0.0 }
    val priceDiff = remember(maxPrice, minPrice) { (maxPrice - minPrice).coerceAtLeast(0.01) }
    
    // Add 10% breathing room to chart limits
    val yBuffer = priceDiff * 0.1
    val yMax = maxPrice + yBuffer
    val yMin = (minPrice - yBuffer).coerceAtLeast(0.0)
    val finalDiff = yMax - yMin

    val chartColor = if (isPositive) Color(0xFFB4E5A2) else Color(0xFFF2B8B5)
    val textMeasurer = rememberTextMeasurer()
    val axisLabelStyle = TextStyle(
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
        fontSize = 11.sp
    )

    // Resolve Material Theme colors outside of the Canvas draw block
    val m3PrimaryColor = MaterialTheme.colorScheme.primary
    val m3OnPrimaryColor = MaterialTheme.colorScheme.onPrimary
    val m3OnSurfaceVariantColor = MaterialTheme.colorScheme.onSurfaceVariant

    // Scrap tick state management on drag gesture
    var dragX by remember { mutableStateOf<Float?>(null) }
    val sdf = remember { SimpleDateFormat("hh:mm:ss a", Locale.getDefault()) }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(sortedPoints) {
                detectDragGestures(
                    onDragStart = { offset -> dragX = offset.x },
                    onDrag = { change, _ -> dragX = change.position.x },
                    onDragEnd = { dragX = null },
                    onDragCancel = { dragX = null }
                )
            }
            .pointerInput(sortedPoints) {
                detectTapGestures(
                    onPress = { offset ->
                        dragX = offset.x
                        tryAwaitRelease()
                        dragX = null
                    }
                )
            }
    ) {
        val width = size.width
        val height = size.height

        val gridLinesCount = 4
        
        // 1. Draw Grid Lines and Y-Value labels
        for (i in 0..gridLinesCount) {
            val yFactor = i.toFloat() / gridLinesCount
            val rawY = height - (yFactor * height)
            
            // Adjust bounds slightly
            val boundY = rawY.coerceIn(12.dp.toPx(), height - 12.dp.toPx())
            val priceVal = yMin + (yFactor * finalDiff)

            // Horizontal dotted grid lines
            drawLine(
                color = Color.LightGray.copy(alpha = 0.25f),
                start = Offset(0f, boundY),
                end = Offset(width, boundY),
                strokeWidth = 1.dp.toPx()
            )

            // Text Label
            val priceString = "₹${String.format("%.2f", priceVal)}"
            drawText(
                textMeasurer = textMeasurer,
                text = priceString,
                topLeft = Offset(width - 70.dp.toPx(), boundY - 8.dp.toPx()),
                style = axisLabelStyle
            )
        }

        // 2. Map coordinates of stock points
        val stepX = width / (sortedPoints.size - 1)
        val points = sortedPoints.mapIndexed { idx, priceHistory ->
            val x = idx * stepX
            val rawY = (priceHistory.price - yMin) / finalDiff
            val y = height - (rawY.toFloat() * height)
            // Clamp coordinates inside safe Canvas zones
            Offset(x, y.coerceIn(8.dp.toPx(), height - 8.dp.toPx()))
        }

        // 3. Draw Area Fill Under the Graph
        val path = Path().apply {
            moveTo(0f, height)
            points.forEach { offset ->
                lineTo(offset.x, offset.y)
            }
            lineTo(width, height)
            close()
        }

        drawPath(
            path = path,
            brush = Brush.verticalGradient(
                colors = listOf(
                    chartColor.copy(alpha = 0.28f),
                    chartColor.copy(alpha = 0.00f)
                ),
                startY = 0f,
                endY = height
            )
        )

        // 4. Draw Price Line Curve
        val strokePath = Path().apply {
            if (points.isNotEmpty()) {
                moveTo(points[0].x, points[0].y)
                for (i in 1 until points.size) {
                    lineTo(points[i].x, points[i].y)
                }
            }
        }

        drawPath(
            path = strokePath,
            color = chartColor,
            style = Stroke(width = 2.5.dp.toPx(), join = StrokeJoin.Round)
        )

        // 5. Intercept Scrub / Drag Hover Crosshairs
        dragX?.let { currentX ->
            val clampedX = currentX.coerceIn(0f, width)
            val index = (clampedX / stepX).toInt().coerceIn(0, sortedPoints.size - 1)
            val selectedPoint = sortedPoints[index]
            val mappedOffset = points[index]

            // Vertical crosshair indicator
            drawLine(
                color = chartColor.copy(alpha = 0.6f),
                start = Offset(mappedOffset.x, 0f),
                end = Offset(mappedOffset.x, height),
                strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
            )

            // Inner circle highlight core
            drawCircle(
                color = chartColor,
                radius = 6.dp.toPx(),
                center = mappedOffset
            )
            // Outer pulse circle
            drawCircle(
                color = chartColor.copy(alpha = 0.2f),
                radius = 12.dp.toPx(),
                center = mappedOffset
            )

            // Scrub Tooltip Details using resolved values
            val timeString = sdf.format(Date(selectedPoint.timestamp))
            val detailsText = "₹${String.format("%.2f", selectedPoint.price)} ($timeString)"
            val dynamicStyle = TextStyle(
                color = m3OnPrimaryColor,
                fontSize = 11.sp
            )
            
            // Build text measurements
            val textLayoutResult = textMeasurer.measure(detailsText, dynamicStyle)
            val boxWidth = textLayoutResult.size.width + 16.dp.toPx()
            val boxHeight = textLayoutResult.size.height + 8.dp.toPx()

            // Safe Tooltip alignment coordinates on edges
            val tooltipX = (mappedOffset.x - boxWidth / 2).coerceIn(4.dp.toPx(), width - boxWidth - 4.dp.toPx())
            val tooltipY = (mappedOffset.y - boxHeight - 8.dp.toPx()).coerceIn(4.dp.toPx(), height - boxHeight)

            // Draw Tooltip Container with pre-resolved colors
            drawRoundRect(
                color = m3PrimaryColor,
                topLeft = Offset(tooltipX, tooltipY),
                size = Size(boxWidth, boxHeight),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )

            // Draw Tooltip Text specifications
            drawText(
                textMeasurer = textMeasurer,
                text = detailsText,
                topLeft = Offset(tooltipX + 8.dp.toPx(), tooltipY + 4.dp.toPx()),
                style = dynamicStyle
            )
        }
    }
}
