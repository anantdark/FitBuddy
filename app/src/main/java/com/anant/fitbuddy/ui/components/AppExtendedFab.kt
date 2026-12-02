package com.anant.fitbuddy.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.anant.fitbuddy.ui.theme.LocalReduceMotion
import com.anant.fitbuddy.ui.theme.appControlShape
import com.anant.fitbuddy.ui.theme.isChristmasStyle
import kotlinx.coroutines.delay

/** Primary "Log" FAB. Christmas: cranberry pill with a periodic jingle-bell icon wiggle. */
@Composable
fun AppExtendedFab(
    onClick: () -> Unit,
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
) {
    val festive = isChristmasStyle()
    val scheme = MaterialTheme.colorScheme
    val jingle = remember { Animatable(0f) }
    val reduce = LocalReduceMotion.current
    LaunchedEffect(festive, reduce) {
        if (!festive || reduce) {
            jingle.snapTo(0f)
            return@LaunchedEffect
        }
        while (true) {
            delay(4_500L)
            jingle.animateTo(
                0f,
                keyframes {
                    durationMillis = 720
                    -16f at 90
                    14f at 200
                    -10f at 320
                    7f at 440
                    -3f at 560
                }
            )
        }
    }
    val shape = appControlShape(FloatingActionButtonDefaults.extendedFabShape)
    ExtendedFloatingActionButton(
        onClick = onClick,
        modifier = modifier.festiveSnowCap(enabled = festive, depth = 9.dp, taper = 20.dp, shape = shape),
        icon = {
            Box(modifier = Modifier.graphicsLayer { rotationZ = jingle.value }) {
                Icon(icon, contentDescription = null)
            }
        },
        text = { Text(text) },
        shape = shape,
        containerColor = if (festive) scheme.primary else FloatingActionButtonDefaults.containerColor,
        contentColor = if (festive) scheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
    )
}
