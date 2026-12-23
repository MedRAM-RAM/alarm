package com.example.alarm

import com.example.data.local.WordDifficulty
import java.util.Locale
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

    /** What two spellings share: hamza seats, ة and ى, letter case, vowel marks and extra spaces are forgiven. */
    fun simplify(text: String): String = text.trim().replace(Regex("\\s+"), " ").uppercase(Locale.ROOT)
        .filterNot { it in '\u064B'..'\u065F' || it == '\u0670' || it == '\u0640' }
        .map {
            when (it) {
                'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                'ة' -> 'ه'
                'ى', 'ئ' -> 'ي'
                'ؤ' -> 'و'
                else -> it
            }
        }
        .joinToString("")

    /** How many letters of [word] are already typed correctly from its beginning. */
    fun matchedPrefix(word: String, typed: String): Int = simplify(word).commonPrefixWith(simplify(typed)).length

    fun isSameWord(word: String, typed: String): Boolean = simplify(word) == simplify(typed)

    /**
     * Generates a valid 3x3 pattern path (nodes 0..8) of length [length].
     * Avoids jumping directly across an unvisited middle node (e.g., 0 -> 2 without 1)
     * so the visual trace is always unambiguous and intuitive.
     */
    fun generateRandomPattern(length: Int = 5): List<Int> {
        val targetLength = length.coerceIn(4, 7)

        fun extendPath(path: MutableList<Int>): Boolean {
            if (path.size == targetLength) return true

            val current = path.last()
            val candidates = (0..8)
                .filter { next ->
                    next !in path && !skipsUnvisitedMiddle(current, next, path)
                }
                .shuffled()
                .sortedBy { distanceSq(current, it) }

            for (next in candidates) {
                path.add(next)
                if (extendPath(path)) return true
                path.removeAt(path.lastIndex)
            }
            return false
        }

        val result = (0..8).shuffled().firstNotNullOfOrNull { start ->
            val path = mutableListOf(start)
            if (extendPath(path)) path.toList() else null
        }
        return checkNotNull(result) { "Unable to generate a valid pattern of length $targetLength" }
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
                MathChallenge("$a − $b = ?", a - b)
            }
            else -> {
                val a = Random.nextInt(4, 13)
                val b = Random.nextInt(3, 12)
                MathChallenge("$a × $b = ?", a * b)
            }
        }
    }
}
