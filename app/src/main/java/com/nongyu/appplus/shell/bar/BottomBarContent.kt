package com.nongyu.appplus.shell.bar

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import com.nongyu.appplus.shell.geometry.shellDp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.nongyu.appplus.design.showTextToast
import com.nongyu.appplus.profile.data.DemoProfileHolder
import com.nongyu.appplus.profile.logic.ProfileFields
import com.nongyu.appplus.profile.model.ProfileFieldItem
import com.nongyu.appplus.profile.model.ProfileSnapshot
import com.nongyu.appplus.profile.ui.ProfileFieldDetailContent
import com.nongyu.appplus.shell.model.BarMode
import com.nongyu.appplus.shell.orb.OrbShellState
import com.nongyu.appplus.shell.state.ActiveContextualBar
import com.nongyu.appplus.shell.state.BarMorphState
import com.nongyu.appplus.shell.state.CourseDetailState
import com.nongyu.appplus.shell.state.ScheduleFormState
import com.nongyu.appplus.skin.NavIconKey
import com.nongyu.appplus.timetable.data.TermStartHolder
import com.nongyu.appplus.timetable.model.CourseEntry

/**
 * 底栏的**完整装配**：外壳 [MorphingBottomBar] + 五形态内容 [BottomBarContent]。
 *
 * 从 `MainShell` 抽出的参数装配，行为一行未改。壳里只剩一行调用，
 * 免得每次改动都要在壳里铺开二十多个参数。
 *
 * ⚠️ 调用方必须把它**声明在内容区与 dim 之后**（详见 `界面层.md` §8.1 A / §8.1 B）。
 */
@Composable
fun ShellBottomBar(
    barMode: BarMode,
    barMorph: BarMorphState,
    detailCourse: CourseEntry?,
    detailProfileField: ProfileFieldItem? = null,
    profileSnapshot: ProfileSnapshot? = null,
    contextualBar: ActiveContextualBar? = null,
    detailState: CourseDetailState,
    scheduleForm: ScheduleFormState,
    orbState: OrbShellState,
    inputText: String,
    uiScale: Float,
    selectedTab: Int,
    iconFillProgress: Float,
    itemColor: androidx.compose.ui.graphics.Color,
    indicatorColor: androidx.compose.ui.graphics.Color,
    iconSize: Dp,
    labelSize: TextUnit,
    iconStrokes: Map<NavIconKey, Float>,
    iconImages: Map<NavIconKey, String>,
    modifier: Modifier = Modifier,
    onInputChange: (String) -> Unit,
    onTabSelected: (Int) -> Unit,
    onCollapse: () -> Unit,
    onDismissImmediately: () -> Unit,
    onCancelCollapse: () -> Unit,
    onWeekEdit: () -> Unit,
    onLocationEdit: () -> Unit,
    onLocationNav: () -> Unit,
) {
    MorphingBottomBar(
        barMode = barMode,
        morphState = barMorph,
        horizontalPadding = shellDp(HORIZONTAL_PADDING_DP.dp),
        verticalPadding = shellDp(VERTICAL_PADDING_DP.dp),
        imeAware = barMode == BarMode.Input || (barMode == BarMode.Contextual && contextualBar?.imeAware == true),
        barAlpha = if (barMode == BarMode.Contextual) contextualBar?.barAlpha ?: 1f else 1f,
        modifier = modifier,
    ) { showing ->
        BottomBarContent(
            showing = showing,
            barMorph = barMorph,
            detailCourse = detailCourse,
            detailProfileField = detailProfileField,
            profileSnapshot = profileSnapshot,
            contextualBar = contextualBar,
            detailState = detailState,
            scheduleForm = scheduleForm,
            inputText = inputText,
            uiScale = uiScale,
            orbState = orbState,
            selectedTab = selectedTab,
            iconFillProgress = iconFillProgress,
            itemColor = itemColor,
            indicatorColor = indicatorColor,
            iconSize = iconSize,
            labelSize = labelSize,
            iconStrokes = iconStrokes,
            iconImages = iconImages,
            onInputChange = onInputChange,
            onTabSelected = onTabSelected,
            onCollapse = onCollapse,
            onDismissImmediately = onDismissImmediately,
            onCancelCollapse = onCancelCollapse,
            onWeekEdit = onWeekEdit,
            onLocationEdit = onLocationEdit,
            onLocationNav = onLocationNav,
        )
    }
}

/** 底栏左右留白（dp，乘 uiScale 后使用）。 */
private const val HORIZONTAL_PADDING_DP = 18f

/** 底栏上下留白（dp，乘 uiScale 后使用）。 */
private const val VERTICAL_PADDING_DP = 18f

/**
 * 底栏五形态的**内容分发**（`AnimatedContent` 的 body）。
 *
 * 从 `MainShell` 原样搬出，行为一行未改。搬出的只是「哪一态画哪块内容」这个 `when`；
 * 各形态的容器外壳仍在 [MorphingBottomBar]，内容本体在同目录其余文件。
 *
 * ⚠️ 这个 `when` **不要加 `else`**：新增 [BarMode] 时必须让编译器报错，
 * 而不是静默落进某个分支（详见 `docs/specs/界面层.md` §4.1 结论 2）。
 */
@Composable
fun BottomBarContent(
    showing: BarMode,
    barMorph: BarMorphState,
    detailCourse: CourseEntry?,
    detailProfileField: ProfileFieldItem? = null,
    profileSnapshot: ProfileSnapshot? = null,
    contextualBar: ActiveContextualBar? = null,
    detailState: CourseDetailState,
    scheduleForm: ScheduleFormState,
    inputText: String,
    uiScale: Float,
    orbState: OrbShellState,
    // ---- 常态导航行所需的尺寸与数据 ----
    selectedTab: Int,
    iconFillProgress: Float,
    itemColor: androidx.compose.ui.graphics.Color,
    indicatorColor: androidx.compose.ui.graphics.Color,
    iconSize: Dp,
    labelSize: TextUnit,
    iconStrokes: Map<NavIconKey, Float>,
    iconImages: Map<NavIconKey, String>,
    // ---- 回调 ----
    onInputChange: (String) -> Unit,
    onTabSelected: (Int) -> Unit,
    onCollapse: () -> Unit,
    onDismissImmediately: () -> Unit,
    onCancelCollapse: () -> Unit,
    onWeekEdit: () -> Unit,
    onLocationEdit: () -> Unit,
    onLocationNav: () -> Unit,
) {
    when (showing) {
        BarMode.AddSchedule -> {
            val draft = scheduleForm.adding
            if (draft != null) {
                AddScheduleCardContent(
                    draft = draft,
                    uiScale = uiScale,
                    onSave = { entry -> scheduleForm.save(entry) },
                    onCancel = { scheduleForm.cancelAdd() },
                    onDrag = { deltaDp -> scheduleForm.onAddDrag(deltaDp) },
                    onDragEnd = { threshold -> scheduleForm.onAddDragEnd(threshold) },
                    onMeasureHeight = { h -> barMorph.updateAddScheduleHeight(h) },
                )
            }
        }

        BarMode.ScheduleDetail -> {
            val sc = scheduleForm.addedSchedules.firstOrNull { it.id == scheduleForm.detailId }
            if (sc != null) {
                ScheduleDetailCardContent(
                    entry = sc,
                    uiScale = uiScale,
                    onUpdate = { updated -> scheduleForm.updateEntry(updated) },
                    onDelete = { scheduleForm.removeById(sc.id) },
                    onClose = { scheduleForm.closeDetail() },
                    onMeasureHeight = { h -> barMorph.updateScheduleDetailHeight(h) },
                )
            }
        }

        BarMode.Detail -> {
            val course = detailCourse
            val profileField = detailProfileField
            val context = LocalContext.current
            if (course != null) {
                DetailCardContent(
                    course = course,
                    detailStage = barMorph.detailStage,
                    expandProgress = barMorph.expandProgress,
                    isCollapsing = barMorph.isCollapsing,
                    uiScale = uiScale,
                    location = detailState.locDay ?: detailState.locGeneral ?: course.room,
                    teacher = detailState.teacherOverride ?: course.teacher,
                    attendance = detailState.attendanceByDate,
                    attendanceStats = detailState.attendanceStats,
                    termStart = TermStartHolder.current,
                    note = detailState.noteText,
                    comments = detailState.comments,
                    hasMoreReviews = detailState.hasMoreReviews,
                    onCommentDetail = {
                        showTextToast(context, "查看评价详情：即将开放", uiScale = uiScale)
                    },
                    onCommentMore = {
                        showTextToast(context, "查看更多评价：即将开放", uiScale = uiScale)
                    },
                    onTeacherChange = { v -> detailState.onTeacherChange(v) },
                    onAttendanceToggle = { isoDate -> detailState.onAttendanceToggle(isoDate) },
                    onNoteChange = { text -> detailState.onNoteChange(text) },
                    onCommentAdd = { text -> detailState.onCommentAdd(text) },
                    onDelete = { detailState.onDelete() },
                    onCollapse = onCollapse,
                    onDismiss = onDismissImmediately,
                    onWeekEdit = onWeekEdit,
                    onLocationEdit = onLocationEdit,
                    onLocationNav = onLocationNav,
                    onDragStart = { barMorph.onDragStart() },
                    onDragDelta = { deltaDp -> barMorph.onDragDelta(deltaDp) },
                    onDragEnd = { barMorph.onDragEnd(allowDeleteStage = true) },
                )
            } else if (profileField != null) {
                val effectiveProfile = remember(profileSnapshot) {
                    ProfileFields.demoFallback(
                        real = profileSnapshot,
                        demo = DemoProfileHolder.demo,
                        enabled = DemoProfileHolder.enabled,
                    )
                }
                val nowEpochSeconds = remember(profileField, effectiveProfile) {
                    System.currentTimeMillis() / 1000L
                }
                ProfileFieldDetailContent(
                    field = profileField,
                    profile = effectiveProfile,
                    uiScale = uiScale,
                    expandProgress = barMorph.expandProgress,
                    collapsing = barMorph.isCollapsing,
                    nowEpochSeconds = nowEpochSeconds,
                    onCopyField = { item ->
                        val toast = ProfileFields.copyToastOf(item)
                        if (toast != null) {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText(item.label, item.value))
                            showTextToast(context, toast, uiScale = uiScale)
                        }
                    },
                    onHandleDrag = { deltaDp ->
                        barMorph.onDragStart()
                        barMorph.onDragDelta(deltaDp)
                    },
                    onHandleDragEnd = { barMorph.onDragEnd(allowDeleteStage = false) },
                    onMeasureHeights = { briefDp, fullDp ->
                        barMorph.updateDynamicHeights(briefDp, fullDp)
                    },
                )
            }
        }

        BarMode.Input -> {
            InputBarContent(
                inputText = inputText,
                onInputChange = onInputChange,
                uiScale = uiScale,
            )
        }

        BarMode.Contextual -> {
            ContextualBarContent(
                activeBar = contextualBar,
                uiScale = uiScale,
            )
        }

        BarMode.Normal -> {
            NavRowContent(
                selectedTab = selectedTab,
                onTabSelected = onTabSelected,
                navAlpha = orbState.navAlpha,
                iconFillProgress = iconFillProgress,
                itemColor = itemColor,
                indicatorColor = indicatorColor,
                iconSize = iconSize,
                labelSize = labelSize,
                iconStrokes = iconStrokes,
                iconImages = iconImages,
            )
        }
    }
}
