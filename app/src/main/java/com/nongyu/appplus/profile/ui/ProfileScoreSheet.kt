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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import com.nongyu.appplus.profile.model.ScoreRank
import com.nongyu.appplus.profile.model.ScoreSummary

/**
 * 成绩详情子窗体：顶部展示全部成绩加权 / 有效必修官方总排名卡片，下方按学期展示课程成绩列表。
 *
 * 数据由「我」页传入已抓取的 [ScoreRank] 与 [ScoreSummary]（不重复抓网络）。
 */
@Composable
fun ProfileScoreSheet(
    visible: Boolean,
    isNight: Boolean,
    uiScale: Float,
    scores: ScoreSummary?,
    rankAll: ScoreRank? = null,
    rankRequired: ScoreRank? = null,
    selectedRankTab: Int = 0,
    onSelectRankTab: (Int) -> Unit = {},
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
        val hasCourses = scores != null && scores.items.isNotEmpty()
        if (!hasCourses && rankAll == null && rankRequired == null) {
            Text("暂无成绩数据", color = subColor, fontSize = (13f * uiScale).sp)
            return@ProfileSubpageScaffold
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ── 官方加权排名总览卡片（全部成绩加权 / 有效必修 切换）────
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(panelBg)
                    .border(1.dp, panelBorder, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (selectedRankTab == 0) "全部成绩加权" else "有效必修",
                        color = titleColor,
                        fontSize = (15f * uiScale).sp,
                        fontWeight = FontWeight.Bold,
                    )
                    ScoreRankToggle(
                        selectedTab = selectedRankTab,
                        onSelect = onSelectRankTab,
                        isNight = isNight,
                        uiScale = uiScale,
                        titleColor = titleColor,
                        subColor = subColor,
                        cardBorder = panelBorder,
                    )
                }
                val activeRank = if (selectedRankTab == 0) rankAll else rankRequired
                val scoreValue = activeRank?.weightedScore?.trim()?.toDoubleOrNull()
                if (activeRank == null || scoreValue == null) {
                    Text("暂无该项成绩数据", color = subColor, fontSize = (12f * uiScale).sp)
                } else {
                    val progress = (scoreValue / 100.0).toFloat().coerceIn(0f, 1f)
                    val trackBg = if (isNight) {
                        colors.brand.colorBrand.copy(alpha = 0.22f)
                    } else {
                        colors.brand.colorBrand.copy(alpha = 0.14f)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = activeRank.weightedScore ?: formatScoreValue(scoreValue),
                                color = colors.brand.colorBrand,
                                fontSize = (26f * uiScale).sp,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "加权成绩",
                                color = subColor,
                                fontSize = (11f * uiScale).sp,
                            )
                        }
                        Text(
                            text = "${activeRank.weightedScore ?: formatScoreValue(scoreValue)} / 100",
                            color = subColor,
                            fontSize = (11f * uiScale).sp,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(trackBg),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(colors.brand.colorBrand),
                        )
                    }
                    activeRank.majorRank?.takeIf { it.isNotBlank() }?.let { rank ->
                        Column {
                            Text("专业排名", color = subColor, fontSize = (11f * uiScale).sp)
                            Text(
                                text = if (!activeRank.totalStudents.isNullOrBlank()) {
                                    "$rank / ${activeRank.totalStudents}"
                                } else {
                                    "第 $rank 名"
                                },
                                color = titleColor,
                                fontSize = (13f * uiScale).sp,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }

            if (hasCourses) {
                val termGroups = remember(scores) { GpaDeriver.derive(scores.items).terms }
                var selectedTerm by remember(scores) {
                    mutableStateOf(termGroups.firstOrNull()?.term.orEmpty())
                }
                val currentTerm = termGroups.firstOrNull { it.term == selectedTerm }
                    ?: termGroups.firstOrNull()

                // ── 学期 Tab（横向可滚动）─────────────────────
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    termGroups.forEach { term ->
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

                currentTerm?.let { term ->
                    Text(
                        text = "课程成绩 · ${term.courseCount} 门课",
                        color = subColor,
                        fontSize = (12f * uiScale).sp,
                    )
                    term.courses.forEach { course ->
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
}

private fun formatScoreValue(v: Double): String =
    if (v % 1.0 == 0.0) v.toInt().toString() else String.format("%.1f", v)
