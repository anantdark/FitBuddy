package com.anant.fitbuddy.ui.loading.animations

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.anant.fitbuddy.R
import com.anant.fitbuddy.ui.components.ChristmasLightsGarland
import com.anant.fitbuddy.ui.components.FestiveMorphIndicator
import com.anant.fitbuddy.ui.components.SnowfallOverlay
import com.anant.fitbuddy.ui.loading.LoadingAnimation
import com.anant.fitbuddy.ui.loading.LoadingAnimationScope
import com.anant.fitbuddy.ui.loading.LoadingAnimationSlot
import com.anant.fitbuddy.ui.theme.ChristmasColors
import com.anant.fitbuddy.ui.theme.ExpressiveMotion
import com.anant.fitbuddy.ui.theme.appShape
import kotlinx.coroutines.delay

private val christmasCaptionRes: List<Int> = listOf(
    R.string.loading_christmas_checking_twice,
    R.string.loading_christmas_asking_elves,
    R.string.loading_christmas_unwrapping,
    R.string.loading_christmas_wrapping_macros,
)

/** Analyzing banner: a snowy night with a twinkling garland and a morphing festive indicator. */
object ChristmasLightsLoadingAnimation : LoadingAnimation {
    override val id: String = "christmas_lights"
    override val displayNameRes: Int = R.string.loading_christmas
    override val slots: Set<LoadingAnimationSlot> = setOf(LoadingAnimationSlot.ANALYZING)
    override val defaultCaptionRes: List<Int> = christmasCaptionRes

    @Composable
    override fun Content(scope: LoadingAnimationScope) {
        ChristmasLightsBanner(
            modelId = scope.label,
            captions = scope.captions,
            modifier = scope.modifier,
        )
    }
}

private val NightTop = Color(0xFF07100B)
private val NightBottom = Color(0xFF15281D)

@Composable
private fun ChristmasLightsBanner(
    modelId: String?,
    captions: List<String>,
    modifier: Modifier = Modifier,
) {
    var captionIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(captions) {
        if (captions.isEmpty()) return@LaunchedEffect
        while (true) {
            delay(3_600L)
            captionIndex = (captionIndex + 1) % captions.size
        }
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = appShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = NightTop),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
                .background(Brush.verticalGradient(listOf(NightTop, NightBottom)))
        ) {
            SnowfallOverlay(flakeCount = 16, color = ChristmasColors.Snow)
            ChristmasLightsGarland(height = 16.dp, spacing = 26.dp)
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = 16.dp, end = 12.dp, top = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = analyzingLabel(modelId),
                        style = MaterialTheme.typography.labelLarge,
                        color = ChristmasColors.Snow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (captions.isNotEmpty()) {
                        AnimatedContent(
                            targetState = captionIndex % captions.size,
                            transitionSpec = {
                                (slideInVertically(ExpressiveMotion.defaultSpatial<IntOffset>()) { it } +
                                    fadeIn(ExpressiveMotion.defaultEffects()))
                                    .togetherWith(
                                        slideOutVertically(ExpressiveMotion.defaultSpatial<IntOffset>()) { -it } +
                                            fadeOut(ExpressiveMotion.fastEffects())
                                    )
                            },
                            label = "christmasCaption",
                        ) { index ->
                            Text(
                                text = captions[index],
                                style = MaterialTheme.typography.bodySmall,
                                color = ChristmasColors.Gold.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                FestiveMorphIndicator(size = 44.dp)
            }
        }
    }
}
