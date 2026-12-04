package com.nongyu.appplus.admin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.admin.data.AdminRepository
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.UserDto
import com.nongyu.appplus.profile.ui.ProfileSubpageScaffold
import kotlinx.coroutines.launch

/**
 * 管理台（仅 admin 补丁包可见）。
 *
 * 布局复用个人页二级子页容器，与其它子页一致。
 * 本轮接入的能力：**按学号查用户**（`GET /identity/users/{studentNo}`）。
 * 角色校验在后端，客户端不做权限判断——查到 403 就如实显示「无权限」。
 */
@Composable
fun AdminScreen(
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val repo = remember(context) {
        AdminRepository(NetHolder.identity(context))
    }
    val colors = NongyuTheme.colors
    val cardBg = if (isNight) Color(0xFF1E2420) else colors.surface.colorCard
    val cardBorder = if (isNight) Color(0xFF2E3831) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFF2F5F3) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFFA7B5AC) else colors.surface.colorTextSecondary
    val accent = colors.brand.colorBrand

    var studentNo by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var resultText by remember { mutableStateOf<String?>(null) }
    var foundUser by remember { mutableStateOf<UserDto?>(null) }

    fun lookup() {
        val no = studentNo.trim()
        if (no.isBlank() || loading) return
        loading = true
        foundUser = null
        resultText = null
        scope.launch {
            when (val r = repo.findUser(no)) {
                is AdminRepository.Result.Success -> {
                    foundUser = r.user
                    resultText = null
                }
                AdminRepository.Result.NotFound -> resultText = "查无此学号：$no"
                AdminRepository.Result.Forbidden -> resultText = "当前账号无管理权限（后端要求 role ≥ 1）"
                is AdminRepository.Result.Failure -> resultText = r.message
            }
            loading = false
        }
    }

    ProfileSubpageScaffold(
        visible = visible,
        title = "管理台",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = onDismiss,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "版本 ${com.nongyu.appplus.BuildConfig.VERSION_NAME}",
                color = accent,
                fontSize = (11f * uiScale).sp,
                fontWeight = FontWeight.Medium,
            )

            // ── 按学号查用户 ───────────────────────────────
            Text(
                text = "按学号查用户",
                color = titleColor,
                fontSize = (15f * uiScale).sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "仅返回公开画像（不含身份证 / 家庭住址）",
                color = subColor,
                fontSize = (11f * uiScale).sp,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    if (studentNo.isEmpty()) {
                        Text(
                            text = "输入学号",
                            color = subColor,
                            fontSize = (13f * uiScale).sp,
                        )
                    }
                    BasicTextField(
                        value = studentNo,
                        onValueChange = { studentNo = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = titleColor,
                            fontSize = (13f * uiScale).sp,
                        ),
                        cursorBrush = SolidColor(accent),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Search,
                        ),
                        keyboardActions = KeyboardActions(onSearch = { lookup() }),
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (loading) cardBorder else accent)
                        .clickable(enabled = !loading) { lookup() }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = if (loading) "查询中" else "查询",
                        color = Color.White,
                        fontSize = (13f * uiScale).sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            resultText?.let { msg ->
                Text(
                    text = msg,
                    color = accent,
                    fontSize = (12f * uiScale).sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(10.dp))
                        .padding(12.dp),
                )
            }

            foundUser?.let { user ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = user.name ?: "（无姓名）",
                        color = titleColor,
                        fontSize = (15f * uiScale).sp,
                        fontWeight = FontWeight.Bold,
                    )
                    userField("学号", user.studentNo, subColor, titleColor, uiScale)
                    userField("昵称", user.nickname, subColor, titleColor, uiScale)
                    userField("学院", user.college, subColor, titleColor, uiScale)
                    userField("专业", user.major, subColor, titleColor, uiScale)
                    userField("班级", user.className, subColor, titleColor, uiScale)
                    userField("年级", user.grade, subColor, titleColor, uiScale)
                }
            }
        }
    }
}

@Composable
private fun userField(
    label: String,
    value: String?,
    subColor: Color,
    titleColor: Color,
    uiScale: Float,
) {
    if (value.isNullOrBlank()) return
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            color = subColor,
            fontSize = (12f * uiScale).sp,
            modifier = Modifier.size(width = (48f * uiScale).dp, height = (16f * uiScale).dp),
        )
        Text(text = value, color = titleColor, fontSize = (12f * uiScale).sp)
    }
}
