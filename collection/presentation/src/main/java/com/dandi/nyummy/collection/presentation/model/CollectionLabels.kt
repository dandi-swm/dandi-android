package com.dandi.nyummy.collection.presentation.model

import androidx.annotation.StringRes
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.presentation.R

/** 묶음 칩 글자. */
@get:StringRes
internal val CutsceneBundle.chipRes: Int
    get() = when (this) {
        CutsceneBundle.EVERYDAY -> R.string.collection_chip_everyday
        CutsceneBundle.MORNING -> R.string.collection_chip_morning
        CutsceneBundle.LUNCH -> R.string.collection_chip_lunch
        CutsceneBundle.DINNER -> R.string.collection_chip_dinner
        CutsceneBundle.LATE_NIGHT -> R.string.collection_chip_late_night
        CutsceneBundle.RARE -> R.string.collection_chip_rare
        CutsceneBundle.WEEKDAY -> R.string.collection_chip_weekday
    }

/** 묶음 이름("평소의 순간"). */
@get:StringRes
internal val CutsceneBundle.nameRes: Int
    get() = when (this) {
        CutsceneBundle.EVERYDAY -> R.string.collection_bundle_everyday
        CutsceneBundle.MORNING -> R.string.collection_bundle_morning
        CutsceneBundle.LUNCH -> R.string.collection_bundle_lunch
        CutsceneBundle.DINNER -> R.string.collection_bundle_dinner
        CutsceneBundle.LATE_NIGHT -> R.string.collection_bundle_late_night
        CutsceneBundle.RARE -> R.string.collection_bundle_rare
        CutsceneBundle.WEEKDAY -> R.string.collection_bundle_weekday
    }
