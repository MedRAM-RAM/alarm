package com.example.alarm

import com.example.data.local.WordDifficulty
import kotlin.math.abs
import kotlin.random.Random

data class MathChallenge(
    val expression: String,
    val expectedAnswer: Int
)

object AlarmChallengeGenerator {

    private val arabicEasyWords = listOf(
        "صباح", "نشاط", "إشراق", "بداية", "هدوء", "نجاح", "سلام", "عزيمة", "صفاء", "حيوية"
    )

    private val arabicMediumWords = listOf(
        "استيقاظ", "إشراقة", "انطلاق", "تفاؤل", "مبادرة", "ابتسامة", "إنجاز", "تركيز", "إصرار", "طموح"
    )

    private val arabicHardWords = listOf(
        "صباح الخير", "يوم جديد", "بداية مشرقة", "همة عالية", "قوة الإرادة", "تركيز كامل"
    )

    private val englishEasyWords = listOf(
        "SUNRISE", "MORNING", "WAKEUP", "FOCUS", "ENERGY", "BRIGHT", "FRESH", "START"
    )

    private val englishMediumWords = listOf(
        "SUNSHINE", "HORIZON", "CLARITY", "VICTORY", "COURAGE", "MINDFUL", "ACHIEVE"
    )

    private val englishHardWords = listOf(
        "EARLY BIRD", "RISE AND SHINE", "STAY SHARP", "NEW HORIZON", "MORNING FOCUS"
    )

    fun generateRandomWord(difficulty: WordDifficulty, language: String): String {
        val pool = if (language == "EN") {
            when (difficulty) {
                WordDifficulty.EASY -> englishEasyWords
                WordDifficulty.MEDIUM -> englishMediumWords
                WordDifficulty.HARD -> englishHardWords
            }
        } else {
            when (difficulty) {
                WordDifficulty.EASY -> arabicEasyWords
                WordDifficulty.MEDIUM -> arabicMediumWords
                WordDifficulty.HARD -> arabicHardWords
            }
        }
        return pool.random()
    }

    /**
     * Generates a valid 3x3 pattern path (nodes 0..8) of length [length].
     * Avoids jumping directly across an unvisited middle node (e.g., 0 -> 2 without 1)
     * so the visual trace is always unambiguous and intuitive.
     */
    fun generateRandomPattern(length: Int = 5): List<Int> {
        val targetLength = length.coerceIn(4, 7)
        val visited = mutableListOf<Int>()
        var current = Random.nextInt(9)
        visited.add(current)

        while (visited.size < targetLength) {
            val candidates = (0..8).filter { next ->
                next !in visited && !skipsUnvisitedMiddle(current, next, visited)
            }
            if (candidates.isEmpty()) break
            // Prefer closer neighbors so the shape looks clean
            val weighted = candidates.sortedBy { distanceSq(current, it) }
            val pickFrom = weighted.take(minOf(4, weighted.size))
            current = pickFrom.random()
            visited.add(current)
        }
        return visited
    }

    private fun distanceSq(a: Int, b: Int): Int {
        val ar = a / 3
        val ac = a % 3
        val br = b / 3
        val bc = b % 3
        return (ar - br) * (ar - br) + (ac - bc) * (ac - bc)
    }

    fun middleNodeIfAny(a: Int, b: Int): Int? {
        val ar = a / 3
        val ac = a % 3
        val br = b / 3
        val bc = b % 3
        if (abs(ar - br) % 2 == 0 && abs(ac - bc) % 2 == 0) {
            val mr = (ar + br) / 2
            val mc = (ac + bc) / 2
            val mid = mr * 3 + mc
            if (mid != a && mid != b) return mid
        }
        return null
    }

    private fun skipsUnvisitedMiddle(a: Int, b: Int, visited: List<Int>): Boolean {
        val mid = middleNodeIfAny(a, b) ?: return false
        return mid !in visited
    }

    fun generateMathChallenge(): MathChallenge {
        return when (Random.nextInt(3)) {
            0 -> {
                val a = Random.nextInt(14, 58)
                val b = Random.nextInt(12, 47)
                MathChallenge("$a + $b = ?", a + b)
            }
            1 -> {
                val a = Random.nextInt(35, 95)
                val b = Random.nextInt(11, a - 5)
                MathChallenge("$a - $b = ?", a - b)
            }
            else -> {
                val a = Random.nextInt(4, 13)
                val b = Random.nextInt(3, 12)
                MathChallenge("$a × $b = ?", a * b)
            }
        }
    }
}
