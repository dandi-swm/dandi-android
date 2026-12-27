package com.dandi.nyummy.collection.presentation.component

import org.junit.Assert.assertEquals
import org.junit.Test

class WalletStartTest {

    @Test
    fun `코인을 이미 써서 보유 코인이 받은 수보다 적으면 숫자를 올리지 않는다`() {
        assertEquals(1_250L, walletStart(balance = 1_550L, coins = 300))
        assertEquals(0L, walletStart(balance = 300L, coins = 300))
        assertEquals(50L, walletStart(balance = 50L, coins = 300))
        assertEquals(0L, walletStart(balance = 0L, coins = 1_000))
    }
}
