package `in`.sarthi.guide

import android.os.Handler
import android.os.Looper
import okhttp3.*
import org.json.JSONObject
import java.io.IOException

/** All session callbacks are delivered on the Android main thread. */
internal class BrainConnection(private val callback: (String, JSONObject) -> Unit) {
    private val client = sharedClient
    private val main = Handler(Looper.getMainLooper())
    private var socket: WebSocket? = null
    private var pairing: Call? = null
    @Volatile private var closed = false
    private var session = "new"

    fun connect() {
        val call = client.newCall(Request.Builder().url("http://127.0.0.1:8080/v1/pairing").build())
        pairing = call
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = deliver("offline")
            override fun onResponse(call: Call, response: Response) {
                val code = response.use { runCatching { JSONObject(it.body!!.string()).getString("pairing_code") }.getOrNull() }
                main.post {
                    if (closed) return@post
                    if (code == null) deliver("offline") else open(code)
                }
            }
        })
    }
    private fun open(code: String) {
        socket = client.newWebSocket(Request.Builder().url("ws://127.0.0.1:8080/v1/session").build(), object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                webSocket.send(envelope("new", "session.start", JSONObject().put("pairing_code", code)))
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                val message = runCatching { JSONObject(text) }.getOrNull() ?: return deliver("offline")
                main.post {
                    if (!closed) {
                        session = message.getString("session_id")
                        callback(message.getString("type"), message.getJSONObject("payload"))
                    }
                }
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = deliver("offline")
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, "Acknowledged")
            }
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = deliver("offline")
        })
    }
    private fun deliver(type: String) { main.post { if (!closed) callback(type, JSONObject()) } }
    fun send(type: String, payload: JSONObject) {
        if (socket?.send(envelope(session, type, payload)) != true) deliver("offline")
    }
    fun close() {
        closed = true
        pairing?.cancel()
        socket?.close(1000, "Stopped")
    }
    companion object {
        private val sharedClient = OkHttpClient()
        private fun envelope(id: String, type: String, data: JSONObject) = JSONObject()
            .put("version", 1).put("session_id", id).put("type", type).put("payload", data).toString()
    }
}
