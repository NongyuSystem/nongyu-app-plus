package com.nongyu.appplus.secondclass.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** PU 登录弹窗调度器测试。 */
class PuLoginDialogSchedulerTest {

    @Test
    fun `request投递后currentRequest生效`() {
        PuLoginDialogScheduler.reset()
        assertTrue(PuLoginDialogScheduler.request(PuLoginTrigger.MANUAL))
        assertNotNull(PuLoginDialogScheduler.currentRequest.value)
        assertEquals(PuLoginTrigger.MANUAL, PuLoginDialogScheduler.currentRequest.value!!.trigger)
    }

    @Test
    fun `已有弹窗时重复request被闸门拒绝`() {
        PuLoginDialogScheduler.reset()
        assertTrue(PuLoginDialogScheduler.request(PuLoginTrigger.NEEDS_TOKEN))
        assertFalse("已有弹窗时不重复弹", PuLoginDialogScheduler.request(PuLoginTrigger.MANUAL))
        // 先投递的那个还在
        assertEquals(PuLoginTrigger.NEEDS_TOKEN, PuLoginDialogScheduler.currentRequest.value!!.trigger)
    }

    @Test
    fun `nonce自增保证连续两次调度是不同请求`() {
        PuLoginDialogScheduler.reset()
        PuLoginDialogScheduler.request(PuLoginTrigger.MANUAL)
        val first = PuLoginDialogScheduler.currentRequest.value!!
        PuLoginDialogScheduler.complete()
        PuLoginDialogScheduler.request(PuLoginTrigger.MANUAL)
        val second = PuLoginDialogScheduler.currentRequest.value!!
        assertTrue("nonce 应递增", second.nonce > first.nonce)
    }

    @Test
    fun `complete与dismiss都关闭弹窗`() {
        PuLoginDialogScheduler.reset()
        PuLoginDialogScheduler.request(PuLoginTrigger.MANUAL)
        PuLoginDialogScheduler.complete()
        assertNull(PuLoginDialogScheduler.currentRequest.value)
        assertFalse(PuLoginDialogScheduler.isActive())

        PuLoginDialogScheduler.request(PuLoginTrigger.TOKEN_EXPIRED)
        PuLoginDialogScheduler.dismiss()
        assertNull(PuLoginDialogScheduler.currentRequest.value)
    }
}
