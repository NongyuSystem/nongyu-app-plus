package com.nongyu.appplus.net.api

import com.nongyu.appplus.net.model.ChatAttachmentDto
import com.nongyu.appplus.net.model.ChatConversationDetailDto
import com.nongyu.appplus.net.model.ChatConversationDto
import com.nongyu.appplus.net.model.ChatConversationListDto
import com.nongyu.appplus.net.model.ChatMemberIdsBody
import com.nongyu.appplus.net.model.ChatMessageListDto
import com.nongyu.appplus.net.model.ChatUnreadCountDto
import com.nongyu.appplus.net.model.CreateGroupBody
import com.nongyu.appplus.net.model.FriendListDto
import com.nongyu.appplus.net.model.FriendRequestEnvelopeDto
import com.nongyu.appplus.net.model.FriendRequestListDto
import com.nongyu.appplus.net.model.GroupSearchListDto
import com.nongyu.appplus.net.model.JoinGroupBody
import com.nongyu.appplus.net.model.JoinGroupResultDto
import com.nongyu.appplus.net.model.JoinRequestItemDto
import com.nongyu.appplus.net.model.JoinRequestListDto
import com.nongyu.appplus.net.model.MuteMinutesBody
import com.nongyu.appplus.net.model.MuteResponseDto
import com.nongyu.appplus.net.model.OkAckDto
import com.nongyu.appplus.net.model.OpenDirectBody
import com.nongyu.appplus.net.model.PatchGroupInfoBody
import com.nongyu.appplus.net.model.PublicProfileDto
import com.nongyu.appplus.net.model.QrCodeDto
import com.nongyu.appplus.net.model.QrResolveBody
import com.nongyu.appplus.net.model.QrResolveDto
import com.nongyu.appplus.net.model.SendFriendRequestBody
import com.nongyu.appplus.net.model.SendFriendRequestResponseDto
import com.nongyu.appplus.net.model.SetGroupSearchableBody
import com.nongyu.appplus.net.model.SetGroupSearchableResponseDto
import com.nongyu.appplus.net.model.SetJoinPolicyBody
import com.nongyu.appplus.net.model.SetJoinPolicyResponseDto
import com.nongyu.appplus.net.model.SetMemberRoleBody
import com.nongyu.appplus.net.model.SetMemberRoleResponseDto
import com.nongyu.appplus.net.model.StatusOkDto
import com.nongyu.appplus.net.model.TransferOwnerBody
import com.nongyu.appplus.net.model.TransferOwnerResponseDto
import com.nongyu.appplus.net.model.UserSearchListDto
import okhttp3.MultipartBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 好友、群聊会话、二维码与社交检索接口
 * （后端 `internal/content/friend/`、`internal/content/chat/`、`internal/content/qr/`、`internal/identity/user/search.go`）。
 * 全部需要 Bearer。
 */
interface SocialApi {

    @GET("friends")
    suspend fun listFriends(
        @Query("limit") limit: Int = 100,
    ): Response<FriendListDto>

    @DELETE("friends/{userId}")
    suspend fun removeFriend(@Path("userId") userId: Long): Response<StatusOkDto>

    @GET("friends/blocks")
    suspend fun listBlocks(
        @Query("cursor") cursor: String? = null,
        @Query("limit") limit: Int = 50,
    ): Response<FriendListDto>

    @PUT("friends/blocks/{userId}")
    suspend fun blockUser(@Path("userId") userId: Long): Response<StatusOkDto>

    @DELETE("friends/blocks/{userId}")
    suspend fun unblockUser(@Path("userId") userId: Long): Response<StatusOkDto>

    @GET("friends/requests")
    suspend fun listFriendRequests(
        @Query("direction") direction: String? = null,
        @Query("status") status: String? = null,
        @Query("limit") limit: Int = 50,
    ): Response<FriendRequestListDto>

    @POST("friends/requests")
    suspend fun sendFriendRequest(
        @Body body: SendFriendRequestBody,
    ): Response<SendFriendRequestResponseDto>

    @POST("friends/requests/{id}/accept")
    suspend fun acceptFriendRequest(@Path("id") id: Long): Response<FriendRequestEnvelopeDto>

    @POST("friends/requests/{id}/reject")
    suspend fun rejectFriendRequest(@Path("id") id: Long): Response<FriendRequestEnvelopeDto>

    @DELETE("friends/requests/{id}")
    suspend fun cancelFriendRequest(@Path("id") id: Long): Response<FriendRequestEnvelopeDto>

    @Multipart
    @POST("chat/attachments")
    suspend fun uploadChatAttachment(@Part file: MultipartBody.Part): Response<ChatAttachmentDto>

    @POST("chat/conversations/direct")
    suspend fun openDirectConversation(
        @Body body: OpenDirectBody,
    ): Response<ChatConversationDto>

    @POST("chat/conversations/group")
    suspend fun createGroup(
        @Body body: CreateGroupBody,
    ): Response<ChatConversationDto>

    @GET("chat/conversations")
    suspend fun listConversations(
        @Query("limit") limit: Int = 100,
    ): Response<ChatConversationListDto>

    @GET("chat/conversations/{id}")
    suspend fun getConversation(
        @Path("id") conversationId: Long,
    ): Response<ChatConversationDetailDto>

    @POST("chat/conversations/{id}/members")
    suspend fun addGroupMembers(
        @Path("id") conversationId: Long,
        @Body body: ChatMemberIdsBody,
    ): Response<ChatConversationDetailDto>

    @DELETE("chat/conversations/{id}/members/{userId}")
    suspend fun removeGroupMember(
        @Path("id") conversationId: Long,
        @Path("userId") userId: Long,
    ): Response<StatusOkDto>

    @GET("chat/conversations/{id}/messages")
    suspend fun listConversationMessages(
        @Path("id") conversationId: Long,
        @Query("afterSeq") afterSeq: Long? = null,
        @Query("beforeSeq") beforeSeq: Long? = null,
        @Query("limit") limit: Int = 50,
    ): Response<ChatMessageListDto>

    @GET("chat/unread-count")
    suspend fun getChatUnreadCount(): Response<ChatUnreadCountDto>

    @GET("chat/conversations/{id}/qr")
    suspend fun getGroupQr(
        @Path("id") conversationId: Long,
        @Query("refresh") refresh: Boolean = false,
    ): Response<QrCodeDto>

    @POST("chat/conversations/{id}/join")
    suspend fun joinGroup(
        @Path("id") conversationId: Long,
        @Body body: JoinGroupBody = JoinGroupBody(),
    ): Response<JoinGroupResultDto>

    @PATCH("chat/conversations/{id}/join-policy")
    suspend fun setGroupJoinPolicy(
        @Path("id") conversationId: Long,
        @Body body: SetJoinPolicyBody,
    ): Response<SetJoinPolicyResponseDto>

    @GET("chat/join-requests")
    suspend fun listJoinRequests(
        @Query("conversationId") conversationId: Long? = null,
        @Query("status") status: String? = null,
    ): Response<JoinRequestListDto>

    @POST("chat/join-requests/{id}/accept")
    suspend fun acceptJoinRequest(@Path("id") id: Long): Response<JoinRequestItemDto>

    @POST("chat/join-requests/{id}/reject")
    suspend fun rejectJoinRequest(@Path("id") id: Long): Response<JoinRequestItemDto>

    @DELETE("chat/join-requests/{id}")
    suspend fun cancelJoinRequest(@Path("id") id: Long): Response<OkAckDto>

    @PUT("chat/conversations/{id}/members/{userId}/role")
    suspend fun setGroupMemberRole(
        @Path("id") conversationId: Long,
        @Path("userId") userId: Long,
        @Body body: SetMemberRoleBody,
    ): Response<SetMemberRoleResponseDto>

    @POST("chat/conversations/{id}/transfer-owner")
    suspend fun transferGroupOwner(
        @Path("id") conversationId: Long,
        @Body body: TransferOwnerBody,
    ): Response<TransferOwnerResponseDto>

    @PUT("chat/conversations/{id}/mute")
    suspend fun muteGroup(
        @Path("id") conversationId: Long,
        @Body body: MuteMinutesBody,
    ): Response<MuteResponseDto>

    @PUT("chat/conversations/{id}/members/{userId}/mute")
    suspend fun muteGroupMember(
        @Path("id") conversationId: Long,
        @Path("userId") userId: Long,
        @Body body: MuteMinutesBody,
    ): Response<MuteResponseDto>

    @DELETE("chat/conversations/{id}")
    suspend fun disbandGroup(@Path("id") conversationId: Long): Response<OkAckDto>

    @PATCH("chat/conversations/{id}")
    suspend fun patchGroupInfo(
        @Path("id") conversationId: Long,
        @Body body: PatchGroupInfoBody,
    ): Response<OkAckDto>

    @PUT("chat/conversations/{id}/searchable")
    suspend fun setGroupSearchable(
        @Path("id") conversationId: Long,
        @Body body: SetGroupSearchableBody,
    ): Response<SetGroupSearchableResponseDto>

    @GET("social/qr/me")
    suspend fun getMyQr(): Response<QrCodeDto>

    @DELETE("social/qr/me")
    suspend fun revokeMyQr(): Response<OkAckDto>

    @POST("social/qr/resolve")
    suspend fun resolveQr(
        @Body body: QrResolveBody,
    ): Response<QrResolveDto>

    @GET("users/search")
    suspend fun searchUsers(
        @Query("q") q: String,
        @Query("limit") limit: Int = 20,
    ): Response<UserSearchListDto>

    @GET("users/{id}/nongyu")
    suspend fun getUserPublicProfile(
        @Path("id") userId: Long,
    ): Response<PublicProfileDto>

    @GET("chat/groups/search")
    suspend fun searchGroups(
        @Query("q") q: String,
        @Query("limit") limit: Int = 20,
    ): Response<GroupSearchListDto>
}
