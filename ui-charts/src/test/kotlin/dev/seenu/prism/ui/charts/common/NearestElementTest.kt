package dev.seenu.prism.ui.charts.common

import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class NearestElementTest {

    private val els = listOf(0f to "a", 100f to "b", 200f to "c")

    @Test
    fun returnsNearest_noTolerance() {
        findNearestByX(els, targetX = 120f) shouldBe "b"
        findNearestByX(els, targetX = 199f) shouldBe "c"
        findNearestByX(els, targetX = -50f) shouldBe "a"
    }

    @Test
    fun respectsTolerance() {
        findNearestByX(els, targetX = 130f, tolerancePx = 40f) shouldBe "b" // 30 away
        findNearestByX(els, targetX = 150f, tolerancePx = 40f).shouldBeNull() // 50 away from both
    }

    @Test
    fun emptyList_returnsNull() {
        findNearestByX(emptyList<Pair<Float, String>>(), targetX = 10f).shouldBeNull()
    }
}
