package com.nongyu.appplus.shell.state

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import com.nongyu.appplus.shell.model.ContextualBarSpec

/**
 * 当前激活的上下文底栏（支持标准「左信息+右主操作」或自定义底栏内容如聊天输入框）。
 */
data class ActiveContextualBar(
    val id: String,
    val spec: ContextualBarSpec? = null,
    val customContent: (@Composable () -> Unit)? = null,
    /** 是否在右侧盒内保留并缩小停靠星云球 AI。 */
    val showOrb: Boolean = true,
    /** 软键盘弹起时是否将底栏顶起（如聊天输入框）。 */
    val imeAware: Boolean = false,
    /** 自定义底栏期望高度（dp，未乘 uiScale）；null 时使用常态导航栏高度。 */
    val customHeightDp: Float? = null,
    /** 底栏整体显隐透明度（0..1，用于摇杆拖动时平滑收起底栏且不退回 4-Tab 栏）。 */
    val barAlpha: Float = 1f,
)

/**
 * 全局「上下文底栏」状态持有者。
 *
 * 子页面无需修改 `MainShell`：只需调用 [ProvideContextualBar] 或 [ProvideCustomBottomBar]
 * 声明自己的底栏内容，离开页面时按 `ownerId` 自动清理并恢复常规 4-Tab 导航栏。
 */
object ContextualBarHolder {
    private val _active = mutableStateOf<ActiveContextualBar?>(null)

    /** 当前生效的上下文底栏（Compose 响应）。 */
    val active: State<ActiveContextualBar?> get() = _active

    internal fun set(bar: ActiveContextualBar?) {
        _active.value = bar
    }

    internal fun clearIfOwner(ownerId: String) {
        if (_active.value?.id == ownerId) {
            _active.value = null
        }
    }
}

/**
 * 在子页面 Composable 中声明「将底栏变形为左信息 + 右主操作 + 盒内缩小星云球」。
 */
@Composable
fun ProvideContextualBar(spec: ContextualBarSpec?) {
    val activeBar = spec?.let {
        ActiveContextualBar(
            id = it.id,
            spec = it,
            showOrb = true,
            imeAware = false,
        )
    }
    SideEffect {
        if (activeBar != null) {
            ContextualBarHolder.set(activeBar)
        }
    }
    DisposableEffect(spec?.id) {
        val ownerId = spec?.id
        if (activeBar != null) {
            ContextualBarHolder.set(activeBar)
        }
        onDispose {
            if (ownerId != null) {
                ContextualBarHolder.clearIfOwner(ownerId)
            }
        }
    }
}

/**
 * 在子页面 Composable 中声明「将底栏原地替换为自定义内容（如聊天输入框）」。
 */
@Composable
fun ProvideCustomBottomBar(
    id: String,
    imeAware: Boolean = true,
    showOrb: Boolean = false,
    heightDp: Float? = null,
    barAlpha: Float = 1f,
    content: @Composable () -> Unit,
) {
    val activeBar = ActiveContextualBar(
        id = id,
        customContent = content,
        showOrb = showOrb,
        imeAware = imeAware,
        customHeightDp = heightDp,
        barAlpha = barAlpha,
    )
    SideEffect {
        ContextualBarHolder.set(activeBar)
    }
    DisposableEffect(id) {
        onDispose {
            ContextualBarHolder.clearIfOwner(id)
        }
    }
}
