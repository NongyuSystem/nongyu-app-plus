package com.nongyu.appplus.profile.logic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AboutContentLogicTest {

    private val sample = listOf(
        AboutContentLogic.ContributorEntry(1L, "广大同学", null, "张三", "测试", "内测反馈"),
        AboutContentLogic.ContributorEntry(2L, "IOT工作室", null, "李四", "前端", "Compose 客户端"),
        AboutContentLogic.ContributorEntry(3L, "IOT工作室", null, "王五", "后端", "Go 网关服务"),
    )

    @Test
    fun `groupContributors puts IOT studio first and filters by role`() {
        val all = AboutContentLogic.groupContributors(sample, AboutContentLogic.ROLE_ALL)
        assertEquals(listOf("IOT工作室", "广大同学"), all.map { it.groupName })
        assertEquals(2, all.first().members.size)

        val roles = AboutContentLogic.contributorRoles(sample)
        assertEquals(listOf("全部", "测试", "前端", "后端"), roles)

        val onlyFrontend = AboutContentLogic.groupContributors(sample, "前端")
        assertEquals(1, onlyFrontend.size)
        assertEquals("李四", onlyFrontend.first().members.first().name)
    }

    @Test
    fun `agreement helpers classify required vs optional and build versioned key`() {
        assertTrue(AboutContentLogic.isRequiredAgreement("required"))
        assertFalse(AboutContentLogic.isRequiredAgreement("optional"))
        assertEquals("privacy@2", AboutContentLogic.agreementStorageKey("privacy", "2"))
    }
}
