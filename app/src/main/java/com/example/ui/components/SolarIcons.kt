package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Native Jetpack Compose Solar icon library (Linear & Bold styles) built on a 24dp viewport
 * with Solar's signature soft-rounded squircle geometry, 1.65dp rounded strokes (Linear),
 * and clean cutout fills (Bold).
 */
object SolarIcons {
  private val StrokeBrush = SolidColor(Color.Black)

  private inline fun linearIcon(
    name: String,
    strokeWidth: Float = 1.65f,
    crossinline block: ImageVector.Builder.() -> Unit,
  ): ImageVector =
    ImageVector.Builder(
      name = "SolarLinear.$name",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply(block).build()

  private inline fun boldIcon(
    name: String,
    crossinline block: ImageVector.Builder.() -> Unit,
  ): ImageVector =
    ImageVector.Builder(
      name = "SolarBold.$name",
      defaultWidth = 24.dp,
      defaultHeight = 24.dp,
      viewportWidth = 24f,
      viewportHeight = 24f,
    ).apply(block).build()

  private inline fun ImageVector.Builder.strokePath(
    strokeWidth: Float = 1.65f,
    crossinline block: PathBuilder.() -> Unit,
  ) {
    path(
      fill = null,
      stroke = StrokeBrush,
      strokeLineWidth = strokeWidth,
      strokeLineCap = StrokeCap.Round,
      strokeLineJoin = StrokeJoin.Round,
      pathBuilder = block,
    )
  }

  private inline fun ImageVector.Builder.fillPath(
    evenOdd: Boolean = false,
    crossinline block: PathBuilder.() -> Unit,
  ) {
    path(
      fill = StrokeBrush,
      pathFillType = if (evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
      pathBuilder = block,
    )
  }

  private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
    moveTo(cx + r, cy)
    arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = false, cx - r, cy)
    arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = false, cx + r, cy)
    close()
  }

  private fun PathBuilder.roundedRect(l: Float, t: Float, r: Float, b: Float, rx: Float) {
    val cr = rx.coerceAtMost(minOf((r - l) / 2f, (b - t) / 2f))
    moveTo(l + cr, t)
    lineTo(r - cr, t)
    arcTo(cr, cr, 0f, false, true, r, t + cr)
    lineTo(r, b - cr)
    arcTo(cr, cr, 0f, false, true, r - cr, b)
    lineTo(l + cr, b)
    arcTo(cr, cr, 0f, false, true, l, b - cr)
    lineTo(l, t + cr)
    arcTo(cr, cr, 0f, false, true, l + cr, t)
    close()
  }

  object Linear {
    val Home: ImageVector by lazy {
      linearIcon("Home") {
        strokePath {
          moveTo(3f, 10.5f)
          curveTo(3f, 9.2f, 3.6f, 8.0f, 4.7f, 7.2f)
          lineTo(10.0f, 3.4f)
          curveTo(11.2f, 2.5f, 12.8f, 2.5f, 14.0f, 3.4f)
          lineTo(19.3f, 7.2f)
          curveTo(20.4f, 8.0f, 21f, 9.2f, 21f, 10.5f)
          lineTo(21f, 17.5f)
          curveTo(21f, 19.7f, 19.2f, 21.5f, 17f, 21.5f)
          lineTo(7f, 21.5f)
          curveTo(4.8f, 21.5f, 3f, 19.7f, 3f, 17.5f)
          close()
          moveTo(9.5f, 16.5f)
          lineTo(14.5f, 16.5f)
        }
      }
    }

    val Tv: ImageVector by lazy {
      linearIcon("Tv") {
        strokePath {
          roundedRect(2.5f, 6.5f, 21.5f, 20.5f, 3.2f)
          moveTo(8.5f, 3.5f)
          lineTo(12f, 6.5f)
          lineTo(15.5f, 3.5f)
        }
      }
    }

    val Sensors: ImageVector by lazy {
      linearIcon("Sensors") {
        strokePath {
          circle(12f, 12f, 2f)
          moveTo(7.8f, 16.2f)
          arcTo(6f, 6f, 0f, false, true, 7.8f, 7.8f)
          moveTo(16.2f, 7.8f)
          arcTo(6f, 6f, 0f, false, true, 16.2f, 16.2f)
          moveTo(5.0f, 19.0f)
          arcTo(10f, 10f, 0f, false, true, 5.0f, 5.0f)
          moveTo(19.0f, 5.0f)
          arcTo(10f, 10f, 0f, false, true, 19.0f, 19.0f)
        }
      }
    }

    val ClapperboardPlay: ImageVector by lazy {
      linearIcon("ClapperboardPlay") {
        strokePath {
          roundedRect(2.5f, 3.5f, 21.5f, 20.5f, 3.5f)
          moveTo(2.8f, 8.5f)
          lineTo(21.2f, 8.5f)
          moveTo(8f, 3.5f)
          lineTo(10f, 8.5f)
          moveTo(14f, 3.5f)
          lineTo(16f, 8.5f)
          moveTo(10.2f, 12.2f)
          lineTo(15.2f, 14.8f)
          lineTo(10.2f, 17.4f)
          close()
        }
      }
    }

    val ClapperboardOpen: ImageVector by lazy {
      linearIcon("ClapperboardOpen") {
        strokePath {
          // Base slate body
          moveTo(3f, 9.8f)
          lineTo(21f, 9.8f)
          lineTo(21f, 17.6f)
          curveTo(21f, 19.8f, 19.3f, 21.2f, 17.2f, 21.2f)
          lineTo(6.8f, 21.2f)
          curveTo(4.7f, 21.2f, 3f, 19.8f, 3f, 17.6f)
          close()
          // Raised open top clapper bar
          moveTo(3.0f, 9.8f)
          lineTo(2.6f, 7.6f)
          curveTo(2.4f, 6.5f, 3.1f, 5.5f, 4.2f, 5.3f)
          lineTo(18.6f, 2.7f)
          curveTo(19.7f, 2.5f, 20.7f, 3.2f, 20.9f, 4.3f)
          lineTo(21.2f, 6.0f)
          lineTo(3.0f, 9.8f)
          // Diagonal stripes on open flap
          moveTo(7.3f, 4.8f)
          lineTo(9.4f, 8.4f)
          moveTo(12.2f, 3.9f)
          lineTo(14.3f, 7.5f)
          moveTo(16.9f, 3.0f)
          lineTo(18.7f, 6.4f)
        }
      }
    }

    val Bookmark: ImageVector by lazy {
      linearIcon("Bookmark") {
        strokePath {
          moveTo(5.5f, 6f)
          curveTo(5.5f, 4.1f, 7.1f, 2.5f, 9f, 2.5f)
          lineTo(15f, 2.5f)
          curveTo(16.9f, 2.5f, 18.5f, 4.1f, 18.5f, 6f)
          lineTo(18.5f, 20.1f)
          curveTo(18.5f, 21.1f, 17.4f, 21.7f, 16.5f, 21.1f)
          lineTo(12f, 18.0f)
          lineTo(7.5f, 21.1f)
          curveTo(6.6f, 21.7f, 5.5f, 21.1f, 5.5f, 20.1f)
          close()
        }
      }
    }

    val Download: ImageVector by lazy {
      linearIcon("Download") {
        strokePath {
          moveTo(12f, 3.5f)
          lineTo(12f, 15.2f)
          moveTo(8f, 11.5f)
          lineTo(12f, 15.5f)
          lineTo(16f, 11.5f)
          moveTo(4f, 15.5f)
          lineTo(4f, 17.5f)
          curveTo(4f, 19.4f, 5.6f, 21f, 7.5f, 21f)
          lineTo(16.5f, 21f)
          curveTo(18.4f, 21f, 20f, 19.4f, 20f, 17.5f)
          lineTo(20f, 15.5f)
        }
      }
    }

    val Settings: ImageVector by lazy {
      linearIcon("Settings") {
        strokePath {
          circle(12f, 12f, 3f)
          moveTo(13.8f, 2.8f)
          lineTo(10.2f, 2.8f)
          curveTo(9.4f, 2.8f, 8.7f, 3.3f, 8.4f, 4.0f)
          lineTo(8.1f, 4.8f)
          curveTo(7.8f, 5.3f, 7.2f, 5.6f, 6.6f, 5.5f)
          lineTo(5.7f, 5.3f)
          curveTo(5.0f, 5.1f, 4.2f, 5.4f, 3.8f, 6.1f)
          lineTo(2.4f, 8.5f)
          curveTo(2.0f, 9.2f, 2.1f, 10.0f, 2.6f, 10.6f)
          lineTo(3.2f, 11.2f)
          curveTo(3.6f, 11.6f, 3.6f, 12.4f, 3.2f, 12.8f)
          lineTo(2.6f, 13.4f)
          curveTo(2.1f, 14.0f, 2.0f, 14.8f, 2.4f, 15.5f)
          lineTo(3.8f, 17.9f)
          curveTo(4.2f, 18.6f, 5.0f, 18.9f, 5.7f, 18.7f)
          lineTo(6.6f, 18.5f)
          curveTo(7.2f, 18.4f, 7.8f, 18.7f, 8.1f, 19.2f)
          lineTo(8.4f, 20.0f)
          curveTo(8.7f, 20.7f, 9.4f, 21.2f, 10.2f, 21.2f)
          lineTo(13.8f, 21.2f)
          curveTo(14.6f, 21.2f, 15.3f, 20.7f, 15.6f, 20.0f)
          lineTo(15.9f, 19.2f)
          curveTo(16.2f, 18.7f, 16.8f, 18.4f, 17.4f, 18.5f)
          lineTo(18.3f, 18.7f)
          curveTo(19.0f, 18.9f, 19.8f, 18.6f, 20.2f, 17.9f)
          lineTo(21.6f, 15.5f)
          curveTo(22.0f, 14.8f, 21.9f, 14.0f, 21.4f, 13.4f)
          lineTo(20.8f, 12.8f)
          curveTo(20.4f, 12.4f, 20.4f, 11.6f, 20.8f, 11.2f)
          lineTo(21.4f, 10.6f)
          curveTo(21.9f, 10.0f, 22.0f, 9.2f, 21.6f, 8.5f)
          lineTo(20.2f, 6.1f)
          curveTo(19.8f, 5.4f, 19.0f, 5.1f, 18.3f, 5.3f)
          lineTo(17.4f, 5.5f)
          curveTo(16.8f, 5.6f, 16.2f, 5.3f, 15.9f, 4.8f)
          lineTo(15.6f, 4.0f)
          curveTo(15.3f, 3.3f, 14.6f, 2.8f, 13.8f, 2.8f)
          close()
        }
      }
    }

    val Widget: ImageVector by lazy {
      linearIcon("Widget") {
        strokePath {
          roundedRect(3f, 3f, 10.2f, 10.2f, 2.6f)
          roundedRect(13.8f, 3f, 21f, 10.2f, 2.6f)
          roundedRect(3f, 13.8f, 10.2f, 21f, 2.6f)
          roundedRect(13.8f, 13.8f, 21f, 21f, 2.6f)
        }
      }
    }

    val Calendar: ImageVector by lazy {
      linearIcon("Calendar") {
        strokePath {
          roundedRect(3f, 4.5f, 21f, 21f, 3.2f)
          moveTo(3.2f, 9.5f)
          lineTo(20.8f, 9.5f)
          moveTo(8f, 2.5f)
          lineTo(8f, 5.2f)
          moveTo(16f, 2.5f)
          lineTo(16f, 5.2f)
          moveTo(8f, 14f)
          lineTo(8.5f, 14f)
          moveTo(12f, 14f)
          lineTo(12.5f, 14f)
          moveTo(16f, 14f)
          lineTo(16.5f, 14f)
        }
      }
    }

    val Search: ImageVector by lazy {
      linearIcon("Search") {
        strokePath {
          circle(11.2f, 11.2f, 7.2f)
          moveTo(16.8f, 16.8f)
          lineTo(21f, 21f)
        }
      }
    }

    val User: ImageVector by lazy {
      linearIcon("User") {
        strokePath {
          circle(12f, 7.2f, 3.7f)
          moveTo(4.5f, 19.5f)
          curveTo(4.5f, 16.2f, 7.9f, 14f, 12f, 14f)
          curveTo(16.1f, 14f, 19.5f, 16.2f, 19.5f, 19.5f)
        }
      }
    }

    val VideoLibrary: ImageVector by lazy {
      linearIcon("VideoLibrary") {
        strokePath {
          roundedRect(4.5f, 6.5f, 21f, 21f, 3.2f)
          moveTo(8.5f, 3f)
          lineTo(17.5f, 3f)
          moveTo(10.8f, 11.0f)
          lineTo(15.8f, 13.8f)
          lineTo(10.8f, 16.6f)
          close()
        }
      }
    }

    val Palette: ImageVector by lazy {
      linearIcon("Palette") {
        strokePath {
          moveTo(12f, 2.5f)
          curveTo(6.7f, 2.5f, 2.5f, 6.6f, 2.5f, 11.8f)
          curveTo(2.5f, 16.9f, 6.6f, 21.2f, 11.8f, 21.2f)
          curveTo(13.3f, 21.2f, 14.3f, 20.1f, 14.3f, 18.8f)
          curveTo(14.3f, 17.8f, 13.8f, 17.2f, 13.8f, 16.4f)
          curveTo(13.8f, 15.2f, 14.8f, 14.4f, 16.1f, 14.4f)
          lineTo(18.2f, 14.4f)
          curveTo(20.1f, 14.4f, 21.5f, 13.0f, 21.5f, 11.0f)
          curveTo(21.5f, 6.2f, 17.2f, 2.5f, 12f, 2.5f)
          close()
          moveTo(7.5f, 10.5f)
          lineTo(7.6f, 10.5f)
          moveTo(10.5f, 7.2f)
          lineTo(10.6f, 7.2f)
          moveTo(15.2f, 8.2f)
          lineTo(15.3f, 8.2f)
        }
      }
    }

    val Moon: ImageVector by lazy {
      linearIcon("Moon") {
        strokePath {
          moveTo(20.4f, 14.8f)
          arcTo(8.5f, 8.5f, 0f, true, true, 9.2f, 3.6f)
          arcTo(6.6f, 6.6f, 0f, false, false, 20.4f, 14.8f)
          close()
        }
      }
    }

    val TextSize: ImageVector by lazy {
      linearIcon("TextSize") {
        strokePath {
          moveTo(4f, 6f)
          lineTo(15f, 6f)
          moveTo(9.5f, 6f)
          lineTo(9.5f, 19f)
          moveTo(14f, 12f)
          lineTo(20.5f, 12f)
          moveTo(17.2f, 12f)
          lineTo(17.2f, 19f)
        }
      }
    }

    val Layers: ImageVector by lazy {
      linearIcon("Layers") {
        strokePath {
          moveTo(12f, 3.5f)
          lineTo(20.5f, 8f)
          lineTo(12f, 12.5f)
          lineTo(3.5f, 8f)
          close()
          moveTo(3.5f, 12f)
          lineTo(12f, 16.5f)
          lineTo(20.5f, 12f)
          moveTo(3.5f, 16f)
          lineTo(12f, 20.5f)
          lineTo(20.5f, 16f)
        }
      }
    }

    val Touch: ImageVector by lazy {
      linearIcon("Touch") {
        strokePath {
          moveTo(9.5f, 11.5f)
          lineTo(9.5f, 5.5f)
          curveTo(9.5f, 4.4f, 10.4f, 3.5f, 11.5f, 3.5f)
          curveTo(12.6f, 3.5f, 13.5f, 4.4f, 13.5f, 5.5f)
          lineTo(13.5f, 12f)
          lineTo(16.8f, 12.7f)
          curveTo(18.2f, 13.0f, 19.2f, 14.3f, 19.0f, 15.8f)
          lineTo(18.5f, 19.2f)
          curveTo(18.3f, 20.3f, 17.3f, 21f, 16.2f, 21f)
          lineTo(9.8f, 21f)
          curveTo(8.5f, 21f, 7.3f, 20.1f, 6.9f, 18.8f)
          lineTo(5.6f, 14.8f)
          curveTo(5.2f, 13.6f, 6.1f, 12.4f, 7.4f, 12.4f)
          lineTo(9.5f, 12.4f)
        }
      }
    }

    val Swipe: ImageVector by lazy {
      linearIcon("Swipe") {
        strokePath {
          moveTo(4f, 8.5f)
          lineTo(20f, 8.5f)
          moveTo(16f, 4.5f)
          lineTo(20f, 8.5f)
          lineTo(16f, 12.5f)
          moveTo(20f, 16.5f)
          lineTo(4f, 16.5f)
          moveTo(8f, 12.5f)
          lineTo(4f, 16.5f)
          lineTo(8f, 20.5f)
        }
      }
    }

    val Tuning: ImageVector by lazy {
      linearIcon("Tuning") {
        strokePath {
          moveTo(3.5f, 7f)
          lineTo(14f, 7f)
          moveTo(18.5f, 7f)
          lineTo(20.5f, 7f)
          circle(16.2f, 7f, 2.2f)
          moveTo(3.5f, 17f)
          lineTo(6.5f, 17f)
          moveTo(11f, 17f)
          lineTo(20.5f, 17f)
          circle(8.8f, 17f, 2.2f)
        }
      }
    }

    val Filter: ImageVector by lazy {
      linearIcon("Filter") {
        strokePath {
          moveTo(3.5f, 5.5f)
          lineTo(20.5f, 5.5f)
          lineTo(14.0f, 12.6f)
          lineTo(14.0f, 18.8f)
          lineTo(10.0f, 20.5f)
          lineTo(10.0f, 12.6f)
          close()
        }
      }
    }

    val Category: ImageVector by lazy {
      linearIcon("Category") {
        strokePath {
          roundedRect(3.2f, 3.2f, 10.4f, 10.4f, 2.5f)
          roundedRect(13.6f, 3.2f, 20.8f, 10.4f, 2.5f)
          roundedRect(3.2f, 13.6f, 10.4f, 20.8f, 2.5f)
          circle(17.2f, 17.2f, 3.5f)
        }
      }
    }

    val Puzzle: ImageVector by lazy {
      linearIcon("Puzzle") {
        strokePath {
          moveTo(5.5f, 7f)
          lineTo(9.5f, 7f)
          curveTo(9.5f, 5.2f, 10.8f, 4f, 12.2f, 4f)
          curveTo(13.6f, 4f, 14.8f, 5.2f, 14.8f, 7f)
          lineTo(18.5f, 7f)
          curveTo(19.6f, 7f, 20.5f, 7.9f, 20.5f, 9f)
          lineTo(20.5f, 12.3f)
          curveTo(18.7f, 12.3f, 17.5f, 13.5f, 17.5f, 14.9f)
          curveTo(17.5f, 16.3f, 18.7f, 17.5f, 20.5f, 17.5f)
          lineTo(20.5f, 19.5f)
          curveTo(20.5f, 20.3f, 19.8f, 21f, 19f, 21f)
          lineTo(5.5f, 21f)
          curveTo(4.4f, 21f, 3.5f, 20.1f, 3.5f, 19f)
          lineTo(3.5f, 9f)
          curveTo(3.5f, 7.9f, 4.4f, 7f, 5.5f, 7f)
          close()
        }
      }
    }

    val InfoCircle: ImageVector by lazy {
      linearIcon("InfoCircle") {
        strokePath {
          circle(12f, 12f, 9.2f)
          moveTo(12f, 11f)
          lineTo(12f, 16.5f)
          moveTo(12f, 8f)
          lineTo(12f, 8.1f)
        }
      }
    }

    val Eye: ImageVector by lazy {
      linearIcon("Eye") {
        strokePath {
          moveTo(2.5f, 12f)
          curveTo(5.2f, 7.2f, 8.6f, 5.5f, 12f, 5.5f)
          curveTo(15.4f, 5.5f, 18.8f, 7.2f, 21.5f, 12f)
          curveTo(18.8f, 16.8f, 15.4f, 18.5f, 12f, 18.5f)
          curveTo(8.6f, 18.5f, 5.2f, 16.8f, 2.5f, 12f)
          close()
          circle(12f, 12f, 2.8f)
        }
      }
    }

    val EyeClosed: ImageVector by lazy {
      linearIcon("EyeClosed") {
        strokePath {
          moveTo(3f, 10.5f)
          curveTo(5.6f, 14.5f, 8.7f, 16f, 12f, 16f)
          curveTo(15.3f, 16f, 18.4f, 14.5f, 21f, 10.5f)
          moveTo(5.5f, 13.8f)
          lineTo(4f, 16.2f)
          moveTo(9.5f, 15.6f)
          lineTo(9f, 18.5f)
          moveTo(14.5f, 15.6f)
          lineTo(15f, 18.5f)
          moveTo(18.5f, 13.8f)
          lineTo(20f, 16.2f)
        }
      }
    }

    val CheckCircle: ImageVector by lazy {
      linearIcon("CheckCircle") {
        strokePath {
          circle(12f, 12f, 9.2f)
          moveTo(8.4f, 12.2f)
          lineTo(10.8f, 14.6f)
          lineTo(15.8f, 9.6f)
        }
      }
    }

    val Check: ImageVector by lazy {
      linearIcon("Check") {
        strokePath(strokeWidth = 1.9f) {
          moveTo(5f, 12.6f)
          lineTo(9.6f, 17.2f)
          lineTo(19f, 7.2f)
        }
      }
    }

    val Close: ImageVector by lazy {
      linearIcon("Close") {
        strokePath(strokeWidth = 1.85f) {
          moveTo(6f, 6f)
          lineTo(18f, 18f)
          moveTo(18f, 6f)
          lineTo(6f, 18f)
        }
      }
    }

    val CloseCircle: ImageVector by lazy {
      linearIcon("CloseCircle") {
        strokePath {
          circle(12f, 12f, 9.2f)
          moveTo(9.2f, 9.2f)
          lineTo(14.8f, 14.8f)
          moveTo(14.8f, 9.2f)
          lineTo(9.2f, 14.8f)
        }
      }
    }

    val Trash: ImageVector by lazy {
      linearIcon("Trash") {
        strokePath {
          moveTo(4f, 6.5f)
          lineTo(20f, 6.5f)
          moveTo(9f, 4f)
          lineTo(15f, 4f)
          moveTo(6.2f, 6.5f)
          lineTo(7.1f, 18.5f)
          curveTo(7.2f, 19.9f, 8.3f, 21f, 9.7f, 21f)
          lineTo(14.3f, 21f)
          curveTo(15.7f, 21f, 16.8f, 19.9f, 16.9f, 18.5f)
          lineTo(17.8f, 6.5f)
          moveTo(10.2f, 10.5f)
          lineTo(10.5f, 16.5f)
          moveTo(13.8f, 10.5f)
          lineTo(13.5f, 16.5f)
        }
      }
    }

    val Add: ImageVector by lazy {
      linearIcon("Add") {
        strokePath(strokeWidth = 1.9f) {
          moveTo(12f, 5f)
          lineTo(12f, 19f)
          moveTo(5f, 12f)
          lineTo(19f, 12f)
        }
      }
    }

    val Refresh: ImageVector by lazy {
      linearIcon("Refresh") {
        strokePath {
          moveTo(20f, 12f)
          arcTo(8f, 8f, 0f, true, true, 17.6f, 6.3f)
          moveTo(18f, 3.8f)
          lineTo(18.2f, 7.2f)
          lineTo(14.8f, 7.4f)
        }
      }
    }

    val Cloud: ImageVector by lazy {
      linearIcon("Cloud") {
        strokePath {
          moveTo(7.2f, 18.5f)
          lineTo(17.2f, 18.5f)
          curveTo(19.6f, 18.5f, 21.5f, 16.6f, 21.5f, 14.2f)
          curveTo(21.5f, 12.1f, 19.9f, 10.3f, 17.8f, 10.0f)
          curveTo(17.2f, 6.9f, 14.5f, 4.8f, 11.4f, 4.8f)
          curveTo(7.9f, 4.8f, 5.2f, 7.4f, 4.9f, 10.8f)
          curveTo(3.4f, 11.4f, 2.5f, 12.9f, 2.5f, 14.6f)
          curveTo(2.5f, 16.8f, 4.3f, 18.5f, 7.2f, 18.5f)
          close()
        }
      }
    }

    val CloudCheck: ImageVector by lazy {
      linearIcon("CloudCheck") {
        strokePath {
          moveTo(7.2f, 18.5f)
          lineTo(17.2f, 18.5f)
          curveTo(19.6f, 18.5f, 21.5f, 16.6f, 21.5f, 14.2f)
          curveTo(21.5f, 12.1f, 19.9f, 10.3f, 17.8f, 10.0f)
          curveTo(17.2f, 6.9f, 14.5f, 4.8f, 11.4f, 4.8f)
          curveTo(7.9f, 4.8f, 5.2f, 7.4f, 4.9f, 10.8f)
          curveTo(3.4f, 11.4f, 2.5f, 12.9f, 2.5f, 14.6f)
          curveTo(2.5f, 16.8f, 4.3f, 18.5f, 7.2f, 18.5f)
          close()
          moveTo(9.2f, 13.0f)
          lineTo(11.2f, 14.8f)
          lineTo(15.0f, 11.0f)
        }
      }
    }

    val DangerTriangle: ImageVector by lazy {
      linearIcon("DangerTriangle") {
        strokePath {
          moveTo(10.3f, 4.4f)
          curveTo(11.1f, 3.0f, 12.9f, 3.0f, 13.7f, 4.4f)
          lineTo(20.6f, 16.8f)
          curveTo(21.4f, 18.2f, 20.4f, 20f, 18.8f, 20f)
          lineTo(5.2f, 20f)
          curveTo(3.6f, 20f, 2.6f, 18.2f, 3.4f, 16.8f)
          close()
          moveTo(12f, 9.5f)
          lineTo(12f, 13.8f)
          moveTo(12f, 16.8f)
          lineTo(12f, 16.9f)
        }
      }
    }

    val ExternalLink: ImageVector by lazy {
      linearIcon("ExternalLink") {
        strokePath {
          moveTo(11f, 4.5f)
          lineTo(7f, 4.5f)
          curveTo(5.0f, 4.5f, 3.5f, 6.0f, 3.5f, 8f)
          lineTo(3.5f, 17f)
          curveTo(3.5f, 19.0f, 5.0f, 20.5f, 7f, 20.5f)
          lineTo(16f, 20.5f)
          curveTo(18.0f, 20.5f, 19.5f, 19.0f, 19.5f, 17f)
          lineTo(19.5f, 13f)
          moveTo(14f, 4.5f)
          lineTo(19.5f, 4.5f)
          lineTo(19.5f, 10f)
          moveTo(19.2f, 4.8f)
          lineTo(12f, 12f)
        }
      }
    }

    val Pip: ImageVector by lazy {
      linearIcon("Pip") {
        strokePath {
          roundedRect(2.5f, 4.5f, 21.5f, 19.5f, 3f)
          roundedRect(12f, 12f, 19f, 17f, 1.4f)
        }
      }
    }

    val ArrowLeft: ImageVector by lazy {
      linearIcon("ArrowLeft") {
        strokePath(strokeWidth = 1.85f) {
          moveTo(19f, 12f)
          lineTo(5f, 12f)
          moveTo(10.5f, 6.5f)
          lineTo(5f, 12f)
          lineTo(10.5f, 17.5f)
        }
      }
    }

    val ChevronRight: ImageVector by lazy {
      linearIcon("ChevronRight") {
        strokePath {
          moveTo(9f, 6f)
          lineTo(15f, 12f)
          lineTo(9f, 18f)
        }
      }
    }

    val ChevronUp: ImageVector by lazy {
      linearIcon("ChevronUp") {
        strokePath {
          moveTo(6f, 15f)
          lineTo(12f, 9f)
          lineTo(18f, 15f)
        }
      }
    }

    val ChevronDown: ImageVector by lazy {
      linearIcon("ChevronDown") {
        strokePath {
          moveTo(6f, 9f)
          lineTo(12f, 15f)
          lineTo(18f, 9f)
        }
      }
    }

    val Hamburger: ImageVector by lazy {
      linearIcon("Hamburger") {
        strokePath(strokeWidth = 1.8f) {
          moveTo(5f, 8.5f)
          lineTo(19f, 8.5f)
          moveTo(5f, 15.5f)
          lineTo(19f, 15.5f)
        }
      }
    }

    val Play: ImageVector by lazy {
      linearIcon("Play") {
        strokePath {
          moveTo(7.2f, 5.2f)
          curveTo(7.2f, 4.1f, 8.4f, 3.4f, 9.4f, 4.0f)
          lineTo(18.6f, 10.6f)
          curveTo(19.5f, 11.2f, 19.5f, 12.8f, 18.6f, 13.4f)
          lineTo(9.4f, 20.0f)
          curveTo(8.4f, 20.6f, 7.2f, 19.9f, 7.2f, 18.8f)
          close()
        }
      }
    }

    val Pause: ImageVector by lazy {
      linearIcon("Pause") {
        strokePath {
          roundedRect(5.5f, 5f, 9.8f, 19f, 1.6f)
          roundedRect(14.2f, 5f, 18.5f, 19f, 1.6f)
        }
      }
    }

    val SkipNext: ImageVector by lazy {
      linearIcon("SkipNext") {
        strokePath {
          moveTo(5.5f, 6.2f)
          lineTo(14.2f, 12f)
          lineTo(5.5f, 17.8f)
          close()
          moveTo(18.2f, 5.8f)
          lineTo(18.2f, 18.2f)
        }
      }
    }

    val SkipPrevious: ImageVector by lazy {
      linearIcon("SkipPrevious") {
        strokePath {
          moveTo(18.5f, 6.2f)
          lineTo(9.8f, 12f)
          lineTo(18.5f, 17.8f)
          close()
          moveTo(5.8f, 5.8f)
          lineTo(5.8f, 18.2f)
        }
      }
    }

    val Rewind: ImageVector by lazy {
      linearIcon("Rewind") {
        strokePath {
          moveTo(11.5f, 7.0f)
          lineTo(4.0f, 12.0f)
          lineTo(11.5f, 17.0f)
          close()
          moveTo(19.8f, 7.0f)
          lineTo(12.3f, 12.0f)
          lineTo(19.8f, 17.0f)
          close()
        }
      }
    }

    val FastForward: ImageVector by lazy {
      linearIcon("FastForward") {
        strokePath {
          moveTo(4.0f, 8.2f)
          curveTo(4.0f, 7.1f, 5.2f, 6.5f, 6.1f, 7.1f)
          lineTo(10.8f, 10.9f)
          curveTo(11.5f, 11.4f, 11.5f, 12.6f, 10.8f, 13.1f)
          lineTo(6.1f, 16.9f)
          curveTo(5.2f, 17.5f, 4.0f, 16.9f, 4.0f, 15.8f)
          close()
          moveTo(12.2f, 8.2f)
          curveTo(12.2f, 7.1f, 13.4f, 6.5f, 14.3f, 7.1f)
          lineTo(19.0f, 10.9f)
          curveTo(19.7f, 11.4f, 19.7f, 12.6f, 19.0f, 13.1f)
          lineTo(14.3f, 16.9f)
          curveTo(13.4f, 17.5f, 12.2f, 16.9f, 12.2f, 15.8f)
          close()
        }
      }
    }

    val Maximize: ImageVector by lazy {
      linearIcon("Maximize") {
        strokePath {
          moveTo(4f, 9f)
          lineTo(4f, 6.5f)
          curveTo(4f, 5.1f, 5.1f, 4f, 6.5f, 4f)
          lineTo(9f, 4f)
          moveTo(15f, 4f)
          lineTo(17.5f, 4f)
          curveTo(18.9f, 4f, 20f, 5.1f, 20f, 6.5f)
          lineTo(20f, 9f)
          moveTo(20f, 15f)
          lineTo(20f, 17.5f)
          curveTo(20f, 18.9f, 18.9f, 20f, 17.5f, 20f)
          lineTo(15f, 20f)
          moveTo(9f, 20f)
          lineTo(6.5f, 20f)
          curveTo(5.1f, 20f, 4f, 18.9f, 4f, 17.5f)
          lineTo(4f, 15f)
        }
      }
    }

    val Minimize: ImageVector by lazy {
      linearIcon("Minimize") {
        strokePath {
          moveTo(9f, 4f)
          lineTo(9f, 6.8f)
          curveTo(9f, 8.0f, 8.0f, 9f, 6.8f, 9f)
          lineTo(4f, 9f)
          moveTo(15f, 4f)
          lineTo(15f, 6.8f)
          curveTo(15f, 8.0f, 16.0f, 9f, 17.2f, 9f)
          lineTo(20f, 9f)
          moveTo(4f, 15f)
          lineTo(6.8f, 15f)
          curveTo(8.0f, 15f, 9f, 16.0f, 9f, 17.2f)
          lineTo(9f, 20f)
          moveTo(20f, 15f)
          lineTo(17.2f, 15f)
          curveTo(16.0f, 15f, 15f, 16.0f, 15f, 17.2f)
          lineTo(15f, 20f)
        }
      }
    }

    val AspectRatio: ImageVector by lazy {
      linearIcon("AspectRatio") {
        strokePath {
          roundedRect(2.5f, 4.5f, 21.5f, 19.5f, 3.6f)
          moveTo(6.5f, 10.5f)
          lineTo(6.5f, 9.2f)
          curveTo(6.5f, 8.5f, 7.0f, 8f, 7.7f, 8f)
          lineTo(9f, 8f)
          moveTo(17.5f, 13.5f)
          lineTo(17.5f, 14.8f)
          curveTo(17.5f, 15.5f, 17.0f, 16f, 16.3f, 16f)
          lineTo(15f, 16f)
        }
      }
    }

    val AspectFit: ImageVector by lazy {
      linearIcon("AspectFit") {
        strokePath {
          roundedRect(2.5f, 4.8f, 21.5f, 19.2f, 3.6f)
          roundedRect(6.2f, 8.4f, 17.8f, 15.6f, 2.0f)
        }
      }
    }

    val AspectStretch: ImageVector by lazy {
      linearIcon("AspectStretch") {
        strokePath {
          roundedRect(2.5f, 5.2f, 21.5f, 18.8f, 3.6f)
          moveTo(9.2f, 9.8f)
          lineTo(6.8f, 12f)
          lineTo(9.2f, 14.2f)
          moveTo(14.8f, 9.8f)
          lineTo(17.2f, 12f)
          lineTo(14.8f, 14.2f)
          moveTo(7.4f, 12f)
          lineTo(16.6f, 12f)
        }
      }
    }

    val AspectWide: ImageVector by lazy {
      linearIcon("AspectWide") {
        strokePath {
          roundedRect(2.0f, 7.0f, 22.0f, 17.0f, 3.8f)
          moveTo(6.2f, 12f)
          lineTo(9.2f, 12f)
          moveTo(14.8f, 12f)
          lineTo(17.8f, 12f)
        }
      }
    }

    val AspectZoom: ImageVector by lazy {
      linearIcon("AspectZoom") {
        strokePath {
          roundedRect(2.5f, 4.8f, 21.5f, 19.2f, 3.6f)
          moveTo(9.4f, 8.6f)
          lineTo(7.6f, 8.6f)
          curveTo(6.8f, 8.6f, 6.2f, 9.2f, 6.2f, 10.0f)
          lineTo(6.2f, 11.4f)
          moveTo(14.6f, 8.6f)
          lineTo(16.4f, 8.6f)
          curveTo(17.2f, 8.6f, 17.8f, 9.2f, 17.8f, 10.0f)
          lineTo(17.8f, 11.4f)
          moveTo(9.4f, 15.4f)
          lineTo(7.6f, 15.4f)
          curveTo(6.8f, 15.4f, 6.2f, 14.8f, 6.2f, 14.0f)
          lineTo(6.2f, 12.6f)
          moveTo(14.6f, 15.4f)
          lineTo(16.4f, 15.4f)
          curveTo(17.2f, 15.4f, 17.8f, 14.8f, 17.8f, 14.0f)
          lineTo(17.8f, 12.6f)
        }
      }
    }

    val ClosedCaptions: ImageVector by lazy {
      linearIcon("ClosedCaptions") {
        strokePath {
          roundedRect(2.5f, 4.8f, 21.5f, 19.2f, 3.8f)
          // Left rounded C
          moveTo(10.8f, 10.2f)
          curveTo(10.3f, 9.4f, 9.5f, 9.0f, 8.6f, 9.0f)
          curveTo(7.0f, 9.0f, 6.0f, 10.3f, 6.0f, 12.0f)
          curveTo(6.0f, 13.7f, 7.0f, 15.0f, 8.6f, 15.0f)
          curveTo(9.5f, 15.0f, 10.3f, 14.6f, 10.8f, 13.8f)
          // Right rounded C
          moveTo(18.0f, 10.2f)
          curveTo(17.5f, 9.4f, 16.7f, 9.0f, 15.8f, 9.0f)
          curveTo(14.2f, 9.0f, 13.2f, 10.3f, 13.2f, 12.0f)
          curveTo(13.2f, 13.7f, 14.2f, 15.0f, 15.8f, 15.0f)
          curveTo(16.7f, 15.0f, 17.5f, 14.6f, 18.0f, 13.8f)
        }
      }
    }

    val Audio: ImageVector by lazy {
      linearIcon("Audio") {
        strokePath {
          circle(8f, 17.2f, 2.8f)
          circle(17.5f, 15.2f, 2.5f)
          moveTo(10.8f, 17.2f)
          lineTo(10.8f, 6.5f)
          lineTo(20f, 4.5f)
          lineTo(20f, 15.2f)
        }
      }
    }

    val VolumeHigh: ImageVector by lazy {
      linearIcon("VolumeHigh") {
        strokePath {
          moveTo(4f, 9.5f)
          lineTo(7.8f, 9.5f)
          lineTo(12.5f, 5.5f)
          lineTo(12.5f, 18.5f)
          lineTo(7.8f, 14.5f)
          lineTo(4f, 14.5f)
          close()
          moveTo(15.8f, 9.0f)
          arcTo(4.2f, 4.2f, 0f, false, true, 15.8f, 15.0f)
          moveTo(18.5f, 6.8f)
          arcTo(7.5f, 7.5f, 0f, false, true, 18.5f, 17.2f)
        }
      }
    }

    val VolumeCross: ImageVector by lazy {
      linearIcon("VolumeCross") {
        strokePath {
          moveTo(4f, 9.5f)
          lineTo(7.8f, 9.5f)
          lineTo(12.5f, 5.5f)
          lineTo(12.5f, 18.5f)
          lineTo(7.8f, 14.5f)
          lineTo(4f, 14.5f)
          close()
          moveTo(16f, 9.5f)
          lineTo(20.5f, 14.5f)
          moveTo(20.5f, 9.5f)
          lineTo(16f, 14.5f)
        }
      }
    }

    val Sun: ImageVector by lazy {
      linearIcon("Sun") {
        strokePath {
          circle(12f, 12f, 4.2f)
          moveTo(12f, 2.5f)
          lineTo(12f, 4.5f)
          moveTo(12f, 19.5f)
          lineTo(12f, 21.5f)
          moveTo(2.5f, 12f)
          lineTo(4.5f, 12f)
          moveTo(19.5f, 12f)
          lineTo(21.5f, 12f)
          moveTo(5.3f, 5.3f)
          lineTo(6.7f, 6.7f)
          moveTo(17.3f, 17.3f)
          lineTo(18.7f, 18.7f)
          moveTo(18.7f, 5.3f)
          lineTo(17.3f, 6.7f)
          moveTo(6.7f, 17.3f)
          lineTo(5.3f, 18.7f)
        }
      }
    }

    val Star: ImageVector by lazy {
      linearIcon("Star") {
        strokePath {
          moveTo(12f, 3.2f)
          lineTo(14.6f, 8.6f)
          lineTo(20.5f, 9.4f)
          lineTo(16.2f, 13.6f)
          lineTo(17.2f, 19.5f)
          lineTo(12f, 16.7f)
          lineTo(6.8f, 19.5f)
          lineTo(7.8f, 13.6f)
          lineTo(3.5f, 9.4f)
          lineTo(9.4f, 8.6f)
          close()
        }
      }
    }

    val HdBadge: ImageVector by lazy {
      linearIcon("HdBadge") {
        strokePath {
          roundedRect(2.5f, 5f, 21.5f, 19f, 3f)
          moveTo(6.5f, 9f)
          lineTo(6.5f, 15f)
          moveTo(10.5f, 9f)
          lineTo(10.5f, 15f)
          moveTo(6.5f, 12f)
          lineTo(10.5f, 12f)
          moveTo(13.8f, 9f)
          lineTo(13.8f, 15f)
          lineTo(15.6f, 15f)
          curveTo(17.2f, 15f, 18.2f, 13.8f, 18.2f, 12f)
          curveTo(18.2f, 10.2f, 17.2f, 9f, 15.6f, 9f)
          close()
        }
      }
    }

    val Dialpad: ImageVector by lazy {
      linearIcon("Dialpad") {
        fillPath {
          val cols = listOf(6.5f, 12f, 17.5f)
          val rows = listOf(5.5f, 11f, 16.5f)
          for (y in rows) {
            for (x in cols) {
              circle(x, y, 1.55f)
            }
          }
          circle(12f, 21f, 1.55f)
        }
      }
    }

    val MenuDots: ImageVector by lazy {
      linearIcon("MenuDots") {
        fillPath {
          circle(12f, 5.8f, 1.65f)
          circle(12f, 12f, 1.65f)
          circle(12f, 18.2f, 1.65f)
        }
      }
    }

    val Share: ImageVector by lazy {
      linearIcon("Share") {
        strokePath {
          circle(17.5f, 5.8f, 2.4f)
          circle(6.2f, 12f, 2.4f)
          circle(17.5f, 18.2f, 2.4f)
          moveTo(8.3f, 10.9f)
          lineTo(15.3f, 6.9f)
          moveTo(8.3f, 13.1f)
          lineTo(15.3f, 17.1f)
        }
      }
    }

    val History: ImageVector by lazy {
      linearIcon("History") {
        strokePath {
          moveTo(4f, 12f)
          arcTo(8f, 8f, 0f, true, false, 6.8f, 6.0f)
          moveTo(4.2f, 4.2f)
          lineTo(4.0f, 7.8f)
          lineTo(7.6f, 7.8f)
          moveTo(12f, 8f)
          lineTo(12f, 12.2f)
          lineTo(15f, 14f)
        }
      }
    }

    val Backspace: ImageVector by lazy {
      linearIcon("Backspace") {
        strokePath {
          moveTo(9f, 6f)
          lineTo(19f, 6f)
          curveTo(20.1f, 6f, 21f, 6.9f, 21f, 8f)
          lineTo(21f, 16f)
          curveTo(21f, 17.1f, 20.1f, 18f, 19f, 18f)
          lineTo(9f, 18f)
          lineTo(3.5f, 12f)
          close()
          moveTo(12f, 10f)
          lineTo(16f, 14f)
          moveTo(16f, 10f)
          lineTo(12f, 14f)
        }
      }
    }

    val KeyReturn: ImageVector by lazy {
      linearIcon("KeyReturn") {
        strokePath {
          moveTo(19f, 5.5f)
          lineTo(19f, 13f)
          lineTo(5.5f, 13f)
          moveTo(9.5f, 9f)
          lineTo(5.5f, 13f)
          lineTo(9.5f, 17f)
        }
      }
    }

    val PlayCircle: ImageVector by lazy {
      linearIcon("PlayCircle") {
        strokePath {
          circle(12f, 12f, 9.2f)
          moveTo(10f, 8.8f)
          lineTo(15.6f, 12f)
          lineTo(10f, 15.2f)
          close()
        }
      }
    }

    val PauseCircle: ImageVector by lazy {
      linearIcon("PauseCircle") {
        strokePath {
          circle(12f, 12f, 9.2f)
          moveTo(9.8f, 9f)
          lineTo(9.8f, 15f)
          moveTo(14.2f, 9f)
          lineTo(14.2f, 15f)
        }
      }
    }

    val ClockCircle: ImageVector by lazy {
      linearIcon("ClockCircle") {
        strokePath {
          circle(12f, 12f, 9.2f)
          moveTo(12f, 7.8f)
          lineTo(12f, 12.2f)
          lineTo(15f, 14f)
        }
      }
    }

    val ViewAgenda: ImageVector by lazy {
      linearIcon("ViewAgenda") {
        strokePath {
          roundedRect(3.5f, 4f, 20.5f, 10.5f, 2.5f)
          roundedRect(3.5f, 13.5f, 20.5f, 20f, 2.5f)
        }
      }
    }

    val ViewCarousel: ImageVector by lazy {
      linearIcon("ViewCarousel") {
        strokePath {
          roundedRect(7f, 4f, 17f, 20f, 2.5f)
          moveTo(3f, 6.5f)
          lineTo(3f, 17.5f)
          moveTo(21f, 6.5f)
          lineTo(21f, 17.5f)
        }
      }
    }

    val ListNumbered: ImageVector by lazy {
      linearIcon("ListNumbered") {
        strokePath {
          moveTo(10f, 7f)
          lineTo(20f, 7f)
          moveTo(10f, 12f)
          lineTo(20f, 12f)
          moveTo(10f, 17f)
          lineTo(20f, 17f)
          moveTo(4.5f, 6.2f)
          lineTo(5.8f, 5f)
          lineTo(5.8f, 9f)
          moveTo(4.2f, 15.5f)
          lineTo(6.5f, 15.5f)
          lineTo(4.2f, 18.5f)
          lineTo(6.5f, 18.5f)
        }
      }
    }

    val Replay: ImageVector by lazy {
      linearIcon("Replay") {
        strokePath {
          moveTo(12f, 6f)
          arcTo(7f, 7f, 0f, true, true, 5.2f, 14f)
          moveTo(12f, 3.4f)
          lineTo(9.0f, 6.2f)
          lineTo(12f, 9.0f)
        }
      }
    }

    val Database: ImageVector by lazy {
      linearIcon("Database") {
        strokePath {
          moveTo(4.5f, 6.2f)
          arcTo(7.5f, 2.7f, 0f, true, false, 19.5f, 6.2f)
          arcTo(7.5f, 2.7f, 0f, true, false, 4.5f, 6.2f)
          moveTo(4.5f, 6.2f)
          lineTo(4.5f, 17.8f)
          arcTo(7.5f, 2.7f, 0f, false, false, 19.5f, 17.8f)
          lineTo(19.5f, 6.2f)
          moveTo(4.5f, 12.0f)
          arcTo(7.5f, 2.7f, 0f, false, false, 19.5f, 12.0f)
        }
      }
    }

    val Key: ImageVector by lazy {
      linearIcon("Key") {
        strokePath {
          circle(7.6f, 12.0f, 3.8f)
          moveTo(11.4f, 12.0f)
          lineTo(20.5f, 12.0f)
          moveTo(17.0f, 12.0f)
          lineTo(17.0f, 15.2f)
          moveTo(20.5f, 12.0f)
          lineTo(20.5f, 14.8f)
        }
      }
    }
  }

  object Bold {
    val Home: ImageVector by lazy {
      boldIcon("Home") {
        fillPath(evenOdd = true) {
          moveTo(2.8f, 10.6f)
          curveTo(2.8f, 9.1f, 3.5f, 7.8f, 4.7f, 6.9f)
          lineTo(10.0f, 3.1f)
          curveTo(11.2f, 2.2f, 12.8f, 2.2f, 14.0f, 3.1f)
          lineTo(19.3f, 6.9f)
          curveTo(20.5f, 7.8f, 21.2f, 9.1f, 21.2f, 10.6f)
          lineTo(21.2f, 17.5f)
          curveTo(21.2f, 19.9f, 19.3f, 21.8f, 17.0f, 21.8f)
          lineTo(7.0f, 21.8f)
          curveTo(4.7f, 21.8f, 2.8f, 19.9f, 2.8f, 17.5f)
          close()
          roundedRect(9.2f, 15.6f, 14.8f, 17.4f, 0.9f)
        }
      }
    }

    val Sensors: ImageVector by lazy {
      boldIcon("Sensors") {
        fillPath {
          circle(12f, 12f, 2.6f)
          moveTo(8.3f, 7.2f)
          lineTo(6.9f, 8.6f)
          arcTo(5.0f, 5.0f, 0f, false, false, 6.9f, 15.4f)
          lineTo(8.3f, 16.8f)
          arcTo(7.0f, 7.0f, 0f, false, true, 8.3f, 7.2f)
          close()
          moveTo(15.7f, 7.2f)
          arcTo(7.0f, 7.0f, 0f, false, true, 15.7f, 16.8f)
          lineTo(17.1f, 15.4f)
          arcTo(5.0f, 5.0f, 0f, false, false, 17.1f, 8.6f)
          close()
          moveTo(5.4f, 4.4f)
          lineTo(4.0f, 5.8f)
          arcTo(9.0f, 9.0f, 0f, false, false, 4.0f, 18.2f)
          lineTo(5.4f, 19.6f)
          arcTo(11.0f, 11.0f, 0f, false, true, 5.4f, 4.4f)
          close()
          moveTo(18.6f, 4.4f)
          arcTo(11.0f, 11.0f, 0f, false, true, 18.6f, 19.6f)
          lineTo(20.0f, 18.2f)
          arcTo(9.0f, 9.0f, 0f, false, false, 20.0f, 5.8f)
          close()
        }
      }
    }

    val Tv: ImageVector by lazy {
      boldIcon("Tv") {
        strokePath(strokeWidth = 1.8f) {
          moveTo(8.2f, 3.0f)
          lineTo(12.0f, 6.4f)
          lineTo(15.8f, 3.0f)
        }
        fillPath(evenOdd = true) {
          roundedRect(2.2f, 6.2f, 21.8f, 20.8f, 3.4f)
          roundedRect(5.0f, 9.2f, 19.0f, 17.8f, 1.8f)
        }
      }
    }

    val ClapperboardPlay: ImageVector by lazy {
      boldIcon("ClapperboardPlay") {
        fillPath(evenOdd = true) {
          roundedRect(2.5f, 3.5f, 21.5f, 20.5f, 3.5f)
          roundedRect(4.5f, 7.6f, 19.5f, 9.2f, 0.8f)
          moveTo(10.0f, 11.8f)
          lineTo(15.6f, 14.8f)
          lineTo(10.0f, 17.8f)
          close()
        }
      }
    }

    val ClapperboardOpen: ImageVector by lazy {
      boldIcon("ClapperboardOpen") {
        // Raised open clapper arm with diagonal cutouts
        fillPath(evenOdd = true) {
          moveTo(2.9f, 9.6f)
          lineTo(2.5f, 7.4f)
          curveTo(2.3f, 6.2f, 3.1f, 5.1f, 4.3f, 4.9f)
          lineTo(18.7f, 2.3f)
          curveTo(19.9f, 2.1f, 21.0f, 2.9f, 21.2f, 4.1f)
          lineTo(21.5f, 6.1f)
          close()
          // Stripe cutouts
          moveTo(6.8f, 5.0f)
          lineTo(8.3f, 4.7f)
          lineTo(10.0f, 7.8f)
          lineTo(8.5f, 8.1f)
          close()
          moveTo(11.6f, 4.1f)
          lineTo(13.1f, 3.8f)
          lineTo(14.8f, 6.9f)
          lineTo(13.3f, 7.2f)
          close()
          moveTo(16.4f, 3.2f)
          lineTo(17.9f, 2.9f)
          lineTo(19.6f, 6.0f)
          lineTo(18.1f, 6.3f)
          close()
        }
        // Solid lower slate body
        fillPath(evenOdd = true) {
          moveTo(2.8f, 10.6f)
          lineTo(21.2f, 10.6f)
          lineTo(21.2f, 17.6f)
          curveTo(21.2f, 19.9f, 19.4f, 21.5f, 17.2f, 21.5f)
          lineTo(6.8f, 21.5f)
          curveTo(4.6f, 21.5f, 2.8f, 19.9f, 2.8f, 17.6f)
          close()
          moveTo(10.1f, 13.4f)
          lineTo(15.2f, 16.0f)
          lineTo(10.1f, 18.6f)
          close()
        }
      }
    }

    val Bookmark: ImageVector by lazy {
      boldIcon("Bookmark") {
        fillPath {
          moveTo(5.2f, 6f)
          curveTo(5.2f, 3.9f, 6.9f, 2.2f, 9f, 2.2f)
          lineTo(15f, 2.2f)
          curveTo(17.1f, 2.2f, 18.8f, 3.9f, 18.8f, 6f)
          lineTo(18.8f, 20.2f)
          curveTo(18.8f, 21.3f, 17.6f, 22.0f, 16.6f, 21.3f)
          lineTo(12f, 18.0f)
          lineTo(7.4f, 21.3f)
          curveTo(6.4f, 22.0f, 5.2f, 21.3f, 5.2f, 20.2f)
          close()
        }
      }
    }

    val Download: ImageVector by lazy {
      boldIcon("Download") {
        fillPath(evenOdd = true) {
          roundedRect(3.2f, 14.5f, 20.8f, 21.2f, 3.2f)
          moveTo(11.1f, 3.2f)
          lineTo(12.9f, 3.2f)
          lineTo(12.9f, 12.6f)
          lineTo(15.4f, 10.1f)
          lineTo(16.7f, 11.4f)
          lineTo(12.0f, 16.1f)
          lineTo(7.3f, 11.4f)
          lineTo(8.6f, 10.1f)
          lineTo(11.1f, 12.6f)
          close()
        }
      }
    }

    val Settings: ImageVector by lazy {
      boldIcon("Settings") {
        fillPath(evenOdd = true) {
          moveTo(13.8f, 2.6f)
          lineTo(10.2f, 2.6f)
          curveTo(9.3f, 2.6f, 8.5f, 3.2f, 8.2f, 4.0f)
          lineTo(7.9f, 4.8f)
          curveTo(7.6f, 5.3f, 7.1f, 5.5f, 6.5f, 5.4f)
          lineTo(5.6f, 5.2f)
          curveTo(4.8f, 5.0f, 3.9f, 5.4f, 3.5f, 6.1f)
          lineTo(2.1f, 8.6f)
          curveTo(1.7f, 9.3f, 1.8f, 10.2f, 2.4f, 10.8f)
          lineTo(3.0f, 11.4f)
          curveTo(3.4f, 11.8f, 3.4f, 12.2f, 3.0f, 12.6f)
          lineTo(2.4f, 13.2f)
          curveTo(1.8f, 13.8f, 1.7f, 14.7f, 2.1f, 15.4f)
          lineTo(3.5f, 17.9f)
          curveTo(3.9f, 18.6f, 4.8f, 19.0f, 5.6f, 18.8f)
          lineTo(6.5f, 18.6f)
          curveTo(7.1f, 18.5f, 7.6f, 18.7f, 7.9f, 19.2f)
          lineTo(8.2f, 20.0f)
          curveTo(8.5f, 20.8f, 9.3f, 21.4f, 10.2f, 21.4f)
          lineTo(13.8f, 21.4f)
          curveTo(14.7f, 21.4f, 15.5f, 20.8f, 15.8f, 20.0f)
          lineTo(16.1f, 19.2f)
          curveTo(16.4f, 18.7f, 16.9f, 18.5f, 17.5f, 18.6f)
          lineTo(18.4f, 18.8f)
          curveTo(19.2f, 19.0f, 20.1f, 18.6f, 20.5f, 17.9f)
          lineTo(21.9f, 15.4f)
          curveTo(22.3f, 14.7f, 22.2f, 13.8f, 21.6f, 13.2f)
          lineTo(21.0f, 12.6f)
          curveTo(20.6f, 12.2f, 20.6f, 11.8f, 21.0f, 11.4f)
          lineTo(21.6f, 10.8f)
          curveTo(22.2f, 10.2f, 22.3f, 9.3f, 21.9f, 8.6f)
          lineTo(20.5f, 6.1f)
          curveTo(20.1f, 5.4f, 19.2f, 5.0f, 18.4f, 5.2f)
          lineTo(17.5f, 5.4f)
          curveTo(16.9f, 5.5f, 16.4f, 5.3f, 16.1f, 4.8f)
          lineTo(15.8f, 4.0f)
          curveTo(15.5f, 3.2f, 14.7f, 2.6f, 13.8f, 2.6f)
          close()
          circle(12f, 12f, 3.2f)
        }
      }
    }

    val Widget: ImageVector by lazy {
      boldIcon("Widget") {
        fillPath {
          roundedRect(2.8f, 2.8f, 10.6f, 10.6f, 2.8f)
          roundedRect(13.4f, 2.8f, 21.2f, 10.6f, 2.8f)
          roundedRect(2.8f, 13.4f, 10.6f, 21.2f, 2.8f)
          roundedRect(13.4f, 13.4f, 21.2f, 21.2f, 2.8f)
        }
      }
    }

    val Calendar: ImageVector by lazy {
      boldIcon("Calendar") {
        fillPath(evenOdd = true) {
          roundedRect(2.8f, 4.5f, 21.2f, 21.2f, 3.4f)
          roundedRect(5f, 9.2f, 19f, 10.8f, 0.8f)
          circle(8f, 14.8f, 1.1f)
          circle(12f, 14.8f, 1.1f)
          circle(16f, 14.8f, 1.1f)
        }
      }
    }

    val Search: ImageVector by lazy {
      boldIcon("Search") {
        fillPath(evenOdd = true) {
          circle(11.0f, 11.0f, 7.6f)
          circle(11.0f, 11.0f, 4.8f)
          moveTo(16.2f, 17.6f)
          lineTo(17.6f, 16.2f)
          lineTo(21.6f, 20.2f)
          lineTo(20.2f, 21.6f)
          close()
        }
      }
    }

    val Eye: ImageVector by lazy {
      boldIcon("Eye") {
        fillPath(evenOdd = true) {
          moveTo(2.2f, 12f)
          curveTo(5.0f, 6.8f, 8.5f, 5.2f, 12f, 5.2f)
          curveTo(15.5f, 5.2f, 19.0f, 6.8f, 21.8f, 12f)
          curveTo(19.0f, 17.2f, 15.5f, 18.8f, 12f, 18.8f)
          curveTo(8.5f, 18.8f, 5.0f, 17.2f, 2.2f, 12f)
          close()
          circle(12f, 12f, 3.0f)
        }
      }
    }

    val CheckCircle: ImageVector by lazy {
      boldIcon("CheckCircle") {
        fillPath(evenOdd = true) {
          circle(12f, 12f, 9.6f)
          moveTo(8.2f, 12.2f)
          lineTo(10.8f, 14.8f)
          lineTo(16.2f, 9.4f)
          lineTo(15.0f, 8.2f)
          lineTo(10.8f, 12.4f)
          lineTo(9.4f, 11.0f)
          close()
        }
      }
    }

    val Play: ImageVector by lazy {
      boldIcon("Play") {
        fillPath {
          moveTo(6.8f, 5.0f)
          curveTo(6.8f, 3.7f, 8.2f, 2.9f, 9.3f, 3.6f)
          lineTo(19.2f, 10.6f)
          curveTo(20.2f, 11.3f, 20.2f, 12.7f, 19.2f, 13.4f)
          lineTo(9.3f, 20.4f)
          curveTo(8.2f, 21.1f, 6.8f, 20.3f, 6.8f, 19.0f)
          close()
        }
      }
    }

    val Pause: ImageVector by lazy {
      boldIcon("Pause") {
        fillPath {
          roundedRect(5.2f, 4.8f, 10.0f, 19.2f, 1.8f)
          roundedRect(14.0f, 4.8f, 18.8f, 19.2f, 1.8f)
        }
      }
    }

    val SkipNext: ImageVector by lazy {
      boldIcon("SkipNext") {
        fillPath {
          moveTo(5.0f, 5.8f)
          lineTo(14.6f, 12f)
          lineTo(5.0f, 18.2f)
          close()
          roundedRect(16.8f, 5.4f, 19.2f, 18.6f, 1.2f)
        }
      }
    }

    val SkipPrevious: ImageVector by lazy {
      boldIcon("SkipPrevious") {
        fillPath {
          moveTo(19.0f, 5.8f)
          lineTo(9.4f, 12f)
          lineTo(19.0f, 18.2f)
          close()
          roundedRect(4.8f, 5.4f, 7.2f, 18.6f, 1.2f)
        }
      }
    }

    val Rewind: ImageVector by lazy {
      boldIcon("Rewind") {
        fillPath {
          moveTo(11.6f, 6.5f)
          lineTo(3.5f, 12.0f)
          lineTo(11.6f, 17.5f)
          close()
          moveTo(20.2f, 6.5f)
          lineTo(12.1f, 12.0f)
          lineTo(20.2f, 17.5f)
          close()
        }
      }
    }

    val FastForward: ImageVector by lazy {
      boldIcon("FastForward") {
        fillPath {
          moveTo(3.8f, 6.5f)
          lineTo(11.9f, 12.0f)
          lineTo(3.8f, 17.5f)
          close()
          moveTo(12.4f, 6.5f)
          lineTo(20.5f, 12.0f)
          lineTo(12.4f, 17.5f)
          close()
        }
      }
    }

    val Star: ImageVector by lazy {
      boldIcon("Star") {
        fillPath {
          moveTo(12f, 2.8f)
          lineTo(14.8f, 8.5f)
          lineTo(21.0f, 9.4f)
          lineTo(16.5f, 13.8f)
          lineTo(17.6f, 20.0f)
          lineTo(12f, 17.0f)
          lineTo(6.4f, 20.0f)
          lineTo(7.5f, 13.8f)
          lineTo(3.0f, 9.4f)
          lineTo(9.2f, 8.5f)
          close()
        }
      }
    }
  }
}
