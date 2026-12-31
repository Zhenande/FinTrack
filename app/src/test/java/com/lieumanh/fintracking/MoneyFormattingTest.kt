package com.lieumanh.fintracking

import com.lieumanh.fintracking.ui.components.moneyMagnitude
import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyFormattingTest {
    @Test fun minimumLongMagnitudeIsDisplayedWithoutOverflow() {
        assertEquals("9.223.372.036.854.775.808 ₫", moneyMagnitude(Long.MIN_VALUE))
        assertEquals("500 VND", moneyMagnitude(-500L, "CODE"))
    }
}
