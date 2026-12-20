package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import com.example.model.WallpaperConfig
import com.example.ui.theme.LocalMatrixExtras
import kotlin.math.floor
import kotlin.random.Random

private val MATRIX_GLYPHS = (
  "アイウエオカキクケコサシスセソタチツテトナニヌネノハヒフヘホマミムメモヤユヨラリルレロワヲン" +
    "0123456789ABCDEFZ:<>+-=*#"
  ).toCharArray()

private class RainColumn(
  var headY: Float,
  var speedMultiplier: Float,
  var trailLength: Int,
  var seed: Int,
  var glyphOffset: Int,
)

@Composable
fun MatrixRainWallpaper(
  config: WallpaperConfig,
  modifier: Modifier = Modifier,
) {
  val extras = LocalMatrixExtras.current
  val primaryColor = extras.glowPrimary
  val accentColor = extras.glowAccent
  val dimColor = extras.glowDim
  val voidColor = extras.voidBg

  var frameTick by remember { mutableLongStateOf(0L) }

  LaunchedEffect(config.enabled, config.speed) {
    if (!config.enabled) return@LaunchedEffect
    var lastNanos = 0L
    while (true) {
      withFrameNanos { now ->
        // Throttle gently to ~30 fps for silky visuals with low battery usage
        if (lastNanos == 0L || now - lastNanos >= 30_000_000L) {
          lastNanos = now
          frameTick = now
        }
      }
    }
  }

  val columns = remember {
    Array(48) { idx ->
      val rnd = Random(idx * 997 + 42)
      RainColumn(
        headY = rnd.nextFloat() * 48f - 18f,
        speedMultiplier = 0.55f + rnd.nextFloat() * 1.15f,
        trailLength = 8 + rnd.nextInt(14),
        seed = rnd.nextInt(10000),
        glyphOffset = rnd.nextInt(MATRIX_GLYPHS.size),
      )
    }
  }

  val headPaint = remember {
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = Typeface.MONOSPACE
      isFakeBoldText = true
    }
  }
  val trailPaint = remember {
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
      typeface = Typeface.MONOSPACE
    }
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(
            voidColor,
            dimColor.copy(alpha = 0.14f),
            voidColor,
          )
        )
      )
  ) {
    if (config.enabled) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        // Trigger redraw each frame tick
        val tick = frameTick
        val stepPhase = ((tick / 1_000_000L) % 10_000L)

        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        // Compute cell size dynamically from container width
        val desiredColumns = (18f + config.density * 26f).toInt().coerceIn(14, columns.size)
        val colWidth = w / desiredColumns
        val cellHeight = (colWidth * 1.25f).coerceIn(22f, 48f)
        val textPx = (cellHeight * 0.78f).coerceIn(16f, 36f)
        val maxRows = (h / cellHeight).toInt() + 2

        headPaint.textSize = textPx
        trailPaint.textSize = textPx

        val headColorBase = accentColor.copy(alpha = (config.opacity * 1.25f).coerceIn(0.18f, 0.96f))
        val primaryBase = primaryColor
        val opacityScale = config.opacity.coerceIn(0.15f, 0.85f)
        val velocity = 0.18f + config.speed * 0.42f

        drawIntoCanvas { canvas ->
          val nc = canvas.nativeCanvas

          for (i in 0 until desiredColumns) {
            val col = columns[i]
            val x = i * colWidth + colWidth * 0.18f

            // Advance head position deterministically per frame tick
            if (tick != 0L) {
              col.headY += velocity * col.speedMultiplier
              if ((col.headY - col.trailLength) > maxRows) {
                col.headY = -(Random.nextFloat() * 14f)
                col.speedMultiplier = 0.55f + Random.nextFloat() * 1.15f
                col.trailLength = 8 + Random.nextInt(15)
                col.glyphOffset = Random.nextInt(MATRIX_GLYPHS.size)
              }
            }

            val headRow = floor(col.headY).toInt()
            val flickerBucket = (stepPhase / (140 + (i % 5) * 45)).toInt()

            for (t in 0..col.trailLength) {
              val row = headRow - t
              if (row < 0 || row > maxRows) continue
              val y = row * cellHeight
              val glyphIdx = kotlin.math.abs(col.glyphOffset + row * 7 + (if (t == 0) flickerBucket else (t * 3 + flickerBucket / 3))) % MATRIX_GLYPHS.size
              val glyph = MATRIX_GLYPHS[glyphIdx].toString()

              if (t == 0) {
                // Bright phosphor leading glyph with soft glow feel
                headPaint.color = headColorBase.toArgb()
                nc.drawText(glyph, x, y, headPaint)
              } else {
                val fade = (1f - t.toFloat() / col.trailLength.toFloat()).coerceIn(0f, 1f)
                val alpha = (fade * fade * opacityScale).coerceIn(0.03f, 0.82f)
                trailPaint.color = primaryBase.copy(alpha = alpha).toArgb()
                nc.drawText(glyph, x, y, trailPaint)
              }
            }
          }
        }

        // Subtle CRT scanlines
        val scanStep = 6f
        val scanColor = Color.Black.copy(alpha = 0.14f)
        var sy = 0f
        while (sy < h) {
          drawLine(
            color = scanColor,
            start = Offset(0f, sy),
            end = Offset(w, sy),
            strokeWidth = 1f,
          )
          sy += scanStep
        }
      }
    }

    // Soft readability vignette so foreground cards stay razor-sharp
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors = listOf(
              voidColor.copy(alpha = 0.62f),
              voidColor.copy(alpha = 0.34f),
              voidColor.copy(alpha = 0.42f),
              voidColor.copy(alpha = 0.78f),
            )
          )
        )
    )
  }
}
