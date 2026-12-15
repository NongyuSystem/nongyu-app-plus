package com.nongyu.appplus.net.model

import kotlinx.serialization.Serializable

/** `GET /friends` 单条好友记录（`internal/content/friend/handler.go`）。 */
@Serializable
data class FriendItemDto(
    val userId: Long = 0L,
    val createdAt: String = "",
)

@Serializable
data class FriendListDto(
    val items: List<FriendItemDto> = emptyList(),
    val next: String = "",
)

/** `GET /friends/requests` 单条好友申请记录。 */
@Serializable
data class FriendRequestDto(
    val id: Long = 0L,
    val fromUserId: Long = 0L,
    val toUserId: Long = 0L,
    val message: String = "",
    val status: String = "",
    val createdAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class FriendRequestListDto(
    val items: List<FriendRequestDto> = emptyList(),
    val next: String = "",
)

@Serializable
data class SendFriendRequestBody(
    val toUserId: Long,
    val message: String = "",
)

@Serializable
data class ChatLastMessageDto(
    val id: Long = 0L,
    val seq: Long = 0L,
    val senderId: Long = 0L,
    val kind: String = "",
    val body: String = "",
    val createdAt: String = "",
)

/** `GET /chat/conversations` 单条会话记录（`direct` / `group`）。 */
@Serializable
data class ChatConversationDto(
    val id: Long = 0L,
    val type: String = "",
    val title: String = "",
    val ownerId: Long = 0L,
    val lastSeq: Long = 0L,
    val lastMessageAt: String = "",
    val createdAt: String = "",
    val peerId: Long = 0L,
    val unread: Long = 0L,
    val lastMessage: ChatLastMessageDto? = null,
)

@Serializable
data class ChatConversationListDto(
    val items: List<ChatConversationDto> = emptyList(),
    val next: String = "",
)

/** `GET /social/qr/me` / `GET /chat/conversations/:id/qr` 响应。 */
@Serializable
data class QrCodeDto(
    val code: String = "",
    val expiresAt: String = "",
)

@Serializable
data class QrResolveBody(
    val code: String,
)

/** `POST /social/qr/resolve` 统一扫码解析响应。 */
@Serializable
data class QrResolveDto(
    val kind: String = "",
    val targetId: Long = 0L,
    val title: String = "",
    val avatarUrl: String = "",
    val memberCount: Int = 0,
    val isFriend: Boolean = false,
    val alreadyJoined: Boolean = false,
)

@Serializable
data class CreateGroupBody(
    val title: String,
    val memberIds: List<Long>,
)

@Serializable
data class JoinGroupBody(
    val message: String = "",
)

/** `POST /chat/conversations/:id/join` 响应（对应后端 `chat.JoinResult`）。 */
@Serializable
data class JoinGroupResultDto(
    val Status: String = "",
    val ConversationID: Long = 0L,
    val RequestID: Long = 0L,
)

/** `GET /users/search` 单条用户检索结果。 */
@Serializable
data class UserSearchItemDto(
    val userId: Long = 0L,
    val nickname: String = "",
    val avatarUrl: String = "",
    val isFriend: Boolean = false,
)

@Serializable
data class UserSearchListDto(
    val items: List<UserSearchItemDto> = emptyList(),
)

/** `GET /chat/groups/search` 单条群聊检索结果。 */
@Serializable
data class GroupSearchItemDto(
    val groupId: Long = 0L,
    val title: String = "",
    val memberCount: Int = 0,
    val isMember: Boolean = false,
)

@Serializable
data class GroupSearchListDto(
    val items: List<GroupSearchItemDto> = emptyList(),
)

/** `{"ok": true}` 通用确认响应。 */
@Serializable
data class OkAckDto(
    val ok: Boolean = false,
)

/** `POST /friends/requests` 响应：`{"data": requestView, "autoAccepted": bool}`。 */
@Serializable
data class SendFriendRequestResponseDto(
    val data: FriendRequestDto? = null,
    val autoAccepted: Boolean = false,
)

/** `accept` / `reject` / `cancel` 好友申请响应：`{"data": requestView}`。 */
@Serializable
data class FriendRequestEnvelopeDto(
    val data: FriendRequestDto? = null,
)

@Serializable
data class OpenDirectBody(
    val peerId: Long,
)

@Serializable
data class ChatMemberIdsBody(
    val userIds: List<Long>,
)

@Serializable
data class ChatMemberDto(
    val userId: Long = 0L,
    val role: String = "",
    val joinedAt: String = "",
    val mutedUntil: String = "",
)

@Serializable
data class ChatConversationDetailDto(
    val id: Long = 0L,
    val type: String = "",
    val title: String = "",
    val notice: String = "",
    val ownerId: Long = 0L,
    val joinPolicy: String = "",
    val searchable: Boolean = true,
    val mutedUntil: String = "",
    val lastSeq: Long = 0L,
    val lastMessageAt: String = "",
    val createdAt: String = "",
    val peerId: Long = 0L,
    val unread: Long = 0L,
    val members: List<ChatMemberDto> = emptyList(),
)

@Serializable
data class ChatMessageDto(
    val id: Long = 0L,
    val conversationId: Long = 0L,
    val seq: Long = 0L,
    val senderId: Long = 0L,
    val kind: String = "",
    val body: String = "",
    val recalled: Boolean = false,
    val createdAt: String = "",
)

@Serializable
data class ChatMessageListDto(
    val items: List<ChatMessageDto> = emptyList(),
)

@Serializable
data class ChatUnreadCountDto(
    val count: Long = 0L,
)

@Serializable
data class ChatAttachmentDto(
    val key: String = "",
    val url: String = "",
)

@Serializable
data class SetJoinPolicyBody(
    val joinPolicy: String,
)

@Serializable
data class SetJoinPolicyResponseDto(
    val joinPolicy: String = "",
)

@Serializable
data class JoinRequestItemDto(
    val id: Long = 0L,
    val conversationId: Long = 0L,
    val applicantId: Long = 0L,
    val message: String = "",
    val status: String = "",
    val handledBy: Long = 0L,
    val createdAt: String = "",
    val updatedAt: String = "",
)

@Serializable
data class JoinRequestListDto(
    val items: List<JoinRequestItemDto> = emptyList(),
)

@Serializable
data class SetMemberRoleBody(
    val role: String,
)

@Serializable
data class SetMemberRoleResponseDto(
    val ok: Boolean = false,
    val role: String = "",
)

@Serializable
data class TransferOwnerBody(
    val targetId: Long,
)

@Serializable
data class TransferOwnerResponseDto(
    val ok: Boolean = false,
    val ownerId: Long = 0L,
)

@Serializable
data class MuteMinutesBody(
    val minutes: Int,
)

@Serializable
data class MuteResponseDto(
    val ok: Boolean = false,
    val mutedUntil: String = "",
)

@Serializable
data class PatchGroupInfoBody(
    val title: String? = null,
    val notice: String? = null,
)

@Serializable
data class SetGroupSearchableBody(
    val searchable: Boolean,
)

@Serializable
data class SetGroupSearchableResponseDto(
    val searchable: Boolean = true,
)

/** `GET /users/:id/nongyu` 中的公开帖互动统计（不含匿名帖）。 */
@Serializable
data class PublicStatsDto(
    val postCount: Int = 0,
    val clickCount: Int = 0,
    val likeCount: Int = 0,
    val favoriteCount: Int = 0,
)

/** `GET /users/:id/nongyu` 公开农屿资料响应。 */
@Serializable
data class PublicProfileDto(
    val anonymous: Boolean = false,
    val userId: Long? = null,
    val nickname: String = "",
    val coverUrl: String = "",
    val badge: String = "",
    val avatarUrl: String = "",
    val publicTags: List<String> = emptyList(),
    val isFriend: Boolean = false,
    val college: String = "",
    val major: String = "",
    val className: String = "",
    val grade: String = "",
    val gender: String = "",
    val nation: String = "",
    val politicalStatus: String = "",
    val studyDuration: String = "",
    val specialty: String = "",
    val qq: String = "",
    val stats: PublicStatsDto? = null,
)
