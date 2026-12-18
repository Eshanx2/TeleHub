package com.telemulti.app

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File

class TeleApp : Application() {
    val manager: AccountManager by lazy { AccountManager(this) }
}

/** সবগুলো অ্যাকাউন্টের তালিকা, বর্তমান অ্যাকাউন্ট ও ভাষা সংরক্ষণ করে। */
class AccountManager(private val ctx: Context) {

    private val prefs = ctx.getSharedPreferences("telemulti", Context.MODE_PRIVATE)

    val sessions = mutableStateListOf<AccountSession>()
    var currentId by mutableStateOf(-1)

    init {
        Lang.bn = prefs.getBoolean("bn", true)
        val ids = (prefs.getString("ids", "") ?: "")
            .split(",")
            .mapNotNull { it.toIntOrNull() }
        ids.forEach { sessions.add(AccountSession(it, ctx)) }
        currentId = prefs.getInt("current", -1)
        if (sessions.none { it.id == currentId }) {
            currentId = sessions.firstOrNull()?.id ?: -1
        }
    }

    private fun save() {
        prefs.edit()
            .putString("ids", sessions.joinToString(",") { it.id.toString() })
            .putInt("current", currentId)
            .apply()
    }

    fun addNew() {
        val id = prefs.getInt("next", 1)
        prefs.edit().putInt("next", id + 1).apply()
        sessions.add(AccountSession(id, ctx))
        currentId = id
        save()
    }

    fun select(id: Int) {
        currentId = id
        save()
    }

    fun setBangla(bn: Boolean) {
        Lang.bn = bn
        prefs.edit().putBoolean("bn", bn).apply()
    }

    /** অ্যাকাউন্ট সরানো। logout = true হলে টেলিগ্রাম থেকেও সেশন বন্ধ হবে। */
    fun remove(s: AccountSession, logout: Boolean) {
        s.onClosed = {
            File(ctx.filesDir, "td/${s.id}").deleteRecursively()
            File(ctx.filesDir, "td_files/${s.id}").deleteRecursively()
        }
        sessions.remove(s)
        if (currentId == s.id) {
            currentId = sessions.firstOrNull()?.id ?: -1
        }
        save()
        if (logout) s.logOut() else s.close()
    }
}
