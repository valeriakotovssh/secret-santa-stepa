package ru.santa

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Screen { WELCOME, LIST, CONFIRM, RESULT }

class SantaViewModel(app: Application) : AndroidViewModel(app) {
    private val store = FriendsStore(app)
    private val prefs = app.getSharedPreferences("santa", 0)
    private val sms = SmsSender(app)

    var screen by mutableStateOf(Screen.WELCOME)
    val participants = mutableStateListOf<Participant>()
    var pagesUrl by mutableStateOf(prefs.getString("url", null) ?: BuildConfig.PAGES_URL)

    /** Не null — показываем выбор из телефонной книги. */
    var contacts by mutableStateOf<List<Participant>?>(null)
    var error by mutableStateOf<String?>(null)

    var sending by mutableStateOf(false)
    var total by mutableIntStateOf(0)
    var progress by mutableIntStateOf(0)
    var failed by mutableStateOf<List<String>>(emptyList())

    /** Результат жеребьёвки живёт только в памяти и нигде не показывается. */
    private var pairs: List<Pair<Participant, Participant>> = emptyList()

    val canDraw get() = participants.size >= Draw.MIN_PARTICIPANTS

    init {
        participants.addAll(store.load())
    }

    fun add(name: String, phone: String): String? {
        val n = name.trim()
        val p = Phones.normalize(phone)
        if (n.isEmpty()) return "Введите имя"
        if (!Phones.isValid(p)) return "Проверьте номер телефона"
        if (participants.any { it.phone == p }) return "Этот номер уже в списке"
        if (participants.any { it.name.equals(n, ignoreCase = true) }) return "Такое имя уже есть — добавьте фамилию"
        participants.add(Participant(n, p))
        store.save(participants)
        return null
    }

    fun addAll(list: List<Participant>) {
        list.forEach { c ->
            if (participants.none { it.phone == c.phone || it.name.equals(c.name, true) }) participants.add(c)
        }
        store.save(participants)
    }

    fun remove(p: Participant) {
        participants.remove(p)
        store.save(participants)
    }

    fun updateUrl(url: String) {
        pagesUrl = url
        prefs.edit().putString("url", url).apply()
    }

    fun next() {
        screen = when (screen) {
            Screen.WELCOME -> Screen.LIST
            Screen.LIST -> if (canDraw) Screen.CONFIRM else Screen.LIST
            else -> screen
        }
    }

    fun back() {
        screen = when (screen) {
            Screen.LIST -> Screen.WELCOME
            Screen.CONFIRM -> Screen.LIST
            Screen.RESULT -> if (sending) Screen.RESULT else Screen.LIST
            else -> screen
        }
    }

    /** Новая жеребьёвка и рассылка всем. */
    fun send() {
        if (sending || !canDraw || !simReady()) return
        pairs = Draw.cycle(participants.toList())
        failed = emptyList()
        dispatch(pairs)
    }

    /** Повторить только тем, кому SMS не ушло (пары остаются прежними). */
    fun retryFailed() {
        if (sending || !simReady()) return
        val names = failed.toSet()
        dispatch(pairs.filter { it.first.name in names })
    }

    private fun simReady(): Boolean {
        if (sms.hasSim()) return true
        error = "В телефоне нет готовой SIM-карты, поэтому SMS отправить не получится."
        return false
    }

    private fun dispatch(list: List<Pair<Participant, Participant>>) {
        sending = true
        total = list.size
        progress = 0
        screen = Screen.RESULT
        viewModelScope.launch(Dispatchers.IO) {
            val bad = mutableListOf<String>()
            list.forEachIndexed { i, (giver, receiver) ->
                val link = LinkBuilder.build(pagesUrl, giver.name, receiver.name, BuildConfig.THEME_ID)
                val ok = sms.send(giver.phone, "Тайный Санта! ${giver.name}, узнай, кому ты даришь подарок: $link")
                if (!ok) bad += giver.name
                progress = i + 1
                delay(400)
            }
            failed = bad
            sending = false
        }
    }

    fun newGame() {
        pairs = emptyList()
        failed = emptyList()
        screen = Screen.LIST
    }
}
