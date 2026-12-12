package app.kanavi.recovered

import java.text.Normalizer
import java.util.Locale
import kotlin.random.Random

enum class Level { Easy, Medium, Hard }

data class Round(val cards: List<String>, val position: Int) {
    val current: String? get() = cards.getOrNull(position)
    fun advance() = if (current == null) this else copy(position = position + 1)
}

fun newRound(cards: List<String>, previous: List<String>?, random: Random = Random.Default): Round {
    require(cards.size == 10 && cards.distinct().size == 10)
    val shuffled = cards.shuffled(random)
    val order = if (shuffled == previous) shuffled.drop(1) + shuffled.first() else shuffled
    return Round(order, 0)
}

private fun normalized(text: String) = Normalizer.normalize(text, Normalizer.Form.NFKC)
    .lowercase(Locale.ROOT).replace(Regex("[\\p{P}\\p{Z}\\s]+"), " ").trim()

fun accepts(answer: String, aliases: List<String>): Boolean =
    normalized(answer).let { value -> value.isNotEmpty() && aliases.any { normalized(it) == value } }
