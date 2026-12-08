package com.nongyu.appplus.profile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nongyu.appplus.design.NongyuTheme
import com.nongyu.appplus.profile.logic.GpaDeriver
import com.nongyu.appplus.profile.model.ScoreSummary

/**
 * 成绩详情子窗体：顶部学期 Tab（一次看一个学期），课程行显示课程名/分数/学分/绩点。
 *
 * 数据由「我」页传入已抓取的 [ScoreSummary]（不重复抓网络）。
 * 学期派生复用 [GpaDeriver]（与 GPA 汇总同一口径），按 term 降序。
 */
@Composable
fun ProfileScoreSheet(
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    scores: ScoreSummary?,
    onDismiss: () -> Unit,
) {
    val colors = NongyuTheme.colors
    val panelBg = if (isNight) Color(0xFF232A25) else Color(0xFFF4F8F6)
    val panelBorder = if (isNight) Color(0xFF2E3831) else colors.surface.colorOutline
    val titleColor = if (isNight) Color(0xFFF2F5F3) else colors.surface.colorText
    val subColor = if (isNight) Color(0xFFA7B5AC) else colors.surface.colorTextSecondary

    ProfileSubpageScaffold(
        visible = visible,
        title = "成绩",
        isNight = isNight,
        uiScale = uiScale,
        onDismiss = onDismiss,
    ) {
        if (scores == null || scores.items.isEmpty()) {
            Text("暂无成绩数据", color = subColor, fontSize = (13f * uiScale).sp)
            return@ProfileSubpageScaffold
        }

        val gpa = remember(scores) { GpaDeriver.derive(scores.items) }
        var selectedTerm by remember(scores) {
            mutableStateOf(gpa.terms.firstOrNull()?.term.orEmpty())
        }
        val currentTerm = gpa.terms.firstOrNull { it.term == selectedTerm }
            ?: gpa.terms.firstOrNull()

        Column(modifier = Modifier.fillMaxWidth()) {
            // ── 顶部学期 Tab（横向可滚动）─────────────────────
            androidx.compose.foundation.layout.Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                gpa.terms.forEach { term ->
                    val selected = term.term == currentTerm?.term
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (selected) colors.brand.colorBrand else panelBg)
                            .border(1.dp, panelBorder, RoundedCornerShape(18.dp))
                            .clickable { selectedTerm = term.term }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = term.term.ifBlank { "未分学期" },
                            color = if (selected) Color.White else titleColor,
                            fontSize = (12f * uiScale).sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }

            // ── 当前学期 GPA 小计 ────────────────────────────
            currentTerm?.let { term ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = term.gpa?.let { String.format("%.2f", it) } ?: "--",
                        color = colors.brand.colorBrand,
                        fontSize = (24f * uiScale).sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "学期 GPA · ${term.courseCount} 门课",
                        color = subColor,
                        fontSize = (11f * uiScale).sp,
                    )
                }
            }

            // ── 课程列表 ────────────────────────────────────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                currentTerm?.courses?.forEach { course ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(panelBg)
                            .border(1.dp, panelBorder, RoundedCornerShape(12.dp))
                            .padding(12.dp),
                    ) {
                        Text(
                            text = course.courseName,
                            color = titleColor,
                            fontSize = (13f * uiScale).sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Text("分数 ${course.score}", color = subColor, fontSize = (11f * uiScale).sp)
                            Text("学分 ${course.credit ?: "--"}", color = subColor, fontSize = (11f * uiScale).sp)
                            Text("绩点 ${course.gradePoint ?: "--"}", color = subColor, fontSize = (11f * uiScale).sp)
                        }
                    }
                }
            }
        }
    }
}
