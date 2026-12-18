package com.telemulti.app

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File

enum class Step { INIT, PHONE, CODE, PASSWORD, READY, UNSUPPORTED, CLOSED }

data class ChatItem(
    val id: Long,
    val title: String,
    val lastText: String,
    val date: Int,
    val unread: Int,
)

data class MessageItem(
    val id: Long,
    val text: String,
    val outgoing: Boolean,
    val date: Int,
)

/**
 * একটি টেলিগ্রাম অ্যাকাউন্ট = একটি আলাদা TDLib ক্লায়েন্ট + আলাদা ডাটাবেস ফোল্ডার।
 * এভাবেই একসাথে অনেকগুলো অ্যাকাউন্টে লগইন থাকে।
 */
class AccountSession(val id: Int, private val ctx: Context) {

    private val main = Handler(Looper.getMainLooper())

    var step by mutableStateOf(Step.INIT)
    var busy by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var name by mutableStateOf("")
    var phone by mutableStateOf("")
    val chats = mutableStateMapOf<Long, ChatItem>()

    var onClosed: (() -> Unit)? = null
    var onNewMessage: ((Long, MessageItem) -> Unit)? = null
    var onMessageReplaced: ((Long, Long, MessageItem) -> Unit)? = null

    private val client: Client = Client.create({ obj -> main.post { onUpdate(obj) } }, null, null)

    // ---------- TDLib এ রিকোয়েস্ট পাঠানো ----------

    private fun send(f: TdApi.Function<*>, cb: ((TdApi.Object) -> Unit)? = null) {
        client.send(f) { r ->
            main.post {
                if (r is TdApi.Error) {
                    error = friendlyError(r.message ?: "")
                    busy = false
                }
                cb?.invoke(r)
            }
        }
    }

    // ---------- আপডেট হ্যান্ডলিং ----------

    private fun onUpdate(o: TdApi.Object) {
        when (o) {
            is TdApi.UpdateAuthorizationState -> handleAuth(o.authorizationState)

            is TdApi.UpdateNewChat -> {
                val c = o.chat
                chats[c.id] = ChatItem(
                    id = c.id,
                    title = c.title ?: "",
                    lastText = previewOf(c.lastMessage),
                    date = c.lastMessage?.date ?: 0,
                    unread = c.unreadCount,
                )
            }

            is TdApi.UpdateChatLastMessage -> {
                val old = chats[o.chatId]
                if (old != null) {
                    chats[o.chatId] = old.copy(
                        lastText = previewOf(o.lastMessage),
                        date = o.lastMessage?.date ?: old.date,
                    )
                }
            }

            is TdApi.UpdateChatTitle -> {
                val old = chats[o.chatId]
                if (old != null) chats[o.chatId] = old.copy(title = o.title ?: "")
            }

            is TdApi.UpdateChatReadInbox -> {
                val old = chats[o.chatId]
                if (old != null) chats[o.chatId] = old.copy(unread = o.unreadCount)
            }

            is TdApi.UpdateNewMessage ->
                onNewMessage?.invoke(o.message.chatId, toItem(o.message))

            is TdApi.UpdateMessageSendSucceeded ->
                onMessageReplaced?.invoke(o.message.chatId, o.oldMessageId, toItem(o.message))

            else -> {}
        }
    }

    private fun handleAuth(s: TdApi.AuthorizationState) {
        when (s) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> sendParams()
            is TdApi.AuthorizationStateWaitPhoneNumber -> { step = Step.PHONE; busy = false }
            is TdApi.AuthorizationStateWaitCode -> { step = Step.CODE; busy = false }
            is TdApi.AuthorizationStateWaitPassword -> { step = Step.PASSWORD; busy = false }
            is TdApi.AuthorizationStateReady -> { step = Step.READY; busy = false; error = null; onReady() }
            is TdApi.AuthorizationStateClosed -> { step = Step.CLOSED; onClosed?.invoke() }
            is TdApi.AuthorizationStateLoggingOut, is TdApi.AuthorizationStateClosing -> {}
            else -> { step = Step.UNSUPPORTED; busy = false }
        }
    }

    private fun sendParams() {
        val p = TdApi.SetTdlibParameters()
        p.databaseDirectory = File(ctx.filesDir, "td/$id").absolutePath
        p.filesDirectory = File(ctx.filesDir, "td_files/$id").absolutePath
        p.databaseEncryptionKey = ByteArray(0)
        p.useFileDatabase = true
        p.useChatInfoDatabase = true
        p.useMessageDatabase = true
        p.useSecretChats = false
        p.apiId = BuildConfig.TG_API_ID
        p.apiHash = BuildConfig.TG_API_HASH
        p.systemLanguageCode = "en"
        p.deviceModel = Build.MODEL ?: "Android"
        p.systemVersion = Build.VERSION.RELEASE ?: ""
        p.applicationVersion = "1.0"
        send(p)
    }

    private fun onReady() {
        send(TdApi.GetMe()) { r ->
            if (r is TdApi.User) {
                name = ((r.firstName ?: "") + " " + (r.lastName ?: "")).trim()
                val ph = r.phoneNumber ?: ""
                phone = if (ph.isNotEmpty()) "+$ph" else ""
            }
        }
        val lc = TdApi.LoadChats()
        lc.chatList = TdApi.ChatListMain()
        lc.limit = 100
        send(lc)
    }

    // ---------- লগইন ----------

    fun submitPhone(number: String) {
        busy = true
        error = null
        val f = TdApi.SetAuthenticationPhoneNumber()
        f.phoneNumber = number.trim()
        send(f)
    }

    fun submitCode(code: String) {
        busy = true
        error = null
        val f = TdApi.CheckAuthenticationCode()
        f.code = code.trim()
        send(f)
    }

    fun submitPassword(password: String) {
        busy = true
        error = null
        val f = TdApi.CheckAuthenticationPassword()
        f.password = password
        send(f)
    }

    fun logOut() { send(TdApi.LogOut()) }
    fun close() { send(TdApi.Close()) }

    // ---------- মেসেজ ----------

    fun openChat(chatId: Long, cb: (List<MessageItem>) -> Unit) {
        val o = TdApi.OpenChat()
        o.chatId = chatId
        send(o)
        loadHistory(chatId, 2, cb)
    }

    fun closeChat(chatId: Long) {
        val c = TdApi.CloseChat()
        c.chatId = chatId
        send(c)
    }

    private fun loadHistory(chatId: Long, tries: Int, cb: (List<MessageItem>) -> Unit) {
        val f = TdApi.GetChatHistory()
        f.chatId = chatId
        f.fromMessageId = 0
        f.offset = 0
        f.limit = 50
        f.onlyLocal = false
        send(f) { r ->
            if (r is TdApi.Messages) {
                val list = r.messages.map { toItem(it) }
                cb(list)

                val incoming = r.messages.filter { !it.isOutgoing }.map { it.id }.toLongArray()
                if (incoming.isNotEmpty()) {
                    val v = TdApi.ViewMessages()
                    v.chatId = chatId
                    v.messageIds = incoming
                    v.forceRead = true
                    send(v)
                }
                // প্রথমবার TDLib কম মেসেজ ফেরত দিতে পারে, তাই একবার আবার চেষ্টা
                if (list.size < 20 && tries > 1) {
                    main.postDelayed({ loadHistory(chatId, tries - 1, cb) }, 800)
                }
            }
        }
    }

    fun sendText(chatId: Long, text: String) {
        val ft = TdApi.FormattedText()
        ft.text = text
        ft.entities = arrayOf<TdApi.TextEntity>()
        val content = TdApi.InputMessageText()
        content.text = ft
        content.clearDraft = true
        val m = TdApi.SendMessage()
        m.chatId = chatId
        m.inputMessageContent = content
        send(m)
    }

    // ---------- সাহায্যকারী ----------

    private fun previewOf(m: TdApi.Message?): String =
        if (m == null) "" else contentText(m.content)

    private fun toItem(m: TdApi.Message): MessageItem =
        MessageItem(m.id, contentText(m.content), m.isOutgoing, m.date)

    private fun contentText(c: TdApi.MessageContent): String = when (c) {
        is TdApi.MessageText -> c.text.text ?: ""
        is TdApi.MessagePhoto -> "📷 " + (c.caption.text ?: "").ifEmpty { tr("ছবি", "Photo") }
        is TdApi.MessageVideo -> "🎬 " + (c.caption.text ?: "").ifEmpty { tr("ভিডিও", "Video") }
        is TdApi.MessageVoiceNote -> "🎤 " + tr("ভয়েস মেসেজ", "Voice message")
        is TdApi.MessageDocument -> "📎 " + (c.document.fileName ?: tr("ফাইল", "File"))
        is TdApi.MessageSticker -> (c.sticker.emoji ?: "") + " " + tr("স্টিকার", "Sticker")
        else -> tr("[এই ধরনের মেসেজ এখনো সাপোর্ট করে না]", "[Unsupported message]")
    }
}
