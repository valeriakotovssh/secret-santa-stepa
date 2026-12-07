package ru.santa

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.provider.ContactsContract
import android.telephony.SmsManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import org.json.JSONObject
import java.io.File

/** Список друзей хранится в friends.json во внутренней папке приложения. */
class FriendsStore(ctx: Context) {
    private val file = File(ctx.filesDir, "friends.json")

    fun load(): List<Participant> = try {
        if (!file.exists()) emptyList() else {
            val arr = JSONArray(file.readText())
            List(arr.length()) {
                val o = arr.getJSONObject(it)
                Participant(o.getString("name"), o.getString("phone"))
            }
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun save(list: List<Participant>) {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("name", it.name).put("phone", it.phone)) }
        file.writeText(arr.toString(2))
    }
}

class SmsSender(private val ctx: Context) {
    /** Есть ли в телефоне готовая SIM-карта. Без неё SMS не уйдут. */
    fun hasSim(): Boolean {
        val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return false
        return tm.simState == TelephonyManager.SIM_STATE_READY
    }

    /**
     * Отправка не из приложения «Сообщения» по умолчанию — в «Отправленные»
     * ведущего такое SMS не попадает, поэтому он не подсмотрит пары.
     * Ждём настоящий статус от системы: true только если SMS реально ушло в сеть.
     */
    suspend fun send(phone: String, text: String): Boolean {
        @Suppress("DEPRECATION")
        val sm = if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(SmsManager::class.java) else SmsManager.getDefault()
        val action = "ru.santa.SMS_SENT_" + System.nanoTime()
        val parts = sm.divideMessage(text)
        val remaining = AtomicInteger(parts.size)
        val allOk = AtomicBoolean(true)
        val done = CompletableDeferred<Boolean>()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                if (resultCode != Activity.RESULT_OK) allOk.set(false)
                if (remaining.decrementAndGet() == 0) done.complete(allOk.get())
            }
        }
        ContextCompat.registerReceiver(ctx, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)
        return try {
            val intents = ArrayList(parts.indices.map {
                PendingIntent.getBroadcast(ctx, it, Intent(action).setPackage(ctx.packageName), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            })
            sm.sendMultipartTextMessage(phone, null, parts, intents, null)
            withTimeoutOrNull(30_000) { done.await() } ?: false
        } catch (e: Exception) {
            false
        } finally {
            runCatching { ctx.unregisterReceiver(receiver) }
        }
    }
}

object ContactsReader {
    fun read(ctx: Context): List<Participant> {
        val result = LinkedHashMap<String, Participant>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
        )
        ctx.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI, projection, null, null,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC",
        )?.use { c ->
            while (c.moveToNext()) {
                val name = c.getString(0)?.trim().orEmpty()
                val phone = Phones.normalize(c.getString(1).orEmpty())
                if (name.isNotEmpty() && Phones.isValid(phone) && phone !in result) {
                    result[phone] = Participant(name, phone)
                }
            }
        }
        return result.values.toList()
    }
}
