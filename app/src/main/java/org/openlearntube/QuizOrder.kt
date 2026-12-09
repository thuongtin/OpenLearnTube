package org.openlearntube

import kotlin.random.Random

/**
 * Lays out the meaning choices of one quiz question.
 *
 * The choices used to be shuffled by the card id alone, so a card showed its answer in the same place every time it
 * came up. The order now depends on the card, the day and the question number: recomposing, rotating or restoring
 * the page keeps it, while the next time the card comes up (a later question, or another day) the answer can move.
 */
object QuizOrder {
    fun arrange(choices: List<String>, card: Long, day: Long, question: Int): List<String> =
        choices.sorted().shuffled(Random(seed(card, day, question)))

    /**
     * One seed from the three inputs. A SplitMix64 finaliser between them keeps nearby inputs, such as card 2 on
     * question 1 and card 1 on question 2, from landing on the same or related seeds.
     */
    internal fun seed(card: Long, day: Long, question: Int): Long =
        mix(mix(mix(card) xor day) xor question.toLong())

    private fun mix(value: Long): Long {
        var z = value + -0x61c8864680b583ebL
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }
}
