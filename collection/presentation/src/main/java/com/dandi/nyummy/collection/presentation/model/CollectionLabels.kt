package com.dandi.nyummy.collection.presentation.model

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.dandi.nyummy.collection.entity.CutsceneVO
import com.dandi.nyummy.collection.entity.CutsceneBundle
import com.dandi.nyummy.collection.presentation.R

/** 앱이 가진 컷신 이름(앱 컷신 표의 이름). 서버 이름이 없을 때 쓰고, 앱이 모르는 id면 "???"다. */
@StringRes
internal fun cutsceneTitleRes(cutsceneId: Int): Int = CutsceneTitles[cutsceneId] ?: R.string.collection_locked_name

/** 칸에 보일 컷신 이름. 서버가 `X-Language`에 맞춰 준 이름을 쓰고, 비었을 때만 앱 문자열을 쓴다. */
@Composable
internal fun cutsceneName(cutscene: CutsceneVO): String =
    cutscene.name.ifBlank { stringResource(cutsceneTitleRes(cutscene.cutsceneId)) }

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

/** 못 모은 카드 둘째 줄. */
@get:StringRes
internal val CutsceneBundle.lockedCaptionRes: Int
    get() = when (this) {
        CutsceneBundle.EVERYDAY -> R.string.collection_locked_everyday
        CutsceneBundle.MORNING -> R.string.collection_locked_morning
        CutsceneBundle.LUNCH -> R.string.collection_locked_lunch
        CutsceneBundle.DINNER -> R.string.collection_locked_dinner
        CutsceneBundle.LATE_NIGHT -> R.string.collection_locked_late_night
        CutsceneBundle.RARE -> R.string.collection_locked_rare
        CutsceneBundle.WEEKDAY -> R.string.collection_locked_weekday
    }

/** 못 모은 상세의 안내 한 줄. */
@get:StringRes
internal val CutsceneBundle.lockedHintRes: Int
    get() = when (this) {
        CutsceneBundle.EVERYDAY -> R.string.collection_locked_hint_everyday
        CutsceneBundle.MORNING -> R.string.collection_locked_hint_morning
        CutsceneBundle.LUNCH -> R.string.collection_locked_hint_lunch
        CutsceneBundle.DINNER -> R.string.collection_locked_hint_dinner
        CutsceneBundle.LATE_NIGHT -> R.string.collection_locked_hint_late_night
        CutsceneBundle.RARE -> R.string.collection_locked_hint_rare
        CutsceneBundle.WEEKDAY -> R.string.collection_locked_hint_weekday
    }

/** 서버 컷신 id → 앱이 가진 이름(한·일·영). 서버 `name`이 비었을 때만 쓴다. */
private val CutsceneTitles: Map<Int, Int> = mapOf(
    1 to R.string.cutscene_title_tiyot,
    2 to R.string.cutscene_title_hot_fuu_fuu,
    3 to R.string.cutscene_title_stray_party,
    4 to R.string.cutscene_title_food_critic,
    5 to R.string.cutscene_title_hamster_cheeks,
    6 to R.string.cutscene_title_sneaky_bite,
    7 to R.string.cutscene_title_diving_catch,
    8 to R.string.cutscene_title_food_fighter,
    9 to R.string.cutscene_title_foodstagram,
    10 to R.string.cutscene_title_chopstick_challenge,
    11 to R.string.cutscene_title_spicy_fire,
    12 to R.string.cutscene_title_endless_noodle,
    13 to R.string.cutscene_title_morning_wake_up,
    14 to R.string.cutscene_title_blanket_burrito,
    15 to R.string.cutscene_title_late_toast,
    16 to R.string.cutscene_title_milk_mustache,
    17 to R.string.cutscene_title_cereal_flood,
    18 to R.string.cutscene_title_loaf_morning,
    19 to R.string.cutscene_title_double_yolk,
    20 to R.string.cutscene_title_morning_stretch,
    21 to R.string.cutscene_title_wake_owner,
    22 to R.string.cutscene_title_sparrow_guest,
    23 to R.string.cutscene_title_blender_scare,
    24 to R.string.cutscene_title_eat_before_you_go,
    25 to R.string.cutscene_title_menu_roulette,
    26 to R.string.cutscene_title_lunch_line,
    27 to R.string.cutscene_title_lunchbox_reveal,
    28 to R.string.cutscene_title_food_coma,
    29 to R.string.cutscene_title_soup_splash,
    30 to R.string.cutscene_title_gimbap_end,
    31 to R.string.cutscene_title_salad_twist,
    32 to R.string.cutscene_title_sushi_belt,
    33 to R.string.cutscene_title_welcome_home,
    34 to R.string.cutscene_title_grill_day,
    35 to R.string.cutscene_title_cheese_pull,
    36 to R.string.cutscene_title_meal_show,
    37 to R.string.cutscene_title_last_piece,
    38 to R.string.cutscene_title_taste_test,
    39 to R.string.cutscene_title_takeout_bag,
    40 to R.string.cutscene_title_rainy_pajeon,
    41 to R.string.cutscene_title_midnight_accomplice,
    42 to R.string.cutscene_title_ramen_countdown,
    43 to R.string.cutscene_title_delivery_ears,
    44 to R.string.cutscene_title_midnight_asmr,
    45 to R.string.cutscene_title_convenience_store,
    46 to R.string.cutscene_title_angel_devil,
    47 to R.string.cutscene_title_drumstick_share,
    48 to R.string.cutscene_title_fish_cake_cart,
    49 to R.string.cutscene_title_hotteok_moon,
    50 to R.string.cutscene_title_overtime_mate,
    51 to R.string.cutscene_title_cosmic_taste,
    52 to R.string.cutscene_title_giant_nyummy,
    53 to R.string.cutscene_title_lucky_nyummy,
    54 to R.string.cutscene_title_all_stars,
    55 to R.string.cutscene_title_royal_feast,
    56 to R.string.cutscene_title_pudding_detective,
    57 to R.string.cutscene_title_monday_blues,
    58 to R.string.cutscene_title_friday_party,
    59 to R.string.cutscene_title_weekend_brunch,
)
