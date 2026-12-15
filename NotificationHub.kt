package com.inferno.floating

import android.app.Notification
import android.os.Handler
import android.os.Looper
import android.service.notification.StatusBarNotification
import java.util.concurrent.CopyOnWriteArrayList

object NotificationHub {

    data class Item(
        val key: String,
        val pkg: String,
        val title: String,
        val text: String,
        val time: Long,
        val sbn: StatusBarNotification
    )

    private val items = LinkedHashMap<String, Item>()
    private val listeners = CopyOnWriteArrayList<() -> Unit>()
    private val main = Handler(Looper.getMainLooper())

    @Synchronized
    fun add(sbn: StatusBarNotification) {
        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        items[sbn.key] = Item(sbn.key, sbn.packageName, title, text, sbn.postTime, sbn)
        notifyChanged()
    }

    @Synchronized
    fun remove(key: String) {
        items.remove(key)
        notifyChanged()
    }

    @Synchronized
    fun snapshot(): List<Item> = items.values.sortedByDescending { it.time }

    @Synchronized
    fun countsByPackage(): Map<String, Int> =
        items.values.groupingBy { it.pkg }.eachCount()

    @Synchronized
    fun latestFor(pkg: String): Item? =
        items.values.filter { it.pkg == pkg }.maxByOrNull { it.time }

    fun addListener(listener: () -> Unit) {
        listeners.add(listener)
    }

    fun removeListener(listener: () -> Unit) {
        listeners.remove(listener)
    }

    private fun notifyChanged() {
        main.post { listeners.forEach { it() } }
    }
}
