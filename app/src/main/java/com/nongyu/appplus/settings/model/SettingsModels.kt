package com.nongyu.appplus.settings.model

/**
 * 设置分区的稳定标识。
 */
data class SettingsSectionKey(val name: String) {
    override fun toString() = name

    companion object {
        val Timetable = SettingsSectionKey("timetable")
        val Activity = SettingsSectionKey("activity")
        val Browser = SettingsSectionKey("browser")
        val App = SettingsSectionKey("app")
        val User = SettingsSectionKey("user")
        val Permissions = SettingsSectionKey("permissions")
        val Skin = SettingsSectionKey("skin")
        val About = SettingsSectionKey("about")
    }
}

/** 设置条目的稳定标识。 */
data class SettingsEntryKey(val name: String) {
    override fun toString() = name
}

/** 一个设置条目。 */
sealed interface SettingsEntry {
    val key: SettingsEntryKey
    val title: String
    val subtitle: String?
}

/**
 * 分组小标题：用于把条目较多的大分区拆成多个视觉小卡片组。
 */
data class SettingsGroupHeader(
    override val key: SettingsEntryKey,
    override val title: String,
    override val subtitle: String? = null,
) : SettingsEntry

/**
 * 信息展示项：只读状态行。
 */
data class SettingsInfoEntry(
    override val key: SettingsEntryKey,
    override val title: String,
    override val subtitle: String? = null,
) : SettingsEntry

/**
 * 开关项：值由外部持有。
 */
data class SettingsSwitchEntry(
    override val key: SettingsEntryKey,
    override val title: String,
    override val subtitle: String? = null,
    val isOn: Boolean,
    val enabled: Boolean = true,
) : SettingsEntry

/**
 * 动作项：点了立刻执行或进入二级/三级子页面。
 */
data class SettingsActionEntry(
    override val key: SettingsEntryKey,
    override val title: String,
    override val subtitle: String? = null,
    val emphasis: Boolean = false,
    val enabled: Boolean = true,
) : SettingsEntry

/**
 * 单选项：一组互斥选项中的一个。
 */
data class SettingsChoiceEntry(
    override val key: SettingsEntryKey,
    override val title: String,
    override val subtitle: String? = null,
    val options: List<String>,
    val selectedIndex: Int,
    val enabled: Boolean = true,
) : SettingsEntry

/** 一个设置分区。 */
data class SettingsSection(
    val key: SettingsSectionKey,
    val title: String,
    val entries: List<SettingsEntry>,
)

/** 整个设置页的内容。 */
data class SettingsContent(
    val sections: List<SettingsSection>,
) {
    val isEmpty: Boolean get() = sections.all { it.entries.isEmpty() }

    companion object {
        val Empty = SettingsContent(sections = emptyList())
    }
}

/** 提醒方式（关闭 / 震动 / 闹钟）。 */
enum class TimetableAlertMode(val index: Int, val label: String) {
    NONE(0, "关闭"),
    VIBRATION(1, "震动"),
    ALARM(2, "闹钟");

    companion object {
        fun fromIndex(index: Int): TimetableAlertMode =
            entries.firstOrNull { it.index == index } ?: NONE
    }
}

/** 震动频率（单次 / 间歇 / 连续）。 */
enum class VibrationFrequency(val index: Int, val label: String) {
    SINGLE(0, "单次"),
    INTERMITTENT(1, "间歇"),
    CONTINUOUS(2, "连续");

    companion object {
        fun fromIndex(index: Int): VibrationFrequency =
            entries.firstOrNull { it.index == index } ?: INTERMITTENT
    }
}

/** 震动强度（轻柔 / 标准 / 强劲）。 */
enum class VibrationIntensity(val index: Int, val label: String, val amplitude: Int) {
    LIGHT(0, "轻柔", 80),
    MEDIUM(1, "标准", 160),
    STRONG(2, "强劲", 255);

    companion object {
        fun fromIndex(index: Int): VibrationIntensity =
            entries.firstOrNull { it.index == index } ?: MEDIUM
    }
}

/** 闹钟铃声选项。 */
enum class AlarmRingtoneOption(val index: Int, val label: String) {
    SYSTEM_ALARM(0, "系统默认闹钟"),
    SYSTEM_NOTIFICATION(1, "系统提示音"),
    CUSTOM(2, "自定义铃声");

    companion object {
        fun fromIndex(index: Int): AlarmRingtoneOption =
            entries.firstOrNull { it.index == index } ?: SYSTEM_ALARM
    }
}

/** 内置浏览器默认 UA 标识。 */
enum class BrowserUaMode(val index: Int, val label: String) {
    MOBILE(0, "移动"),
    DESKTOP(1, "桌面");

    companion object {
        fun fromIndex(index: Int): BrowserUaMode =
            entries.firstOrNull { it.index == index } ?: MOBILE
    }
}

/**
 * 持久化到本地的设置快照（纯数据，无 Android / Compose 依赖）。
 */
data class SettingsSnapshot(
    val dayMode: Boolean = false,
    val showWeekends: Boolean = true,
    val quietRefresh: Boolean = false,
    val profileNightMode: Boolean = false,
    val startupTab: Int = 0,
    val autoCompletePastAttendance: Boolean = false,
    val notifyBeforeEvent: Boolean = false,
    val alertMode: TimetableAlertMode = TimetableAlertMode.NONE,
    val reminderLeadMinutes: Int = 15,
    val vibrationFrequency: VibrationFrequency = VibrationFrequency.INTERMITTENT,
    val vibrationIntensity: VibrationIntensity = VibrationIntensity.MEDIUM,
    val ringtoneOption: AlarmRingtoneOption = AlarmRingtoneOption.SYSTEM_ALARM,
    val customRingtoneUri: String = "",
    val ringtoneVolumePercent: Int = 80,
    val ringtoneGradualIncrease: Boolean = true,
    val mutedCourseNames: Set<String> = emptySet(),
    val syncToSystemCalendar: Boolean = false,
    val lastTimetableSyncMillis: Long = 0L,
    val saveWebVpnCredentials: Boolean = true,
    val clearBrowserOnClose: Boolean = false,
    val browserUaMode: BrowserUaMode = BrowserUaMode.MOBILE,
    val alwaysUseWebVpnInBrowser: Boolean = false,
    val disableWebVpn: Boolean = false,
    val useSystemBrowserForPartialOps: Boolean = false,
    /** 学期首日（开学日期）的 epochDay；0 表示沿用默认锚点 DEFAULT_TERM_START。 */
    val termStartEpochDay: Long = 0L,
)
