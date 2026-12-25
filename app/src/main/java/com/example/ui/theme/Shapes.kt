package com.example.ui.theme

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Centralized concentric rounded shapes per design standard.
 * Inner radius ≈ Outer radius - padding (e.g., card 24dp with 8dp padding -> inner 16dp).
 */
object AppShapes {
    val Pill = CircleShape
    val Card = RoundedCornerShape(22.dp)
    val CardInner = RoundedCornerShape(14.dp)
    val Input = RoundedCornerShape(16.dp)
    val Chip = CircleShape
    val Fab = RoundedCornerShape(18.dp)
    val IconButton = CircleShape
    val Checkbox = RoundedCornerShape(8.dp)
    val GlassDialog = RoundedCornerShape(28.dp)
    val GlassBottomSheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val OverflowMenu = RoundedCornerShape(18.dp)
    val MenuItem = RoundedCornerShape(10.dp)
    val FilterTab = RoundedCornerShape(9.dp)
    val SortTab = RoundedCornerShape(7.dp)
    val SegmentContainer = CircleShape
    val SegmentItem = CircleShape
    val SkeletonBar = RoundedCornerShape(10.dp)
}

val QingDanShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)
