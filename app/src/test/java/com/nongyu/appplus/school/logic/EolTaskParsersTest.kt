package com.nongyu.appplus.school.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EolTaskParsersTest {

    @Test
    fun `课程列表忽略 classTasks 大小写并取课程名链接`() {
        val html = """
            <table id="mytable">
              <tbody>
                <tr id="row0">
                  <td>1</td>
                  <td>
                    <a href="/Courses/Default?courseid=21219864"><img src="/Images/info.gif"></a>
                    <a href="/Students/ClassTasks?classid=300529211">人工智能导论</a>
                  </td>
                </tr>
                <tr id="row1">
                  <td>2</td>
                  <td>
                    <a href="/Courses/Default?courseid=303051"><img src="/Images/info.gif"></a>
                    <a href="/Students/CLassTasks?classid=300529212">数据结构</a>
                  </td>
                </tr>
              </tbody>
            </table>
        """.trimIndent()

        val courses = EolCourseParser.parse(html)

        assertEquals(2, courses.size)
        assertEquals("300529211", courses[0].classId)
        assertEquals("人工智能导论", courses[0].courseName)
        assertEquals("21219864", courses[0].courseId)
        assertEquals("300529212", courses[1].classId)
        assertEquals("数据结构", courses[1].courseName)
    }

    @Test
    fun `课程行同时含课程名链接与进度链接时取课程名而不取已完成进度`() {
        val html = """
            <table id="mytable">
              <tbody>
                <tr id="row0">
                  <td>1</td>
                  <td>
                    <a href="/Courses/Default?courseid=36657"><img src="/Images/info.gif"></a>
                    <a href="/Students/ClassTasks?classid=300529243">算法分析与设计</a>
                  </td>
                  <td>信息工程学院</td>
                  <td>6</td>
                  <td><a href="/Students/CLassTasks?classid=300529243"><span>已完成 </span><span>6<span> /</span>6</span></a></td>
                </tr>
              </tbody>
            </table>
        """.trimIndent()

        val courses = EolCourseParser.parse(html)

        assertEquals(1, courses.size)
        assertEquals("300529243", courses[0].classId)
        assertEquals("算法分析与设计", courses[0].courseName)
        assertEquals("36657", courses[0].courseId)
    }

    @Test
    fun `课程行只有进度链接时仍回退取该文本`() {
        val html = """
            <table id="mytable">
              <tbody>
                <tr id="row0">
                  <td>1</td>
                  <td><a href="/Students/ClassTasks?classid=300529506">已完成 5 / 5</a></td>
                </tr>
              </tbody>
            </table>
        """.trimIndent()

        val courses = EolCourseParser.parse(html)

        assertEquals(1, courses.size)
        assertEquals("已完成 5 / 5", courses[0].courseName)
    }

    @Test
    fun `未提交表按列名取任务名和截止时间`() {
        val html = """
            <table id="mytable1">
              <thead><tr>
                <th>No.</th><th>任务名称</th><th>类型</th><th>更新时间</th>
                <th>开始/截止</th><th>剩余时间</th><th>指导书</th><th>操作</th>
              </tr></thead>
              <tbody>
                <tr>
                  <td>1</td>
                  <td><span class="smaller breakline"><span>实验报告汇总</span></span></td>
                  <td><span class="lightred bold">上传文件</span></td>
                  <td>2026-12-20 08:00</td>
                  <td><span class="blue">2026-12-20 08:00</span><br><span class="red">2026-12-31 23:59</span></td>
                  <td>还有 22 天</td>
                  <td><a href="/Students/ClassViewInstruction?classid=300529211&taskid=1">查看</a></td>
                  <td><a href="/Students/ClassTaskSubmit?classid=300529211&taskid=1">提交</a></td>
                </tr>
              </tbody>
            </table>
        """.trimIndent()

        val tasks = EolTaskParser.parse(html, "300529211", "人工智能导论")

        assertEquals(1, tasks.size)
        val task = tasks.single()
        assertEquals("1", task.taskId)
        assertEquals("实验报告汇总", task.taskName)
        assertEquals("上传文件", task.taskType)
        assertEquals("2026-12-31T23:59:00+08:00", task.deadline)
        assertEquals("unsubmitted", task.status)
        assertTrue(task.canSubmit)
        assertFalse(task.canResubmit)
    }

    @Test
    fun `已提交表可重交与已锁定由提交链接区分`() {
        val html = """
            <table id="mytable2">
              <thead><tr>
                <th>编号</th><th>任务名称</th><th>提交/耗时</th><th>指导</th><th>相似</th>
                <th>成绩</th><th>评语</th><th>大小</th><th>提交IP</th><th>查看</th><th>操作</th>
              </tr></thead>
              <tbody>
                <tr>
                  <td>1</td><td>习题1</td><td>2026-12-21 10:00 提交 1 次</td><td>预览</td>
                  <td>16.9</td><td>已阅</td><td></td><td>55KB</td><td>10.0.0.1</td><td>预览</td>
                  <td><a href="/Students/ClassTaskSubmit?classid=300539222&taskid=1&resubmit=1">重交</a></td>
                </tr>
                <tr>
                  <td>2</td><td>习题2</td><td>2026-12-22 10:00 提交 1 次</td><td>预览</td>
                  <td>0</td><td>已阅</td><td></td><td>55KB</td><td>10.0.0.1</td><td>预览</td>
                  <td id="status_2">已锁定</td>
                </tr>
              </tbody>
            </table>
        """.trimIndent()

        val tasks = EolTaskParser.parse(html, "300539222", "MATLAB程序设计")

        assertEquals(2, tasks.size)
        assertEquals("submitted", tasks[0].status)
        assertTrue(tasks[0].canResubmit)
        assertEquals("locked", tasks[1].status)
        assertFalse(tasks[1].canSubmit)
        assertFalse(tasks[1].canResubmit)
    }

    @Test
    fun `任务列顺序变化仍按表头映射`() {
        val html = """
            <table id="mytable1">
              <thead><tr>
                <th>操作</th><th>截止时间</th><th>标题</th><th>提交方式</th>
              </tr></thead>
              <tbody>
                <tr>
                  <td><a href="/Students/ClassTaskSubmit?classid=300529211&taskid=7">提交</a></td>
                  <td>2026-12-30 12:00</td>
                  <td>期末大作业</td>
                  <td>上传文件</td>
                </tr>
              </tbody>
            </table>
        """.trimIndent()

        val task = EolTaskParser.parse(html, "300529211", "人工智能导论").single()

        assertEquals("7", task.taskId)
        assertEquals("期末大作业", task.taskName)
        assertEquals("上传文件", task.taskType)
        assertEquals("2026-12-30T12:00:00+08:00", task.deadline)
    }
}
