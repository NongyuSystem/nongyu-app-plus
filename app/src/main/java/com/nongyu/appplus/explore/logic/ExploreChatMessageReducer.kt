package com.nongyu.appplus.explore.logic

import com.nongyu.appplus.explore.model.ChatUiMessage

/**
 * 聊天消息列表的纯逻辑合并器（无 Android / Compose 依赖，可纯 JVM 单测）。
 *
 * 服务端 `Send` 会先向所有成员（含发送者）广播 `message` 事件，再回 `ack`，
 * 两者顺序存在竞态；两条都不带/带相同 `clientMsgId` 与 `id`。本合并器保证：
 * - 同一 `clientMsgId` 的 pending 与确认消息只保留一条；
 * - 同一服务端 `id` 只保留一条确认消息；
 * - 输出列表的 `key` 唯一，按 pending、seq、id 升序排列。
 */
object ExploreChatMessageReducer {

    private val order = compareBy<ChatUiMessage>({ it.pending }, { it.seq }, { it.id }, { it.key })

    /** 唯一的待确认/失败/确认消息列表规整：按 id 去重（确认优先），按 key 去重，再排序。 */
    fun normalize(items: List<ChatUiMessage>): List<ChatUiMessage> {
        val byId = LinkedHashMap<Long, ChatUiMessage>()
        val withoutId = LinkedHashMap<String, ChatUiMessage>()
        for (item in items) {
            if (item.id > 0L) {
                val old = byId[item.id]
                if (old == null) {
                    byId[item.id] = item
                } else if (!item.pending || old.pending) {
                    byId[item.id] = item
                }
            } else {
                withoutId[item.key] = item
            }
        }
        return (byId.values + withoutId.values).sortedWith(order)
    }

    /** 应用服务端广播的 message 事件：优先按 clientMsgId 命中本地条目，其次按 id 更新，绝不重复追加。 */
    fun applyMessage(current: List<ChatUiMessage>, incoming: ChatUiMessage): List<ChatUiMessage> {
        val list = current.toMutableList()
        val byClientIdx = if (incoming.clientMsgId.isNotBlank()) {
            list.indexOfFirst { it.clientMsgId == incoming.clientMsgId }
        } else {
            -1
        }
        if (byClientIdx >= 0) {
            list[byClientIdx] = incoming
            return normalize(list)
        }
        if (incoming.id > 0L) {
            val existingIdx = list.indexOfFirst { it.id == incoming.id }
            if (existingIdx >= 0) {
                list[existingIdx] = incoming
                return normalize(list)
            }
        }
        list.add(incoming)
        return normalize(list)
    }

    /**
     * 应用 ack：若已由 message 事件提前插入同一 id，则只删除对应本地条目，不再追加第二条；
     * 若 ack 先到，则把 pending（或失败条目）原地替换为 confirmed。
     */
    fun applyAck(
        current: List<ChatUiMessage>,
        clientMsgId: String,
        confirmed: ChatUiMessage,
    ): List<ChatUiMessage> {
        val list = current.toMutableList()
        val localIdx = if (clientMsgId.isNotBlank()) {
            list.indexOfFirst { it.clientMsgId == clientMsgId }
        } else {
            -1
        }
        val existingIdx = if (confirmed.id > 0L) {
            list.indexOfFirst { it.id == confirmed.id }
        } else {
            -1
        }
        if (localIdx >= 0) {
            if (existingIdx >= 0 && existingIdx != localIdx) {
                list[existingIdx] = confirmed
                list.removeAt(localIdx)
            } else {
                list[localIdx] = confirmed
            }
        } else if (existingIdx >= 0) {
            list[existingIdx] = confirmed
        } else {
            list.add(confirmed)
        }
        return normalize(list)
    }

    /** 应用 sync：按 id 合并确认消息；已被确认消息带上来的 clientMsgId 对应的 pending 要移除。 */
    fun applySync(current: List<ChatUiMessage>, incoming: List<ChatUiMessage>): List<ChatUiMessage> {
        val incomingClientIds = incoming.mapNotNull { it.clientMsgId.takeIf(String::isNotBlank) }.toSet()
        val pending = current.filter {
            it.pending && (it.clientMsgId.isBlank() || it.clientMsgId !in incomingClientIds)
        }
        val confirmed = current.filter { !it.pending && it.id > 0L } + incoming
        return normalize(confirmed + pending)
    }

    /** 撤回：按服务端消息 id 更新 recalled 与正文。 */
    fun applyRecall(current: List<ChatUiMessage>, messageId: Long): List<ChatUiMessage> =
        current.map { if (it.id == messageId) it.copy(recalled = true, body = "") else it }

    /** 发送失败：把对应 clientMsgId 的 pending 标为失败。 */
    fun applyError(current: List<ChatUiMessage>, clientMsgId: String): List<ChatUiMessage> {
        if (clientMsgId.isBlank()) return current
        return normalize(
            current.map {
                if (it.pending && it.clientMsgId == clientMsgId) {
                    it.copy(pending = false, failed = true)
                } else {
                    it
                }
            },
        )
    }

    fun appendPending(current: List<ChatUiMessage>, pending: ChatUiMessage): List<ChatUiMessage> {
        if (pending.clientMsgId.isNotBlank() &&
            current.any { !it.pending && it.id > 0L && it.clientMsgId == pending.clientMsgId }
        ) {
            return normalize(current)
        }
        return normalize(current + pending)
    }

    /** 合并本地缓存与服务端最新一页：同 id 以服务端为准，保留缓存里更早的消息。 */
    fun mergeHistory(cached: List<ChatUiMessage>, server: List<ChatUiMessage>): List<ChatUiMessage> =
        normalize(cached + server)

    /** 把服务端返回的更早一页合并进来（按 id/key 去重，保持升序）。 */
    fun prependOlder(current: List<ChatUiMessage>, older: List<ChatUiMessage>): List<ChatUiMessage> =
        normalize(older + current)

    /** 已确认消息里最小的 seq（用于 beforeSeq 翻页）；没有返回 null。 */
    fun oldestConfirmedSeq(current: List<ChatUiMessage>): Long? =
        current.asSequence()
            .filter { it.id > 0L && it.seq > 0L }
            .map { it.seq }
            .minOrNull()
}
