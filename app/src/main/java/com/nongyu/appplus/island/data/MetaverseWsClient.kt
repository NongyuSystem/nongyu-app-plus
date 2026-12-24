package com.nongyu.appplus.island.data

import android.content.Context
import com.nongyu.appplus.net.NetConfig
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.core.UrlBuilder
import com.nongyu.appplus.net.model.MetaverseChatBubbleDto
import com.nongyu.appplus.net.model.MetaverseEntityDto
import com.nongyu.appplus.net.model.NetJson
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import kotlin.math.min

internal enum class MetaverseWsState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
}

internal sealed interface MetaverseWsEvent {
    data class RoomSnapshot(
        val roomKey: String,
        val mapKey: String,
        val mapVersion: Int,
        val selfUserId: Long,
        val entities: List<MetaverseEntityDto>,
        val recentChats: List<MetaverseChatBubbleDto>,
    ) : MetaverseWsEvent

    data class UserJoined(val entity: MetaverseEntityDto) : MetaverseWsEvent
    data class UserLeft(val userId: Long, val reason: String) : MetaverseWsEvent
    data class StateBatch(val tick: Long, val entities: List<MetaverseEntityDto>) : MetaverseWsEvent
    data class AvatarChanged(val userId: Long, val avatarHash: String) : MetaverseWsEvent
    data class MapUpdate(
        val mapId: String,
        val scope: String,
        val mapVersion: Int,
        val changed: List<String>,
        val removed: List<String>,
    ) : MetaverseWsEvent

    data class Chat(val bubble: MetaverseChatBubbleDto) : MetaverseWsEvent
    data class Error(val code: String, val message: String) : MetaverseWsEvent
}

@Serializable
private data class MetaverseWsClientFrame(
    val type: String,
    val roomKey: String? = null,
    val password: String? = null,
    val seq: Long? = null,
    val state: String? = null,
    val pos: List<Double>? = null,
    val rotY: Double? = null,
    val actionId: String? = null,
    val body: String? = null,
    val clientMsgId: String? = null,
    val targetUserId: Long? = null,
)

@Serializable
private data class MetaverseWsServerFrame(
    val type: String = "",
    val roomKey: String = "",
    val mapKey: String = "",
    val mapId: String = "",
    val mapVersion: Int = 0,
    val selfUserId: Long = 0L,
    val tick: Long = 0L,
    val entities: List<MetaverseEntityDto> = emptyList(),
    val recentChats: List<MetaverseChatBubbleDto> = emptyList(),
    val entity: MetaverseEntityDto? = null,
    val userId: Long = 0L,
    val reason: String = "",
    val avatarHash: String = "",
    val scope: String = "",
    val changed: List<String> = emptyList(),
    val removed: List<String> = emptyList(),
    val body: String = "",
    val clientMsgId: String = "",
    val sentAt: String = "",
    val code: String = "",
    val message: String = "",
)

/**
 * 农屿元宇宙 WebSocket 客户端（对齐后端 `internal/metaverse/handler.go` 的 `GET /metaverse/ws`）。
 *
 * 与 `ExploreChatWsClient` 共用 `NetHolder.sharedOkHttpClient`（自动注入 Bearer 令牌）。
 */
internal class MetaverseWsClient(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(MetaverseWsState.DISCONNECTED)
    val state: StateFlow<MetaverseWsState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<MetaverseWsEvent>(extraBufferCapacity = 64)
    val events: SharedFlow<MetaverseWsEvent> = _events.asSharedFlow()

    @Volatile
    private var webSocket: WebSocket? = null

    @Volatile
    private var active = false

    @Volatile
    private var pendingJoin: Pair<String, String>? = null

    private var reconnectAttempt = 0
    private var reconnectJob: Job? = null
    private var pingJob: Job? = null

    /** 连接并（在 onOpen 后）自动发送 join 指令。 */
    fun connectAndJoin(roomKey: String, password: String = "") {
        active = true
        pendingJoin = roomKey to password
        when (_state.value) {
            MetaverseWsState.CONNECTED -> {
                sendJoin(roomKey, password)
            }
            MetaverseWsState.CONNECTING -> Unit
            MetaverseWsState.DISCONNECTED -> {
                if (reconnectJob == null) openSocket()
            }
        }
    }

    /** 主动离开房间并关闭连接。 */
    fun leaveAndDisconnect() {
        if (_state.value == MetaverseWsState.CONNECTED) {
            sendFrame(MetaverseWsClientFrame(type = "leave"))
        }
        pendingJoin = null
        active = false
        reconnectJob?.cancel()
        reconnectJob = null
        pingJob?.cancel()
        pingJob = null
        webSocket?.close(1000, "client leave")
        webSocket = null
        _state.value = MetaverseWsState.DISCONNECTED
    }

    fun sendJoin(roomKey: String, password: String = ""): Boolean =
        sendFrame(
            MetaverseWsClientFrame(
                type = "join",
                roomKey = roomKey,
                password = password.takeIf { it.isNotEmpty() },
            ),
        )

    fun sendLeave(): Boolean = sendFrame(MetaverseWsClientFrame(type = "leave"))

    fun sendChat(body: String, clientMsgId: String): Boolean =
        sendFrame(
            MetaverseWsClientFrame(
                type = "chat",
                body = body,
                clientMsgId = clientMsgId,
            ),
        )

    fun sendMove(
        seq: Long,
        state: String,
        x: Double,
        y: Double,
        z: Double,
        rotY: Double,
        actionId: String = "",
    ): Boolean = sendFrame(
        MetaverseWsClientFrame(
            type = "move",
            seq = seq,
            state = state,
            pos = listOf(x, y, z),
            rotY = rotY,
            actionId = actionId.takeIf { it.isNotEmpty() },
        ),
    )

    fun sendEmote(actionId: String): Boolean =
        sendFrame(MetaverseWsClientFrame(type = "emote", actionId = actionId))

    private fun sendFrame(frame: MetaverseWsClientFrame): Boolean {
        val ws = webSocket ?: return false
        val json = NetJson.instance.encodeToString(frame)
        return ws.send(json)
    }

    private fun buildWsUrl(): String {
        val normalized = UrlBuilder.normalize(NetConfig.BASE_URL)
        val wsBase = when {
            normalized.startsWith("https://") -> "wss://" + normalized.removePrefix("https://")
            normalized.startsWith("http://") -> "ws://" + normalized.removePrefix("http://")
            else -> normalized
        }
        return "${wsBase}metaverse/ws"
    }

    private fun openSocket() {
        if (!active) return
        _state.value = MetaverseWsState.CONNECTING
        val client = NetHolder.sharedOkHttpClient(appContext)
        val request = Request.Builder()
            .url(buildWsUrl())
            .build()

        webSocket = client.newWebSocket(
            request,
            object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    reconnectAttempt = 0
                    _state.value = MetaverseWsState.CONNECTED
                    startPingLoop()
                    pendingJoin?.let { (roomKey, password) ->
                        sendJoin(roomKey, password)
                    }
                }

                override fun onMessage(webSocket: WebSocket, text: String) {
                    handleIncoming(text)
                }

                override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                    webSocket.close(code, reason)
                }

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                    handleClosed()
                }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    handleClosed()
                }
            },
        )
    }

    private fun startPingLoop() {
        pingJob?.cancel()
        pingJob = scope.launch {
            while (active && _state.value == MetaverseWsState.CONNECTED) {
                delay(25_000L)
                sendFrame(MetaverseWsClientFrame(type = "ping"))
            }
        }
    }

    private fun handleClosed() {
        pingJob?.cancel()
        pingJob = null
        webSocket = null
        _state.value = MetaverseWsState.DISCONNECTED
        if (!active) return
        if (reconnectJob?.isActive == true) return
        reconnectJob = scope.launch {
            val delayMs = min(10_000L, 1_000L * (1L shl min(reconnectAttempt, 4)))
            reconnectAttempt++
            delay(delayMs)
            reconnectJob = null
            if (active && _state.value == MetaverseWsState.DISCONNECTED) {
                openSocket()
            }
        }
    }

    private fun handleIncoming(raw: String) {
        val frame = runCatching { NetJson.instance.decodeFromString<MetaverseWsServerFrame>(raw) }.getOrNull() ?: return
        when (frame.type) {
            "room_snapshot" -> _events.tryEmit(
                MetaverseWsEvent.RoomSnapshot(
                    roomKey = frame.roomKey,
                    mapKey = frame.mapKey,
                    mapVersion = frame.mapVersion,
                    selfUserId = frame.selfUserId,
                    entities = frame.entities,
                    recentChats = frame.recentChats,
                ),
            )
            "user_joined" -> frame.entity?.let {
                _events.tryEmit(MetaverseWsEvent.UserJoined(it))
            }
            "user_left" -> _events.tryEmit(
                MetaverseWsEvent.UserLeft(userId = frame.userId, reason = frame.reason),
            )
            "state_batch" -> _events.tryEmit(
                MetaverseWsEvent.StateBatch(tick = frame.tick, entities = frame.entities),
            )
            "avatar_changed" -> _events.tryEmit(
                MetaverseWsEvent.AvatarChanged(userId = frame.userId, avatarHash = frame.avatarHash),
            )
            "map_update" -> _events.tryEmit(
                MetaverseWsEvent.MapUpdate(
                    mapId = frame.mapId,
                    scope = frame.scope,
                    mapVersion = frame.mapVersion,
                    changed = frame.changed,
                    removed = frame.removed,
                ),
            )
            "chat" -> _events.tryEmit(
                MetaverseWsEvent.Chat(
                    MetaverseChatBubbleDto(
                        userId = frame.userId,
                        body = frame.body,
                        clientMsgId = frame.clientMsgId,
                        sentAt = frame.sentAt,
                    ),
                ),
            )
            "error" -> _events.tryEmit(
                MetaverseWsEvent.Error(code = frame.code, message = frame.message),
            )
        }
    }
}
