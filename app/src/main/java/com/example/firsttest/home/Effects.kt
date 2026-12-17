package com.example.firsttest.home

import android.graphics.RuntimeShader
import android.provider.Settings
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.FloatState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.sin

private const val TWO_PI = (2 * PI).toFloat()

/**
 * Секунды с появления экрана, общие для всех «живых» элементов. Читать только при рисовании,
 * чтобы не вызывать рекомпозицию. Стоит на месте, если анимации отключены в системе.
 */
@Composable
fun rememberAnimationClock(): FloatState {
    val resolver = LocalContext.current.contentResolver
    val seconds = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(resolver) {
        val scale = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        if (scale == 0f) return@LaunchedEffect
        val start = withInfiniteAnimationFrameMillis { it }
        while (true) {
            withInfiniteAnimationFrameMillis { seconds.floatValue = (it - start) / 1000f }
        }
    }
    return seconds
}

private const val FLOW_SHADER = """
    uniform float2 size;
    uniform float time;
    layout(color) uniform half4 colorA;
    layout(color) uniform half4 colorB;
    layout(color) uniform half4 colorC;

    half4 main(float2 coord) {
        float2 p = coord / size.y;
        float t = time * 0.35;
        for (int i = 1; i < 4; i++) {
            float n = float(i);
            p.x += 0.42 / n * sin(n * 1.7 * p.y + t + n);
            p.y += 0.36 / n * cos(n * 1.5 * p.x + t * 0.8);
        }
        float a = 0.5 + 0.5 * sin(p.x * 2.1 + t * 0.6);
        float b = 0.5 + 0.5 * cos(p.y * 2.6 - t * 0.4);
        half4 color = mix(colorA, colorB, half(smoothstep(0.15, 0.85, a)));
        return mix(color, colorC, half(smoothstep(0.35, 0.95, b)));
    }
"""

/** Медленно перетекающий фон на AGSL-шейдере. */
fun Modifier.flowingBackground(clock: FloatState, a: Color, b: Color, c: Color): Modifier =
    drawWithCache {
        val shader = RuntimeShader(FLOW_SHADER).apply {
            setFloatUniform("size", size.width, size.height)
            setColorUniform("colorA", a.toArgb())
            setColorUniform("colorB", b.toArgb())
            setColorUniform("colorC", c.toArgb())
        }
        onDrawBehind {
            shader.setFloatUniform("time", clock.floatValue)
            drawRect(ShaderBrush(shader))
        }
    }

/** Заливка «водой» снизу вверх; [level] от 0 до 1. */
fun Modifier.waterFill(clock: FloatState, level: () -> Float, color: Color): Modifier =
    drawWithCache {
        val path = Path()
        val amplitude = 4.dp.toPx()
        val step = 4.dp.toPx()
        onDrawBehind {
            val value = level()
            if (value <= 0f) return@onDrawBehind
            // У полного стакана волна уходит за верхний край.
            val top = size.height - value * (size.height + amplitude)
            path.rewind()
            path.moveTo(0f, size.height)
            var x = 0f
            while (x < size.width + step) {
                path.lineTo(x, top + amplitude * sin(x / size.width * TWO_PI * 1.5f + clock.floatValue * 2f))
                x += step
            }
            path.lineTo(size.width + step, size.height)
            path.close()
            drawPath(path, color)
        }
    }

/** Индикатор прогресса: пройденная часть бежит волной, остаток — ровная линия. */
@Composable
fun WavyProgress(
    clock: FloatState,
    progress: () -> Float,
    color: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
) {
    val path = remember { Path() }
    Canvas(modifier) {
        val stroke = 6.dp.toPx()
        val gap = 10.dp.toPx()
        val step = 2.dp.toPx()
        val wavelength = 36.dp.toPx()
        val left = stroke / 2
        val right = size.width - stroke / 2
        val middle = size.height / 2
        val value = progress().coerceIn(0f, 1f)
        val end = left + (right - left) * value
        val trackStart = if (value > 0f) end + gap else left

        if (trackStart < right) {
            drawLine(trackColor, Offset(trackStart, middle), Offset(right, middle), stroke, StrokeCap.Round)
        }
        if (value > 0f) {
            // На концах шкалы волна успокаивается.
            val amplitude = (size.height - stroke) / 2 * (minOf(value, 1f - value) * 8f).coerceAtMost(1f)
            fun y(x: Float) = middle + amplitude * sin(x / wavelength * TWO_PI - clock.floatValue * 2.5f)
            path.rewind()
            path.moveTo(left, y(left))
            var x = left + step
            while (x < end) {
                path.lineTo(x, y(x))
                x += step
            }
            path.lineTo(end, y(end))
            drawPath(path, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
