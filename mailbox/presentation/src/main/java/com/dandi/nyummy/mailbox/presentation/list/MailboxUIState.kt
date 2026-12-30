package com.dandi.nyummy.mailbox.presentation.list

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.dandi.nyummy.common.presentation.mvi.UiState
import com.dandi.nyummy.common.presentation.reward.scene.ChestGrade
import com.dandi.nyummy.mailbox.entity.MailCategory
import com.dandi.nyummy.mailbox.presentation.R
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

/**
 * 우편함 UI 상태. 받은 우편(보상, 코인, 아이템)만 보여 준다. 문의는 설정의 문의하기로 옮겼다.
 *
 * @property items 받은 우편 목록 상태.
 * @property boxOpening 우편을 받는 장면. 받고 있지 않으면 null.
 * @property tutorial 첫 사용자 튜토리얼. 보여 주지 않으면 null.
 */
data class MailboxUIState(
    val items: MailItemsUiState = MailItemsUiState(),
    val boxOpening: BoxOpeningUiState? = null,
    val tutorial: MailboxTutorialUiState? = null,
) : UiState {

    companion object {
        val empty = MailboxUIState()
    }
}

/**
 * 받은 우편 목록 상태.
 *
 * @property isLoaded 한 번이라도 우편 목록을 받았다. 받기 전에는 빈 화면을 보여 주지 않는다.
 * @property isLoadFailed 첫 목록을 불러오지 못했다. 안내와 다시 시도를 보여 준다. 목록을 한 번이라도 받은 뒤에는 켜지지 않는다.
 * @property nextCursor 다음 묶음을 읽을 cursor. 마지막 묶음까지 받았으면 null.
 * @property claimingMailIds 받기 요청이 진행 중인 우편. 버튼을 막아 두 번 받지 않게 한다.
 * @property isClaimingAll 모두 받기 요청이 진행 중.
 * @property slidesRows 행을 지우거나 되살려 다른 행이 새 자리로 미끄러져 간다. 우편을 받으면 행이 낮아지는데, 이때 미끄러지면 행끼리 겹쳐 보여 바로 옮긴다.
 */
@Immutable
data class MailItemsUiState(
    val mails: ImmutableList<MailRowUiModel> = persistentListOf(),
    val isLoaded: Boolean = false,
    val isLoadFailed: Boolean = false,
    val nextCursor: Long? = null,
    val isLoadingMore: Boolean = false,
    val claimingMailIds: ImmutableSet<Long> = persistentSetOf(),
    val isClaimingAll: Boolean = false,
    val slidesRows: Boolean = false,
) {
    val isEmpty: Boolean
        get() = isLoaded && mails.isEmpty()

    /** 불러온 우편 중 안 받은 게 있다. 모두 받기 버튼을 보여 준다. */
    val hasUnclaimed: Boolean
        get() = mails.any { !it.isClaimed }

    fun isClaiming(mailId: Long): Boolean = isClaimingAll || mailId in claimingMailIds
}

/**
 * 우편 한 행.
 *
 * @property content 보낸 이유나 받은 내용(예 "첫 기록 보상", "상점에서 샀어요").
 * @property remainingDays 받지 않으면 사라질 때까지 남은 날. 받은 우편이거나 사라지지 않는 우편이면 null.
 * @property imageId 우편 그림 번호(보상 상자는 상자 번호). 받은 뒤 그림을 바꾸거나 상자 열기 연출에 쓴다.
 */
@Immutable
data class MailRowUiModel(
    val mailId: Long,
    val category: MailCategory,
    val title: String,
    val content: String,
    val imageUrl: String,
    val timeLabel: String,
    val remainingDays: Int?,
    val isClaimed: Boolean,
    val imageId: Long? = null,
)

/** 우편을 받지 못한 까닭. 장면에 적을 글이 다르다. */
enum class BoxOpeningFailure {
    /** 이미 받았거나 기한이 지나 없는 우편이다. */
    AlreadyGone,

    /** 네트워크나 서버 문제로 받지 못했다. */
    Error,
}

/**
 * 우편 받기 장면. 하나를 받을 때와 모두 받을 때가 같은 장면이고, 모두 받으면 보상의 합계를 보여 준다.
 * [rewards]와 [failure]가 모두 null이면 닫힌 상자가 서버 답을 기다린다.
 *
 * @property mailId 여는 우편. 모두 받기면 우편 id와 겹치지 않는 음수다.
 * @property chest 상자 등급. 받는 우편에 상자가 없으면 null이고 받은 것만 나온다.
 * @property mailTitle 상자 우편의 제목. 제목 위에 작게 보인다. 상자가 없거나 모두 받기면 빈 값이다.
 * @property titleRes 받았을 때의 제목. 상점에서 산 물건을 하나 받을 때만 다르다.
 * @property rewards 상자에서 나온 보상(코인 먼저, 아이템은 받은 순서).
 */
@Immutable
data class BoxOpeningUiState(
    val mailId: Long,
    val chest: ChestGrade?,
    val isClaimAll: Boolean = false,
    val mailTitle: String = "",
    @StringRes val titleRes: Int = R.string.mailbox_box_open_title,
    val rewards: ImmutableList<BoxRewardUiModel>? = null,
    val failure: BoxOpeningFailure? = null,
)

/** 상자에서 나온 보상 하나. */
@Immutable
sealed interface BoxRewardUiModel {
    @Immutable
    data class Coin(val quantity: Int) : BoxRewardUiModel

    /** [imageUrl]은 그림 주소. 없으면 빈 값이다. */
    @Immutable
    data class Item(val imageUrl: String, val name: String, val quantity: Int) : BoxRewardUiModel
}
