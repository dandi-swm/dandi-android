package com.dandi.nyummy.collection.presentation.scene

import com.dandi.nyummy.common.presentation.reward.scene.In
import com.dandi.nyummy.common.presentation.reward.scene.InOut
import com.dandi.nyummy.common.presentation.reward.scene.Key
import com.dandi.nyummy.common.presentation.reward.scene.Out
import com.dandi.nyummy.common.presentation.reward.scene.Reveal
import com.dandi.nyummy.common.presentation.reward.scene.track

/** 새 컷신 획득. 뒷면 카드가 떨어져 들썩이다 뒤집힌다. */
internal object CardSceneMotion {
    const val EndSec = 2.2f
    const val Motes = 1.08f
    val Sheen = Reveal(1.22f, 1.6f)
    val Headline = Reveal(1.3f, 1.52f)
    val Name = Reveal(1.4f, 1.6f)
    val Progress = Reveal(1.46f, 1.66f)
    val Cta = Reveal(1.84f, 2.06f)
    val Zoom = track(
        Key(0f, 1f), Key(0.86f, 1f, InOut), Key(0.96f, 1.01f, Out), Key(1.14f, 1.038f, InOut),
        Key(1.48f, 1f),
    )
    val StageDim = track(
        Key(0f, 0.92f, Out), Key(0.22f, 1f), Key(0.85f, 1f, InOut), Key(0.95f, 0.5f),
        Key(1.14f, 1.16f, Out), Key(1.46f, 1f),
    )
    val OffsetY = track(
        Key(0f, -420f, In), Key(0.18f, 0f), Key(0.32f, 0f, Out), Key(0.38f, -7f, In),
        Key(0.44f, 0f), Key(0.56f, 0f, Out), Key(0.65f, -15f, In), Key(0.74f, 0f),
        Key(0.96f, 0f, Out), Key(1.12f, -28f, InOut), Key(1.34f, 0f),
    )
    val Rotation = track(
        Key(0f, 0f), Key(0.31f, 0f, InOut), Key(0.36f, -3.4f, InOut), Key(0.41f, 3.6f, InOut),
        Key(0.46f, 0f), Key(0.55f, 0f, InOut), Key(0.6f, -6.2f, InOut), Key(0.66f, 6.4f, InOut),
        Key(0.72f, -3.2f, Out), Key(0.78f, 0f),
    )
    val ScaleX = track(
        Key(0f, 0.94f, In), Key(0.17f, 0.93f, Out), Key(0.2f, 1.07f, Out), Key(0.24f, 1f),
        Key(0.44f, 1.035f, Out), Key(0.49f, 1f), Key(0.65f, 0.965f, In), Key(0.75f, 1.045f, Out),
        Key(0.84f, 1f), Key(0.86f, 1f, InOut), Key(0.96f, 1.042f, Out), Key(1.14f, 1.08f, Out),
        Key(1.34f, 1f),
    )
    val ScaleY = track(
        Key(0f, 1.06f, In), Key(0.17f, 1.07f, Out), Key(0.2f, 0.93f, Out), Key(0.24f, 1f),
        Key(0.44f, 0.965f, Out), Key(0.49f, 1f), Key(0.65f, 1.035f, In), Key(0.75f, 0.955f, Out),
        Key(0.84f, 1f), Key(0.86f, 1f, InOut), Key(0.96f, 0.948f, Out), Key(1.14f, 1.08f, Out),
        Key(1.34f, 1f),
    )
    val Flip = track(
        Key(0f, 0f), Key(0.96f, 0f, InOut), Key(1.26f, 180f),
    )
    val EdgeGlow = track(
        Key(0f, 0f), Key(0.32f, 0f, Out), Key(0.4f, 0.42f, Out), Key(0.5f, 0.18f),
        Key(0.56f, 0.24f, Out), Key(0.72f, 0.82f, Out), Key(0.86f, 0.7f, InOut), Key(0.96f, 1.08f, Out),
        Key(1.11f, 1.18f, Out), Key(1.51f, 0.36f),
    )
}
