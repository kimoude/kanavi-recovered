package app.kanavi.recovered

import android.content.SharedPreferences

internal class LearningStorage(private val prefs: SharedPreferences) {
    var day: Int
        get() = prefs.getInt("day", 1)
        set(value) { prefs.edit().putInt("day", value).apply() }
    var language: String
        get() = prefs.getString("language", "en") ?: "en"
        set(value) { prefs.edit().putString("language", value).apply() }
    var sound: Boolean
        get() = prefs.getBoolean("sound", true)
        set(value) { prefs.edit().putBoolean("sound", value).apply() }

    fun count(day: Int) = prefs.getInt("count-$day", 0)
    fun outcome(day: Int, position: Int) = prefs.all["outcome-$day-$position"] as? Boolean
    fun draft(day: Int, position: Int, language: String) =
        prefs.getString("draft-$day-$position-$language", "").orEmpty()
    fun saveDraft(day: Int, position: Int, language: String, text: String) {
        prefs.edit().putString("draft-$day-$position-$language", text).apply()
    }

    fun tutorialSeen(day: Int, level: Level) = prefs.getBoolean("tutorial-$day-${level.name}", false)
    fun acknowledgeTutorial(day: Int, level: Level) {
        prefs.edit().putBoolean("tutorial-$day-${level.name}", true).apply()
    }

    fun round(day: Int, level: Level, legacyLabel: String, cards: List<String>, completed: Int): Round {
        val key = "order-$day-${level.name}"
        val saved = (prefs.getString(key, null) ?: prefs.getString("order-$day-$legacyLabel", null))
            ?.split(",")?.takeIf { it.size == cards.size && it.toSet() == cards.toSet() }
        val order = saved ?: newRound(cards, prefs.getString("last-$day", null)?.split(",")).cards
        val encoded = order.joinToString(",")
        prefs.edit().putString(key, encoded).putString("last-$day", encoded).apply()
        return Round(order, completed % 10)
    }

    fun record(day: Int, position: Int, correct: Boolean) {
        val edit = prefs.edit().putBoolean("outcome-$day-$position", correct)
            .putInt("count-$day", position + 1)
        prefs.all.keys.filter { it.startsWith("draft-$day-$position-") }.forEach { edit.remove(it) }
        edit.apply()
    }

    fun undo(day: Int, position: Int) {
        prefs.edit().putInt("count-$day", position).remove("outcome-$day-$position").apply()
    }

    fun reset(day: Int) {
        val edit = prefs.edit().remove("count-$day")
        val prefixes = listOf("draft", "outcome", "order", "tutorial").map { "$it-$day-" }
        prefs.all.keys.filter { key -> prefixes.any(key::startsWith) }.forEach { edit.remove(it) }
        edit.apply()
    }
}
