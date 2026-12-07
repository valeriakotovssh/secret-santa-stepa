package ru.santa

import kotlin.random.Random

data class Participant(val name: String, val phone: String)

object Phones {
    /** Оставляем только цифры и ведущий «+». */
    fun normalize(raw: String): String {
        val t = raw.trim()
        val digits = t.filter { it.isDigit() }
        return if (t.startsWith("+")) "+$digits" else digits
    }

    fun isValid(normalized: String): Boolean = normalized.count { it.isDigit() } in 10..15
}

object Draw {
    const val MIN_PARTICIPANTS = 3

    /**
     * Циклическая жеребьёвка: список случайно перемешивается,
     * первый дарит второму, второй — третьему, ..., последний — первому.
     * Возвращает пары (кто дарит, кому дарит).
     */
    fun cycle(people: List<Participant>, random: Random = Random.Default): List<Pair<Participant, Participant>> {
        require(people.size >= 2) { "Нужно минимум два участника" }
        val order = people.shuffled(random)
        return order.mapIndexed { i, giver -> giver to order[(i + 1) % order.size] }
    }
}

object LinkBuilder {
    /**
     * Ссылка вида https://user.github.io/secret-santa/?t=1#<base64url(json)>.
     * Всё после «#» не уходит на сервер: статическая страница сама расшифровывает пару.
     */
    fun build(base: String, giver: String, receiver: String, themeId: String): String {
        val json = org.json.JSONObject().put("g", giver).put("r", receiver).toString()
        val payload = android.util.Base64.encodeToString(
            json.toByteArray(Charsets.UTF_8),
            android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP or android.util.Base64.NO_PADDING,
        )
        val b = base.trim().let { if (it.endsWith("/")) it else "$it/" }
        return "$b?t=$themeId#$payload"
    }
}
