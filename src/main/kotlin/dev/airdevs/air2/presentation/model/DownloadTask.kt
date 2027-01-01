package dev.airdevs.air2.presentation.model

/** 全局下载/安装任务（供任务抽屉与下载页队列共享）。 */
data class DownloadTask(
    val id: Int,
    val name: String,
    val desc: String,
    val progress: Float,
    val status: String,
)
