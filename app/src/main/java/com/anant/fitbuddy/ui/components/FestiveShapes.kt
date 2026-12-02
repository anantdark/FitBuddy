package com.anant.fitbuddy.ui.components

import android.graphics.Matrix
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.Morph
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.circle
import androidx.graphics.shapes.rectangle
import androidx.graphics.shapes.star
import androidx.graphics.shapes.toPath
import androidx.graphics.shapes.transformed

/**
 * Christmas silhouettes for Expressive shape morphing. Every polygon is rotated point-up and
 * normalized into the unit square so [PolygonShape] / [MorphShape] scale it to any size.
 */
object FestivePolygons {
    val Square: RoundedPolygon = RoundedPolygon.rectangle().normalized()

    val Star: RoundedPolygon = RoundedPolygon.star(
        numVerticesPerRadius = 5,
        radius = 1f,
        innerRadius = 0.46f,
        rounding = CornerRounding(0.10f),
        innerRounding = CornerRounding(0.04f),
    ).pointUp()

    val Snowflake: RoundedPolygon = RoundedPolygon.star(
        numVerticesPerRadius = 6,
        radius = 1f,
        innerRadius = 0.42f,
        rounding = CornerRounding(0.08f),
    ).pointUp()

    val Ornament: RoundedPolygon = RoundedPolygon.circle(numVertices = 10).normalized()

    val Tree: RoundedPolygon = RoundedPolygon(
        numVertices = 3,
        rounding = CornerRounding(0.16f),
    ).pointUp()

    /** Loader cycle: star → snowflake → ornament → tree → star. */
    val Cycle: List<RoundedPolygon> = listOf(Star, Snowflake, Ornament, Tree)

    private fun RoundedPolygon.pointUp(): RoundedPolygon =
        transformed(Matrix().apply { setRotate(-90f) }).normalized()
}

private fun Path.fitTo(size: Size): Path = apply {
    transform(androidx.compose.ui.graphics.Matrix().apply { scale(size.width, size.height) })
}

/** Static [RoundedPolygon] as a Compose [Shape]. */
class PolygonShape(private val polygon: RoundedPolygon) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(polygon.toPath().asComposePath().fitTo(size))
}

/** [Morph] frozen at [progress] (0 = start, 1 = end) as a Compose [Shape]. */
class MorphShape(private val morph: Morph, private val progress: Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(
            morph.toPath(progress.coerceIn(0f, 1f), android.graphics.Path()).asComposePath().fitTo(size)
        )
}

/** Unit-square path for Canvas drawing; scale with `withTransform` instead of rebuilding. */
fun RoundedPolygon.unitPath(): Path = toPath().asComposePath()
