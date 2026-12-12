package com.dynobyte.mindscroll.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object MindScrollSpacing {
    val xxs = 4.dp
    val lip = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val xxl = 32.dp
    val section = 40.dp
    val chartCompactHeight = 148.dp
    val chartExpandedHeight = 236.dp
}

object MindScrollRadii {
    val sm = 6.dp
    val default = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val xxl = 32.dp
    val pill = 9999.dp
}

val MindScrollShapes = Shapes(
    extraSmall = RoundedCornerShape(MindScrollRadii.sm),
    small = RoundedCornerShape(MindScrollRadii.default),
    medium = RoundedCornerShape(MindScrollRadii.md),
    large = RoundedCornerShape(MindScrollRadii.xl),
    extraLarge = RoundedCornerShape(MindScrollRadii.xxl)
)
