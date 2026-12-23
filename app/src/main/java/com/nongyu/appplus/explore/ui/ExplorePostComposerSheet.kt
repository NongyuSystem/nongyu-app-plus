package com.nongyu.appplus.explore.ui

import com.nongyu.appplus.profile.data.AvatarImageLoader
import android.net.Uri
import android.text.method.LinkMovementMethod
import android.widget.TextView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.text.HtmlCompat
import com.nongyu.appplus.R
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.explore.data.ExplorePostDraft
import com.nongyu.appplus.explore.data.ExplorePostDraftStore
import com.nongyu.appplus.explore.logic.ExploreMarkdownHtmlLogic
import com.nongyu.appplus.explore.logic.ExplorePostLogic
import com.nongyu.appplus.explore.logic.PostDetailFieldSpec
import com.nongyu.appplus.explore.logic.PostDetailFieldType
import com.nongyu.appplus.explore.logic.PostTypeSpec
import com.nongyu.appplus.explore.model.ExplorePostBoard
import com.nongyu.appplus.net.NetHolder
import com.nongyu.appplus.net.model.CreatePostRequest
import com.nongyu.appplus.net.model.NetJson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File

/**
 * 探索页发帖编辑器：
 * - 上方栏：标题 + 选封面 + 选帖子类型；
 * - 中间：按帖子类型字段规范动态生成的配置区；
 * - 下方：支持 Markdown + HTML 混编的长编辑区（支持本地多图）；
 * - 下滑吸顶：上方栏滑出时变为顶部常驻缩略栏，并同步出现编辑工具栏；
 * - 右上角：预览 / 源码切换图标 + 关闭图标；
 * - 底部（导航栏之上）：左下角「发布」+ 右侧较小「保存」按钮（本地保存含多图）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExplorePostComposerSheet(
    uiScale: Float,
    isNight: Boolean,
    onDismiss: () -> Unit,
    onPublished: () -> Unit,
    bottomPaddingDp: Int = 96,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val colors = NongyuTheme.colors
    val accent = colors.brand.colorBrand
    val bg = if (isNight) Color(0xFF101914) else Color(0xFFF4F7F5)
    val cardBg = if (isNight) Color(0xFF1B241F) else colors.surface.colorCard
    val cardBorder = if (isNight) Color(0xFF2E3831) else colors.surface.colorOutline
    val inputBg = if (isNight) Color(0xFF222E27) else Color(0xFFEEF3F0)
    val titleColor = if (isNight) Color(0xFFF2F5F3) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFFA7B5AC) else colors.surface.colorTextSecondary

    var typeSpecs by remember { mutableStateOf(ExplorePostLogic.defaultTypeSpecs()) }
    var selectedBoardCode by remember { mutableStateOf(ExplorePostBoard.COURTYARD.wireCode) }
    var title by remember { mutableStateOf("") }
    var bodyField by remember { mutableStateOf(TextFieldValue("")) }
    var detailValues by remember { mutableStateOf<Map<String, String>>(mapOf("rating" to "5")) }
    var coverLocalPath by remember { mutableStateOf<String?>(null) }
    var localImagePaths by remember { mutableStateOf<List<String>>(emptyList()) }
    var isPreviewMode by remember { mutableStateOf(false) }
    var isSubmitting by remember { mutableStateOf(false) }
    var isSavingDraft by remember { mutableStateOf(false) }
    var topSectionHeightPx by remember { mutableIntStateOf(320) }
    var extraEditorDp by remember { mutableFloatStateOf(0f) }

    val activeTypeSpec = remember(typeSpecs, selectedBoardCode) {
        typeSpecs.firstOrNull { it.code == selectedBoardCode }
            ?: typeSpecs.firstOrNull()
            ?: PostTypeSpec(code = selectedBoardCode, name = selectedBoardCode)
    }

    // 从后端 GET /posts/type-rules 拉取发帖类型与字段规则（含中文映射）
    LaunchedEffect(Unit) {
        val remote = withContext(Dispatchers.IO) {
            runCatching {
                val resp = NetHolder.posts(context).typeRules()
                if (!resp.isSuccessful) return@runCatching null
                resp.body()?.items
                    .orEmpty()
                    .sortedWith(compareBy({ it.sortOrder }, { it.code }))
                    .map { dto ->
                        PostTypeSpec(
                            code = dto.code,
                            name = dto.name.ifBlank { dto.code },
                            fields = dto.fields.map { f ->
                                val fType = ExplorePostLogic.parseFieldType(
                                    f.valueType,
                                    f.minValue,
                                    f.maxValue,
                                )
                                PostDetailFieldSpec(
                                    field = f.field,
                                    valueType = fType,
                                    required = f.required,
                                    label = f.label.ifBlank { f.field },
                                    placeholder = "请输入${f.label.ifBlank { f.field }}",
                                    minLen = f.minLen,
                                    maxLen = f.maxLen,
                                    minInt = f.minValue?.toInt() ?: 1,
                                    maxInt = f.maxValue?.toInt() ?: 5,
                                    minValue = f.minValue,
                                    maxValue = f.maxValue,
                                )
                            },
                        )
                    }
                    .takeIf { it.isNotEmpty() }
            }.getOrNull()
        }
        if (remote != null) {
            typeSpecs = remote
            if (remote.none { it.code == selectedBoardCode }) {
                selectedBoardCode = remote.first().code
            }
        }
    }

    // 无限下滑：滚动接近底部时自动延展编辑区高度，不出现硬边界阻断下滑
    LaunchedEffect(Unit) {
        snapshotFlow { scrollState.value to scrollState.maxValue }
            .collect { (cur, maxVal) ->
                if (maxVal > 0 && cur >= maxVal - 140) {
                    extraEditorDp += 280f
                }
            }
    }

    // 首次进入自动恢复本地草稿
    LaunchedEffect(Unit) {
        ExplorePostDraftStore.load(context)?.let { draft ->
            if (draft.boardWire.isNotBlank()) selectedBoardCode = draft.boardWire
            title = draft.title
            bodyField = TextFieldValue(draft.body, TextRange(draft.body.length))
            if (draft.detailValues.isNotEmpty()) detailValues = draft.detailValues
            coverLocalPath = draft.coverLocalPath?.takeIf { File(it).isFile }
            localImagePaths = draft.localImagePaths.filter { File(it).isFile }
        }
    }

    val isCollapsedSticky by remember {
        derivedStateOf { scrollState.value > (topSectionHeightPx * 0.72f).toInt().coerceAtLeast(120) }
    }

    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val savedPath = ExplorePostDraftStore.copyPickedImageToLocal(context, uri, "cover")
            if (savedPath != null) {
                coverLocalPath = savedPath
                showTextToast(context, "已选封面", uiScale = uiScale)
            } else {
                showTextToast(context, "读取封面失败", uiScale = uiScale)
            }
        }
    }

    val bodyImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents(),
    ) { uris: List<Uri> ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch {
            val added = ArrayList<String>(uris.size)
            for (u in uris) {
                ExplorePostDraftStore.copyPickedImageToLocal(context, u, "img")?.let { added += it }
            }
            if (added.isNotEmpty()) {
                localImagePaths = localImagePaths + added
                showTextToast(context, "已本地保存 ${added.size} 张图片", uiScale = uiScale)
            }
        }
    }

    val insertEditorSnippet: (String) -> Unit = { snippet ->
        val cur = bodyField.text
        val sel = bodyField.selection
        val start = sel.start.coerceIn(0, cur.length)
        val end = sel.end.coerceIn(start, cur.length)
        val nextText = cur.substring(0, start) + snippet + cur.substring(end)
        val cursor = start + snippet.length
        bodyField = TextFieldValue(nextText, TextRange(cursor))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg),
    ) {
        // 顶部常驻操作栏：标题 + 右上角关闭图标（XML 矢量图）
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardBg)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "发布新动态",
                color = titleColor,
                fontSize = (18f * uiScale).sp,
                fontWeight = FontWeight.Bold,
            )
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(inputBg)
                    .border(1.dp, cardBorder, CircleShape)
                    .clickable(enabled = !isSubmitting) { onDismiss() },
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_composer_close),
                    contentDescription = "关闭",
                    colorFilter = ColorFilter.tint(titleColor),
                    modifier = Modifier.size(17.dp),
                )
            }
        }

        // 中间主滚动区 + 吸顶缩略栏/工具栏浮层 + 左下角圆形操作按钮
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
            // 1. 上方栏：封面在左 + 标题在右 + 下方选帖子类型
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { if (it.height > 0) topSectionHeightPx = it.height }
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // 左侧：封面选图
                    val coverBmp = remember(coverLocalPath) { loadLocalBitmap(coverLocalPath) }
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(inputBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                            .clickable { coverPicker.launch("image/*") },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (coverBmp != null) {
                            Image(
                                bitmap = coverBmp,
                                contentDescription = "封面图",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xAA000000))
                                    .clickable { coverLocalPath = null },
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    painter = painterResource(R.drawable.ic_composer_close),
                                    contentDescription = "移除封面",
                                    colorFilter = ColorFilter.tint(Color.White),
                                    modifier = Modifier.size(10.dp),
                                )
                            }
                        } else {
                            Image(
                                painter = painterResource(R.drawable.ic_composer_cover),
                                contentDescription = "选择封面",
                                colorFilter = ColorFilter.tint(subColor),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }

                    // 右侧：标题输入
                    Box(modifier = Modifier.weight(1f)) {
                        ComposerFieldBox(
                            label = "标题 *",
                            value = title,
                            onValueChange = { title = it },
                            placeholder = "一句话概括你想分享的内容",
                            uiScale = uiScale,
                            inputBg = inputBg,
                            cardBorder = cardBorder,
                            titleColor = titleColor,
                            subColor = subColor,
                            accent = accent,
                        )
                    }
                }

                // 选帖子类型
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        text = "帖子类型",
                        color = subColor,
                        fontSize = (12f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        typeSpecs.forEach { item ->
                            val active = item.code == activeTypeSpec.code
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) accent else inputBg)
                                    .clickable { selectedBoardCode = item.code }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            ) {
                                Text(
                                    text = item.name,
                                    color = if (active) Color.White else titleColor,
                                    fontSize = (12.5f * uiScale).sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            // 2. 中间：按字段类型动态渲染的配置区（无相关配置时直接隐藏本栏）
            val specs = activeTypeSpec.fields
            if (specs.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(cardBg)
                        .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "${activeTypeSpec.name} · 相关配置",
                        color = subColor,
                        fontSize = (12f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    specs.forEach { spec ->
                        when (spec.valueType) {
                            PostDetailFieldType.STRING, PostDetailFieldType.NUMBER -> {
                                val label = if (spec.required) "${spec.label} *" else spec.label
                                ComposerFieldBox(
                                    label = label,
                                    value = detailValues[spec.field].orEmpty(),
                                    onValueChange = { v -> detailValues = detailValues + (spec.field to v) },
                                    placeholder = spec.placeholder,
                                    uiScale = uiScale,
                                    inputBg = inputBg,
                                    cardBorder = cardBorder,
                                    titleColor = titleColor,
                                    subColor = subColor,
                                    accent = accent,
                                )
                            }
                            PostDetailFieldType.INT_RATING -> {
                                val curRating = detailValues[spec.field]?.toIntOrNull() ?: spec.maxInt
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = spec.label,
                                        color = subColor,
                                        fontSize = (12f * uiScale).sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    (spec.minInt..spec.maxInt).forEach { star ->
                                        val selected = star <= curRating
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (selected) accent.copy(alpha = 0.14f) else inputBg)
                                                .clickable { detailValues = detailValues + (spec.field to star.toString()) }
                                                .padding(horizontal = 10.dp, vertical = 5.dp),
                                        ) {
                                            Text(
                                                text = "${star}星",
                                                color = if (selected) accent else subColor,
                                                fontSize = (12f * uiScale).sp,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        }
                                    }
                                }
                            }
                            PostDetailFieldType.BOOL -> {
                                val on = detailValues[spec.field] == "true"
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(inputBg)
                                        .clickable { detailValues = detailValues + (spec.field to (!on).toString()) }
                                        .padding(horizontal = 12.dp, vertical = 9.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(text = spec.label, color = titleColor, fontSize = (12.5f * uiScale).sp)
                                    Text(
                                        text = if (on) "开启" else "关闭",
                                        color = if (on) accent else subColor,
                                        fontSize = (12f * uiScale).sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3. 最下方：Markdown + HTML 混编编辑区 / 实时预览区（可一直下滑）
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isPreviewMode) "渲染预览" else "正文编辑",
                        color = titleColor,
                        fontSize = (13f * uiScale).sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "支持 Markdown + HTML 混编",
                            color = subColor.copy(alpha = 0.72f),
                            fontSize = (10.5f * uiScale).sp,
                        )
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(if (isPreviewMode) accent else inputBg)
                                .border(1.dp, if (isPreviewMode) accent else cardBorder, CircleShape)
                                .clickable { isPreviewMode = !isPreviewMode },
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(
                                painter = painterResource(
                                    if (isPreviewMode) R.drawable.ic_composer_code else R.drawable.ic_composer_preview,
                                ),
                                contentDescription = if (isPreviewMode) "切回源码" else "预览",
                                colorFilter = ColorFilter.tint(if (isPreviewMode) Color.White else titleColor),
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }

                // 已选本地多图预览条（置于编辑区上方，不阻断编辑区无限下滑）
                if (localImagePaths.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        localImagePaths.forEachIndexed { idx, path ->
                            val bmp = remember(path) { loadLocalBitmap(path) }
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(inputBg)
                                    .border(1.dp, cardBorder, RoundedCornerShape(10.dp)),
                            ) {
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = "本地图片 ${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(3.dp)
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xAA000000))
                                        .clickable {
                                            localImagePaths = localImagePaths.filterIndexed { i, _ -> i != idx }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Image(
                                        painter = painterResource(R.drawable.ic_composer_close),
                                        contentDescription = "移除图片",
                                        colorFilter = ColorFilter.tint(Color.White),
                                        modifier = Modifier.size(10.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                if (isPreviewMode) {
                    val previewHtml = remember(bodyField.text) {
                        ExploreMarkdownHtmlLogic.toPreviewHtml(bodyField.text)
                    }
                    val textArgb = titleColor.toArgb()
                    val linkArgb = accent.toArgb()
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = (780f + extraEditorDp).dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(inputBg)
                            .padding(14.dp),
                    ) {
                        AndroidView(
                            factory = { ctx ->
                                TextView(ctx).apply {
                                    textSize = 14.5f * uiScale
                                    setLineSpacing(6f, 1.15f)
                                    movementMethod = LinkMovementMethod.getInstance()
                                }
                            },
                            update = { tv ->
                                tv.setTextColor(textArgb)
                                tv.setLinkTextColor(linkArgb)
                                tv.text = HtmlCompat.fromHtml(previewHtml, HtmlCompat.FROM_HTML_MODE_COMPACT)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    val editorFocusRequester = remember { FocusRequester() }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = (780f + extraEditorDp).dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(inputBg)
                            .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { editorFocusRequester.requestFocus() }
                            .padding(12.dp),
                        contentAlignment = Alignment.TopStart,
                    ) {
                        if (bodyField.text.isEmpty()) {
                            Text(
                                text = "输入正文，支持 # 标题、**加粗**、- 列表与 HTML 标签混编...",
                                color = subColor.copy(alpha = 0.65f),
                                fontSize = (13f * uiScale).sp,
                                lineHeight = (20f * uiScale).sp,
                            )
                        }
                        BasicTextField(
                            value = bodyField,
                            onValueChange = { bodyField = it },
                            cursorBrush = SolidColor(accent),
                            textStyle = TextStyle(
                                color = titleColor,
                                fontSize = (13.5f * uiScale).sp,
                                lineHeight = (21f * uiScale).sp,
                                fontFamily = FontFamily.Monospace,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(editorFocusRequester),
                        )
                    }
                }
            }
            }

            // 上方栏滑出后：浮层形式的常驻缩略栏 + 编辑工具栏（不占位，回滑无空白跳变）
            Box(modifier = Modifier.align(Alignment.TopCenter)) {
                androidx.compose.animation.AnimatedVisibility(
                    visible = isCollapsedSticky,
                    enter = fadeIn(animationSpec = androidx.compose.animation.core.tween(160)) +
                        slideInVertically(animationSpec = androidx.compose.animation.core.tween(160)) { -it },
                    exit = fadeOut(animationSpec = androidx.compose.animation.core.tween(120)) +
                        slideOutVertically(animationSpec = androidx.compose.animation.core.tween(120)) { -it },
                ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(cardBg)
                        .border(0.5.dp, cardBorder),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { scope.launch { scrollState.animateScrollTo(0) } }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        ) {
                            Text(
                                text = activeTypeSpec.name,
                                color = accent,
                                fontSize = (11f * uiScale).sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(
                            text = title.trim().ifEmpty { "未填写标题" },
                            color = titleColor,
                            fontSize = (13f * uiScale).sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (coverLocalPath != null) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(inputBg)
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    text = "已选封面",
                                    color = subColor,
                                    fontSize = (10.5f * uiScale).sp,
                                )
                            }
                        }
                    }

                    if (!isPreviewMode) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(inputBg.copy(alpha = 0.72f))
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            ToolbarIconBtn(R.drawable.ic_composer_bold, "加粗", titleColor, cardBg) {
                                insertEditorSnippet("**粗体**")
                            }
                            ToolbarIconBtn(R.drawable.ic_composer_italic, "斜体", titleColor, cardBg) {
                                insertEditorSnippet("*斜体*")
                            }
                            ToolbarIconBtn(R.drawable.ic_composer_heading, "标题", titleColor, cardBg) {
                                insertEditorSnippet("\n## 小标题\n")
                            }
                            ToolbarIconBtn(R.drawable.ic_composer_list, "列表", titleColor, cardBg) {
                                insertEditorSnippet("\n- 列表项")
                            }
                            ToolbarIconBtn(R.drawable.ic_composer_quote, "引用", titleColor, cardBg) {
                                insertEditorSnippet("\n> 引用内容\n")
                            }
                            ToolbarIconBtn(R.drawable.ic_composer_link, "链接", titleColor, cardBg) {
                                insertEditorSnippet("[链接文字](https://)")
                            }
                            ToolbarIconBtn(R.drawable.ic_composer_html, "HTML块", titleColor, cardBg) {
                                insertEditorSnippet("\n<p><b>HTML混排</b></p>\n")
                            }
                            ToolbarIconBtn(R.drawable.ic_composer_cover, "本地多图", accent, cardBg) {
                                bodyImagePicker.launch("image/*")
                            }
                        }
                    }
                }
                }
            }

            // 左下角圆形带边框图标按钮（位于悬浮导航栏之上，无文字）：「发布」 + 右侧小一号「保存」（底部对齐）
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 12.dp, bottom = (10 + bottomPaddingDp).dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 发布圆形按钮
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(if (isSubmitting) accent.copy(alpha = 0.55f) else accent)
                        .border(1.5.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                        .clickable(enabled = !isSubmitting) {
                            val err = ExplorePostLogic.validateFields(
                                typeSpec = activeTypeSpec,
                                title = title,
                                body = bodyField.text,
                                values = detailValues,
                            )
                            if (err != null) {
                                showTextToast(context, err, uiScale = uiScale)
                                return@clickable
                            }
                            scope.launch {
                                isSubmitting = true
                                val allLocalFiles = buildList {
                                    coverLocalPath?.let { add(it) }
                                    addAll(localImagePaths)
                                }
                                val uploadedIds = withContext(Dispatchers.IO) {
                                    allLocalFiles.mapNotNull { path ->
                                        uploadLocalFile(context, path)
                                    }
                                }
                                val req = CreatePostRequest(
                                    board = activeTypeSpec.code,
                                    title = title.trim(),
                                    body = bodyField.text.trim(),
                                    attachments = uploadedIds.takeIf { it.isNotEmpty() },
                                    detail = ExplorePostLogic.buildDetailMapFromValues(activeTypeSpec, detailValues),
                                )
                                val (ok, errMsg) = withContext(Dispatchers.IO) {
                                    val resp = runCatching { NetHolder.posts(context).create(req) }.getOrNull()
                                    if (resp?.isSuccessful == true) {
                                        true to null
                                    } else {
                                        false to NetJson.backendErrorMessage(resp)
                                    }
                                }
                                isSubmitting = false
                                if (ok) {
                                    ExplorePostDraftStore.clear(context)
                                    showTextToast(context, "发布成功", uiScale = uiScale)
                                    onPublished()
                                } else if (errMsg != null) {
                                    showTextToast(context, errMsg, uiScale = uiScale)
                                }
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_composer_send),
                        contentDescription = "发布",
                        colorFilter = ColorFilter.tint(Color.White),
                        modifier = Modifier.size(22.dp),
                    )
                }

                // 右侧稍微小一点的保存圆形按钮（保存到本地含多图）
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(cardBg)
                        .border(1.2.dp, cardBorder, CircleShape)
                        .clickable(enabled = !isSavingDraft && !isSubmitting) {
                            scope.launch {
                                isSavingDraft = true
                                val ok = ExplorePostDraftStore.save(
                                    context,
                                    ExplorePostDraft(
                                        boardWire = activeTypeSpec.code,
                                        title = title,
                                        body = bodyField.text,
                                        coverLocalPath = coverLocalPath,
                                        localImagePaths = localImagePaths,
                                        detailValues = detailValues,
                                    ),
                                )
                                isSavingDraft = false
                                showTextToast(
                                    context,
                                    if (ok) "已保存到本地（含 ${localImagePaths.size} 张图）" else "保存失败",
                                    uiScale = uiScale,
                                )
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Image(
                        painter = painterResource(R.drawable.ic_composer_save),
                        contentDescription = "保存到本地",
                        colorFilter = ColorFilter.tint(titleColor),
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ToolbarIconBtn(
    drawableRes: Int,
    desc: String,
    tint: Color,
    bg: Color,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(drawableRes),
            contentDescription = desc,
            colorFilter = ColorFilter.tint(tint),
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun ComposerFieldBox(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    uiScale: Float,
    inputBg: Color,
    cardBorder: Color,
    titleColor: Color,
    subColor: Color,
    accent: Color,
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            text = label,
            color = subColor,
            fontSize = (12f * uiScale).sp,
            fontWeight = FontWeight.SemiBold,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(inputBg)
                .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    color = subColor.copy(alpha = 0.65f),
                    fontSize = (13f * uiScale).sp,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                cursorBrush = SolidColor(accent),
                textStyle = TextStyle(
                    color = titleColor,
                    fontSize = (13f * uiScale).sp,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private fun loadLocalBitmap(path: String?): ImageBitmap? {
    if (path.isNullOrBlank()) return null
    val f = File(path)
    if (!f.isFile || f.length() <= 0L) return null
    return AvatarImageLoader.decodeSampledFile(
        f.absolutePath,
        maxPx = AvatarImageLoader.CHAT_THUMB_MAX_PX,
    )?.asImageBitmap()
}

private suspend fun uploadLocalFile(context: android.content.Context, path: String): String? {
    val file = File(path)
    if (!file.isFile || file.length() <= 0L) return null
    return runCatching {
        val bytes = file.readBytes()
        val body = bytes.toRequestBody("image/jpeg".toMediaTypeOrNull())
        val part = MultipartBody.Part.createFormData("file", file.name, body)
        val resp = NetHolder.posts(context).uploadAttachment(part)
        if (resp.isSuccessful) resp.body()?.key else null
    }.getOrNull()
}
