package com.nongyu.appplus.timetable

import java.io.File
import javax.imageio.ImageIO
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetPickerPreviewTest {
    @Test
    fun eachWidgetProvidesItsOwnPreviewForBothPickerFormats() {
        val res = File("src/main/res")
        val parser = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }.newDocumentBuilder()
        val android = "http://schemas.android.com/apk/res/android"
        val previews = mutableSetOf<Int>()
        for (name in listOf("next_course", "today_timetable", "full_timetable")) {
            val info = parser.parse(res.resolve("xml/widget_${name}_info.xml")).documentElement
            val image = info.getAttributeNS(android, "previewImage")
            val layout = info.getAttributeNS(android, "previewLayout")
            assertEquals(name, "@drawable/widget_${name}_preview", image)
            assertEquals(name, "@layout/widget_${name}_preview", layout)
            val view = parser.parse(res.resolve("${layout.removePrefix("@")}.xml")).documentElement
            assertEquals(name, image, view.getAttributeNS(android, "src"))
            val png = res.resolve("drawable-nodpi/${image.substringAfter('/')}.png")
            assertNotNull(name, ImageIO.read(png))
            assertTrue("重复的课表示意图 $name", previews.add(png.readBytes().contentHashCode()))
        }
    }
}
