package com.gamenight.scorer.data

/** The four ways a game can be scored. */
enum class ScoringType(val label: String, val help: String) {
    TAP("Tap buttons", "Quick buttons, each with a label and a point value."),
    RANK("Rank", "After a round you rank the teams; points come from a table."),
    COUNT("Count", "You type a number; it is multiplied by points per item."),
    MANUAL("Manual", "You type any + or − number."),
    ;

    companion object {
        fun from(name: String): ScoringType = entries.firstOrNull { it.name == name } ?: MANUAL
    }
}

/** A quick-score button: shows "label +points". */
data class ScoreButton(val label: String, val points: Int)

// ---- Reading the text columns of a GameEntity -------------------------------------------------

val GameEntity.type: ScoringType get() = ScoringType.from(scoringType)
val GameEntity.buttons: List<ScoreButton> get() = GameCodec.decodeButtons(buttonsText)
val GameEntity.rankPoints: List<Int> get() = GameCodec.decodeInts(rankPointsText)
val GameEntity.rounds: List<String> get() = GameCodec.decodeRounds(roundsText)

/** Encodes/decodes the small lists stored inside a game row. Kept dependency-free so it is easy to test. */
object GameCodec {
    fun encodeButtons(list: List<ScoreButton>): String =
        list.joinToString("\n") { "${clean(it.label)}|${it.points}" }

    fun decodeButtons(text: String): List<ScoreButton> =
        text.lines().mapNotNull { line ->
            val cut = line.lastIndexOf('|')
            if (cut < 0) return@mapNotNull null
            val points = line.substring(cut + 1).trim().toIntOrNull() ?: return@mapNotNull null
            ScoreButton(line.substring(0, cut), points)
        }

    fun encodeInts(list: List<Int>): String = list.joinToString(",")

    fun decodeInts(text: String): List<Int> =
        text.split(",").mapNotNull { it.trim().toIntOrNull() }

    /** "Song, Company ,Place" -> ["Song","Company","Place"] */
    fun decodeRounds(text: String): List<String> =
        text.split(",").map { it.trim() }.filter { it.isNotEmpty() }

    /** Removes characters that would break the text format. */
    fun clean(text: String): String = text.replace('|', ' ').replace('\n', ' ').trim()
}

/** "+10" / "−1" / "0" — used on buttons and in lists. */
fun signed(points: Int): String = when {
    points > 0 -> "+$points"
    points < 0 -> "−${-points}"
    else -> "0"
}

/** 1 -> "1st", 2 -> "2nd" ... */
fun ordinal(n: Int): String {
    val suffix = if (n % 100 in 11..13) "th" else when (n % 10) {
        1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th"
    }
    return "$n$suffix"
}
