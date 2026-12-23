package com.nongyu.appplus.update.logic

import java.io.File

/**
 * 更新下载目录（`filesDir/update`）旧文件清理纯逻辑（无 Android / Compose 依赖）。
 *
 * 在开始下载目标版本前，删除所有**非目标版本**的旧 APK、旧补丁与残留分片，
 * 避免多个历史版本的完整安装包堆积在私有目录占用数百 MB 用户数据。
 */
object UpdateCacheCleanup {

    /**
     * 计算应保留的目标版本文件名集合（保留以支持同版本断点续传与成品复用）。
     */
    fun keptFileNames(
        targetVersionCode: Long,
        patchFromVersionCode: Long = 0L,
    ): Set<String> = buildSet {
        if (targetVersionCode > 0L) {
            add("$targetVersionCode.apk")
            add("$targetVersionCode.apk.part")
            if (patchFromVersionCode > 0L) {
                add("$targetVersionCode.from$patchFromVersionCode.patch")
                add("$targetVersionCode.from$patchFromVersionCode.patch.part")
            }
        }
    }

    /**
     * 返回应被删除的非目标版本文件名列表。
     */
    fun staleFileNames(
        fileNames: Iterable<String>,
        targetVersionCode: Long,
        patchFromVersionCode: Long = 0L,
    ): List<String> {
        val keep = keptFileNames(targetVersionCode, patchFromVersionCode)
        return fileNames.filter { it !in keep }
    }

    /**
     * 在 [dir] 中删除所有非目标版本的普通文件，返回成功删除的文件数与释放的字节数。
     */
    fun deleteStaleFiles(
        dir: File,
        targetVersionCode: Long,
        patchFromVersionCode: Long = 0L,
    ): Pair<Int, Long> {
        val files = dir.listFiles() ?: return 0 to 0L
        val keep = keptFileNames(targetVersionCode, patchFromVersionCode)
        var deletedCount = 0
        var freedBytes = 0L
        for (file in files) {
            if (!file.isFile) continue
            if (file.name in keep) continue
            val len = file.length()
            if (file.delete()) {
                deletedCount++
                freedBytes += len
            }
        }
        return deletedCount to freedBytes
    }
}
