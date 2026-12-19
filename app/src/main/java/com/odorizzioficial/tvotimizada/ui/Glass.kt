package com.odorizzioficial.tvotimizada.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.odorizzioficial.tvotimizada.ui.theme.Coral
import com.odorizzioficial.tvotimizada.ui.theme.Cyan
import com.odorizzioficial.tvotimizada.ui.theme.Indigo
import com.odorizzioficial.tvotimizada.ui.theme.Mint
import com.odorizzioficial.tvotimizada.ui.theme.Night
import com.odorizzioficial.tvotimizada.ui.theme.TextHigh
import com.odorizzioficial.tvotimizada.ui.theme.TextMid
import com.odorizzioficial.tvotimizada.ui.theme.Violet

/**
 * Fundo "liquid glass": base escura com luz colorida difusa nas bordas da tela,
 * para o vidro dos cartoes ter o que refletir. So degrades suaves, sem formas.
 */
@Composable
fun GlassBackground(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Night)
            .drawBehind {
                val w = size.width
                val h = size.height
                val r = maxOf(w, h)
                drawRect(
                    Brush.radialGradient(
                        listOf(Indigo.copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(0f, 0f), radius = r * 0.9f
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        listOf(Cyan.copy(alpha = 0.35f), Color.Transparent),
                        center = Offset(w, h * 0.55f), radius = r * 0.8f
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        listOf(Violet.copy(alpha = 0.40f), Color.Transparent),
                        center = Offset(w * 0.2f, h), radius = r * 0.85f
                    )
                )
            }
    ) { content() }
}

private val CardShape = RoundedCornerShape(28.dp)

/** Cartao de vidro: transparencia, reflexo no topo e borda de luz. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    tint: Color = Color.White,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(
                Brush.verticalGradient(
                    listOf(tint.copy(alpha = 0.16f), tint.copy(alpha = 0.06f), Color.White.copy(alpha = 0.04f))
                )
            )
            .border(
                1.dp,
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.55f),
                        Color.White.copy(alpha = 0.08f),
                        Color.White.copy(alpha = 0.25f)
                    ),
                    start = Offset(0f, 0f),
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                ),
                CardShape
            )
            .drawBehind {
                // Brilho de luz no topo, como uma lamina de vidro.
                drawRect(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.10f), Color.Transparent),
                        startY = 0f, endY = size.height * 0.35f
                    )
                )
            }
            .padding(20.dp),
        content = content
    )
}

/** Titulo de secao com numero do passo. */
@Composable
fun StepHeader(step: String, title: String, icon: ImageVector) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(Indigo, Cyan))),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column {
            if (step.isNotEmpty()) Text(step, style = MaterialTheme.typography.bodySmall, color = TextMid)
            Text(title, style = MaterialTheme.typography.titleLarge, color = TextHigh)
        }
    }
}

enum class ButtonStyle { Primary, Glass, Danger, YouTube }

/**
 * Botao em pilula. Funciona com toque e com o direcional do controle da TV:
 * ao receber foco a borda acende.
 */
@Composable
fun GlassButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    style: ButtonStyle = ButtonStyle.Glass,
    enabled: Boolean = true,
    loading: Boolean = false,
    height: Dp = 52.dp
) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val shape = RoundedCornerShape(50)
    val borderColor by animateColorAsState(
        if (focused) Color.White else Color.White.copy(alpha = if (style == ButtonStyle.Primary) 0.45f else 0.22f),
        label = "border"
    )
    val fill: Brush = when (style) {
        ButtonStyle.Primary -> Brush.linearGradient(listOf(Indigo, Cyan))
        ButtonStyle.Danger -> Brush.linearGradient(listOf(Coral.copy(alpha = 0.55f), Violet.copy(alpha = 0.45f)))
        ButtonStyle.YouTube -> Brush.linearGradient(listOf(Color(0xFFFF0000), Color(0xFFCC0000)))
        ButtonStyle.Glass -> Brush.verticalGradient(
            listOf(Color.White.copy(alpha = if (focused) 0.26f else 0.14f), Color.White.copy(alpha = 0.05f))
        )
    }
    Row(
        modifier
            .height(height)
            .clip(shape)
            .background(fill, alpha = if (enabled) 1f else 0.4f)
            .border(if (focused) 2.dp else 1.dp, borderColor, shape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled && !loading,
                onClick = onClick
            )
            .padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (loading) {
            CircularProgressIndicator(Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
        } else if (icon != null) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
        }
        Text(
            text,
            color = Color.White.copy(alpha = if (enabled) 1f else 0.6f),
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
    }
}

/** Etiqueta pequena (Original, Novo, Ativo...). */
@Composable
fun Pill(text: String, color: Color) {
    Text(
        text,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.18f))
            .border(1.dp, color.copy(alpha = 0.5f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 3.dp),
        color = color,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.SemiBold,
        maxLines = 1,
        softWrap = false
    )
}

/** Linha de status de uma tarefa (rodando, ok ou erro). */
@Composable
fun TaskStatus(task: Task) {
    when (task) {
        Task.Idle -> Unit
        is Task.Running -> Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
            Text(task.label, color = TextMid, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            val track = Color.White.copy(alpha = 0.12f)
            if (task.progress in 0f..1f) {
                LinearProgressIndicator(
                    progress = { task.progress },
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)),
                    color = Cyan, trackColor = track
                )
            } else {
                LinearProgressIndicator(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)),
                    color = Cyan, trackColor = track
                )
            }
        }

        is Task.Done -> Notice(task.message, Mint)
        is Task.Failed -> Notice(task.message, Coral)
    }
}

@Composable
fun Notice(text: String, color: Color) {
    Text(
        text,
        modifier = Modifier
            .padding(top = 14.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        color = TextHigh,
        style = MaterialTheme.typography.bodyMedium
    )
}

/** Botao redondo de vidro so com icone (ex.: engrenagem). */
@Composable
fun GlassIconButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    Box(
        Modifier
            .size(52.dp)
            .clip(RoundedCornerShape(50))
            .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (focused) 0.28f else 0.16f), Color.White.copy(alpha = 0.05f))))
            .border(if (focused) 2.dp else 1.dp, Color.White.copy(alpha = if (focused) 1f else 0.3f), RoundedCornerShape(50))
            .clickable(interactionSource = interaction, indication = LocalIndication.current, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(26.dp))
    }
}
