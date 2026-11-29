package com.example.expenseauto.ui.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.expenseauto.ui.component.FlatCard
import com.example.expenseauto.ui.component.FlatTokens
import com.example.expenseauto.ui.theme.MossAccentLight
import com.example.expenseauto.ui.theme.SemanticIncomeLight
import com.example.expenseauto.ui.theme.WarmRaisedLight
import com.example.expenseauto.ui.theme.WarmSurfaceLight
import com.example.expenseauto.ui.theme.WarmTextMutedLight
import kotlinx.coroutines.delay

data class SplashQuote(
    val text: String,
    val author: String
)

private val SPLASH_QUOTES = listOf(
    SplashQuote(
        text = "Beware of little expenses; a small leak will sink a great ship.",
        author = "Benjamin Franklin"
    ),
    SplashQuote(
        text = "Do not save what is left after spending, but spend what is left after saving.",
        author = "Warren Buffett"
    ),
    SplashQuote(
        text = "A budget is telling your money where to go instead of wondering where it went.",
        author = "Dave Ramsey"
    ),
    SplashQuote(
        text = "Wealth consists not in having great possessions, but in having few wants.",
        author = "Epictetus"
    ),
    SplashQuote(
        text = "Frugality includes all the other virtues.",
        author = "Marcus Tullius Cicero"
    )
)

@Composable
fun SplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val quote = remember { SPLASH_QUOTES.random() }

    LaunchedEffect(Unit) {
        delay(2200L)
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onFinished
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            ExpenseAutoMark(modifier = Modifier.size(72.dp))

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "ExpenseAuto",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "Offline personal expense ledger",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(32.dp))

            FlatCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(FlatTokens.HeroPadding),
                    horizontalAlignment = Alignment.Start
                ) {
                    Icon(
                        imageVector = Icons.Default.FormatQuote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = quote.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "— ${quote.author}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Text(
            text = "Tap anywhere to continue",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp)
        )
    }
}

/**
 * Matches the launcher icon vector mark in Warm Paper & Moss.
 */
@Composable
fun ExpenseAutoMark(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MossAccentLight),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            fun sx(v: Float) = (v / 108f) * w
            fun sy(v: Float) = (v / 108f) * h

            // Warm Paper card silhouette
            val cardLeft = sx(28f)
            val cardTop = sy(20f)
            val cardWidth = sx(52f)
            val cardHeight = sy(68f)
            drawRoundRect(
                color = WarmSurfaceLight,
                topLeft = Offset(cardLeft, cardTop),
                size = Size(cardWidth, cardHeight),
                cornerRadius = CornerRadius(sx(6f), sy(6f))
            )

            // Top ledger band
            drawRoundRect(
                color = WarmRaisedLight,
                topLeft = Offset(cardLeft, cardTop),
                size = Size(cardWidth, sy(12f)),
                cornerRadius = CornerRadius(sx(6f), sy(6f))
            )

            // Rupee glyph
            val stroke = Stroke(
                width = sx(4.2f),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
            drawLine(
                color = MossAccentLight,
                start = Offset(sx(41f), sy(42f)),
                end = Offset(sx(67f), sy(42f)),
                strokeWidth = stroke.width,
                cap = StrokeCap.Round
            )
            drawLine(
                color = MossAccentLight,
                start = Offset(sx(41f), sy(50.5f)),
                end = Offset(sx(67f), sy(50.5f)),
                strokeWidth = stroke.width,
                cap = StrokeCap.Round
            )
            val rupeePath = Path().apply {
                moveTo(sx(47f), sy(42f))
                lineTo(sx(53f), sy(42f))
                cubicTo(sx(59f), sy(42f), sx(62f), sy(45.5f), sx(62f), sy(50.5f))
                cubicTo(sx(62f), sy(55.5f), sx(58.5f), sy(59f), sx(52f), sy(59f))
                lineTo(sx(44f), sy(59f))
                lineTo(sx(61f), sy(73f))
            }
            drawPath(path = rupeePath, color = MossAccentLight, style = stroke)

            // Bottom ledger line
            drawLine(
                color = WarmTextMutedLight,
                start = Offset(sx(38f), sy(80f)),
                end = Offset(sx(61f), sy(80f)),
                strokeWidth = sx(3f),
                cap = StrokeCap.Round
            )
            drawLine(
                color = SemanticIncomeLight,
                start = Offset(sx(66f), sy(80f)),
                end = Offset(sx(70f), sy(80f)),
                strokeWidth = sx(3f),
                cap = StrokeCap.Round
            )
        }
    }
}
