package com.nongyu.appplus.shell.bar

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import com.nongyu.appplus.timetable.data.LocalCourseReader
import com.nongyu.appplus.timetable.model.CourseEntry
import com.nongyu.appplus.timetable.ui.CourseDetailContent
import com.nongyu.appplus.timetable.ui.weeksLabelOf
import com.nongyu.appplus.shell.model.DetailStage
/**
 * 底部条的**课程详情卡内容**（`BarMode.Detail` 分支）。
 *
 * 从 `MainShell` 原样搬出，行为与交互一行未改；拆开的只是职责：
 * 本文件负责「详情卡的参数布线」，Shell 继续持有状态。
 *
 * ## 两条不能动的约束（来自实测事故）
 *
 * 1. **不要给本卡片挂「消费点击」的 clickable**。当初是为了防止点详情卡穿透到
 *    内容区的收起层，但收起层现在放在课表**之下**（白名单分层方案），
 *    与底栏里的详情卡根本不在同一命中链上，这层已多余；
 *    而且它会吃掉横杠的 pointerInput，导致第二次上划（进第四态）
 *    手势完全收不到（实测日志无 end 回调）。
 * 2. **拖到底不能立刻清 `detailCourse`**：那样 AnimatedContent 当帧就把内容
 *    换成导航栏、收拢动画根本来不及跑。吸附去向由 Shell 用
 *    `snapDetailStage` 判定后只置 `isCollapsing`。
 *
 * 折叠、写入持久层、吸附这些**规则**都不在这里，全部留在 Shell 或 `logic/`。
 */
@Composable
fun DetailCardContent(
    course: CourseEntry,
    detailStage: DetailStage,
    expandProgress: Float,
    isCollapsing: Boolean,
    uiScale: Float,
    location: String,
    teacher: String,
    attendance: Map<String, Boolean>,
    note: String,
    comments: List<com.nongyu.appplus.timetable.logic.ReviewLine>,
    /** 评价是否超过 3 条（决定是否显示 more）。 */
    hasMoreReviews: Boolean,
    /** 教师行内修改：调用方负责更新显示值与落盘。 */
    onTeacherChange: (String) -> Unit,
    /** 考勤点击：调用方负责翻转合并态与落盘。 */
    onAttendanceToggle: (String) -> Unit,
    /** 学期课次统计（总课次 / 已上 / 剩余）。 */
    attendanceStats: com.nongyu.appplus.timetable.logic.AttendanceStats.Stats?,
    /** 学期首日，用于把周次换算成日期。 */
    termStart: java.time.LocalDate,
    /** 备注输入：调用方负责更新本地真源（落盘由防抖 effect 负责）。 */
    onNoteChange: (String) -> Unit,
    /**
     * 评论回调：由调用方（MainShell）调真实评价 Repository。
     * 增加时传用户输入的文本（可含 `[n/5]` 评分前缀）；删除时传列表下标。
     */
    onCommentAdd: (String) -> Unit,
    /** 点某条评价看详情（占位跳转）。 */
    onCommentDetail: () -> Unit,
    /** 点 more 查看更多（占位跳转）。 */
    onCommentMore: () -> Unit,
    /** 删除这天的这节课（落盘由调用方负责）。 */
    onDelete: () -> Unit,
    onCollapse: () -> Unit,
    onDismiss: () -> Unit,
    onWeekEdit: () -> Unit,
    onLocationEdit: () -> Unit,
    onLocationNav: () -> Unit,
    onDragStart: () -> Unit,
    onDragDelta: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onMeasureHeights: (briefDp: Dp?, fullDp: Dp?) -> Unit = { _, _ -> },
) {
    // 其他时段：从**真实本地课表**里找同名课的其他节次。
    // 早先用 MOCK_COURSES（假数据），按契约纪律（AGENTS.md）已改为读真实缓存。
    // 只读本地缓存、不发网络：详情卡打开时不该因取数而卡顿。
    val appContext = LocalContext.current.applicationContext
    val otherSlots = remember(course.id) {
        LocalCourseReader.read(appContext)
            .filter { it.name == course.name && it.id != course.id }
    }

    CourseDetailContent(
        course = course,
        uiScale = uiScale,
        fullStage = detailStage != DetailStage.Brief,
        // 高度进度 0..1，内容层据此做「胶囊 -> K-V 移动」与
        // 「评论/备注从盒底滑出」的分帧动画
        expandProgress = expandProgress,
        collapsing = isCollapsing,
        showDelete = detailStage == DetailStage.FullDelete,
        onDelete = {
            onDelete()
            onCollapse()
        },
        otherSlots = otherSlots,
        onDismiss = onDismiss,
        location = location,
        teacher = teacher,
        onTeacherChange = onTeacherChange,
        weekText = weeksLabelOf(course),
        onWeekEdit = onWeekEdit,
        attendance = attendance,
        attendanceStats = attendanceStats,
        termStart = termStart,
        onAttendanceToggle = onAttendanceToggle,
        note = note,
        onNoteChange = onNoteChange,
        comments = comments,
        hasMoreReviews = hasMoreReviews,
        onCommentAdd = onCommentAdd,
        onCommentDetail = onCommentDetail,
        onCommentMore = onCommentMore,
        onLocationEdit = onLocationEdit,
        onLocationNav = onLocationNav,
        onHandleDrag = { deltaDp ->
            onDragStart()
            onDragDelta(deltaDp)
        },
        onHandleDragEnd = { onDragEnd() },
        onMeasureHeights = onMeasureHeights,
        // 见类注释第 1 条：这里刻意不挂消费点击的 clickable。
        modifier = Modifier.fillMaxSize(),
    )
}
