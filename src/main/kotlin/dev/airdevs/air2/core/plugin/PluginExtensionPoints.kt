package dev.airdevs.air2.core.plugin

/** 桌面宿主能力声明。 */
object PluginHost {
    const val API_VERSION = 1
    const val HOST_VERSION = "0.1.0"
    const val MIN_FORMAT_VERSION = 2
    const val MAX_FORMAT_VERSION = 3
    const val PLATFORM = "desktop"

    /** D0 只完成安装 / 授权 / 注册表，运行时不加载任何插件代码。 */
    const val RUNTIME_AVAILABLE = false
    const val MILESTONE = "D0"
}

data class PluginSlotInfo(
    val id: String,
    val title: String,
    val description: String,
    val ios: Boolean,
    val layer: PluginLayer = PluginLayer.L1,
)

data class PluginPageSlotInfo(
    val id: String,
    val title: String,
    val description: String,
    val ios: Boolean,
    val layer: PluginLayer,
)

enum class PluginHookKind(val label: String) {
    Waterfall("waterfall · 顺序拦截"),
    Serial("serial · 串行执行"),
    Emit("emit · 事件广播"),
}

data class PluginHookInfo(
    val id: String,
    val title: String,
    val description: String,
    val kind: PluginHookKind,
    val permission: String?,
    val milestone: PluginMilestone,
    val ios: Boolean,
)

/**
 * UI 插槽目录。
 *
 * formatVersion 2 与 iOS 共享 7 个基线 slot；
 * formatVersion 3 在 9 个 iOS slot 之外扩展桌面专属 slot（仅在 platforms 含 desktop 时有意义）。
 */
object PluginSlots {
    val iosV2: List<String> = listOf(
        "home.toolbar.action",
        "home.card.badge",
        "versions.list.badge",
        "version.detail.header",
        "settings.section",
        "home.section",
        "launch.overlay",
    )

    val iosV3Pages: List<String> = listOf("home.page", "versions.list.page")

    val ios: List<String> = iosV2 + iosV3Pages

    val iosSlots: List<PluginSlotInfo> = listOf(
        PluginSlotInfo("home.toolbar.action", "首页工具栏动作", "首页顶部工具栏上的动作按钮。", ios = true),
        PluginSlotInfo("home.card.badge", "首页卡片徽标", "首页启动卡片上的小徽标。", ios = true),
        PluginSlotInfo("versions.list.badge", "版本列表徽标", "版本列表条目标题旁的徽标。", ios = true),
        PluginSlotInfo("version.detail.header", "版本详情页头", "版本详情页顶部的装饰或操作。", ios = true),
        PluginSlotInfo("settings.section", "设置分区", "设置页中的一个插件分区（例如插件自己的开关）。", ios = true),
        PluginSlotInfo("home.section", "首页分区", "首页正文里的一个插件区块。", ios = true),
        PluginSlotInfo("launch.overlay", "启动遮罩", "启动后、游戏画面出现前的加载遮罩附加内容；不能遮挡「取消启动」。", ios = true),
        PluginSlotInfo("home.page", "首页插件页入口", "在首页新增入口，打开插件页面。", ios = true),
        PluginSlotInfo("versions.list.page", "版本列表整页", "替换版本列表整页（需 ui.override）。", ios = true, layer = PluginLayer.L2),
    )

    val desktopExtra: List<PluginSlotInfo> = listOf(
        PluginSlotInfo("nav.rail.action", "导航栏动作", "左侧导航栏底部的快捷动作入口。", ios = false),
        PluginSlotInfo("topbar.action", "顶栏动作", "窗口顶栏的快捷图标按钮。", ios = false),
        PluginSlotInfo("versions.toolbar.action", "版本页工具栏", "版本与实例页工具栏的动作按钮。", ios = false),
        PluginSlotInfo("downloads.toolbar.action", "下载页工具栏", "下载中心工具栏的动作按钮。", ios = false),
        PluginSlotInfo("downloads.list.item.badge", "下载条目徽标", "下载任务条目上的状态徽标。", ios = false),
        PluginSlotInfo("instance.detail.tab", "实例详情标签", "实例详情页新增一个标签页。", ios = false),
        PluginSlotInfo("instance.settings.section", "实例设置分区", "单个实例设置页的分区。", ios = false),
        PluginSlotInfo("accounts.card.action", "账号卡片动作", "账号卡片上的操作按钮。", ios = false),
        PluginSlotInfo("multiplayer.server.action", "服务器条目动作", "多人游戏服务器条目的操作入口。", ios = false),
    )

    val all: List<PluginSlotInfo> = iosSlots + desktopExtra

    val byId: Map<String, PluginSlotInfo> = all.associateBy { it.id }

    val desktopExtraIds: Set<String> = desktopExtra.map { it.id }.toSet()

    /** formatVersion 2 只允许 iOS v2 基线 slot；v3 允许 iOS 9 个 + 桌面扩展。 */
    fun isAllowedInSlotDeclaration(slot: String, formatVersion: Int): Boolean =
        if (formatVersion == 2) slot in iosV2 else slot in ios || slot in desktopExtraIds
}

/** 页面模型（v3）可注册的页面槽位。 */
object PluginPages {
    val allowedSlots: List<String> = listOf("home.page", "versions.list.page", "settings.page")

    val all: List<PluginPageSlotInfo> = listOf(
        PluginPageSlotInfo("home.page", "首页插件页", "在首页新增入口，打开插件自己的原生页面。", ios = true, layer = PluginLayer.L1),
        PluginPageSlotInfo("versions.list.page", "版本列表整页", "整页替换宿主版本列表（需 ui.override）。", ios = true, layer = PluginLayer.L2),
        PluginPageSlotInfo("settings.page", "设置插件页", "在设置页注册一个独立插件页面。", ios = false, layer = PluginLayer.L1),
    )

    fun isAllowed(slot: String): Boolean = slot in allowedSlots
}

/** ui.override 可隐藏 / 替换的宿主界面目标。 */
object PluginOverrides {
    val iosTargets: List<String> = listOf(
        "home.card",
        "home.toolbar",
        "versions.list",
        "version.detail",
        "settings",
        "launch.overlay",
    )

    val desktopTargets: List<String> = listOf(
        "downloads.page",
        "accounts.page",
        "multiplayer.page",
        "nav.rail",
        "topbar",
    )

    val allTargets: List<String> = iosTargets + desktopTargets

    fun isAllowed(target: String, formatVersion: Int): Boolean =
        if (formatVersion == 2) false else target in allTargets
}

/**
 * 类型化拦截点（吸收 DeepSeek Harness / Cordis 的水线模型）：
 * - waterfall：每个监听者拿到 (value, next)，可以改写后交给下一个，也可以短路；
 * - serial：按排序键顺序执行副作用，不返回值；
 * - emit：事件广播，监听者返回值被忽略。
 *
 * 排序键固定为 (priority ↑, layer ↑, pluginId ↑)，同一插件回调在独立串行队列执行。
 */
object PluginHooks {
    val all: List<PluginHookInfo> = listOf(
        PluginHookInfo(
            id = "version/list",
            title = "版本列表数据",
            description = "在宿主读取版本列表后、展示前拦截条目集合。",
            kind = PluginHookKind.Waterfall,
            permission = "version.decorate",
            milestone = PluginMilestone.D1,
            ios = true,
        ),
        PluginHookInfo(
            id = "version/decorate",
            title = "版本显示装饰",
            description = "修改单个版本的标题、副标题、徽标与图标（只影响展示）。",
            kind = PluginHookKind.Serial,
            permission = "version.decorate",
            milestone = PluginMilestone.D1,
            ios = true,
        ),
        PluginHookInfo(
            id = "version/filter",
            title = "版本过滤",
            description = "返回隐藏或置灰的版本 id 集合；不删除文件。",
            kind = PluginHookKind.Waterfall,
            permission = "version.filter",
            milestone = PluginMilestone.D1,
            ios = true,
        ),
        PluginHookInfo(
            id = "theme/tokens",
            title = "主题 token 覆盖",
            description = "按排序键叠加 L1 主题 token；未知 token 忽略并记诊断。",
            kind = PluginHookKind.Waterfall,
            permission = "ui.contribute",
            milestone = PluginMilestone.D1,
            ios = true,
        ),
        PluginHookInfo(
            id = "ui/command",
            title = "命令面板动作",
            description = "命令面板（Ctrl+K）里追加 / 拦截插件命令。",
            kind = PluginHookKind.Serial,
            permission = "ui.contribute",
            milestone = PluginMilestone.D1,
            ios = false,
        ),
        PluginHookInfo(
            id = "page/render",
            title = "动态页面渲染",
            description = "按 pageId 返回 v3 页面组件树（受 schema 词表限制）。",
            kind = PluginHookKind.Serial,
            permission = "ui.contribute",
            milestone = PluginMilestone.D2,
            ios = true,
        ),
        PluginHookInfo(
            id = "page/action",
            title = "页面动作",
            description = "用户在插件页面触发按钮 / 列表项动作时回调。",
            kind = PluginHookKind.Serial,
            permission = "ui.contribute",
            milestone = PluginMilestone.D2,
            ios = true,
        ),
        PluginHookInfo(
            id = "app/ready",
            title = "启动就绪",
            description = "首帧稳定后广播，插件可在此初始化后台状态。",
            kind = PluginHookKind.Emit,
            permission = null,
            milestone = PluginMilestone.D2,
            ios = false,
        ),
        PluginHookInfo(
            id = "app/closing",
            title = "启动器关闭",
            description = "退出前广播，用于落盘与清理（有硬超时）。",
            kind = PluginHookKind.Emit,
            permission = null,
            milestone = PluginMilestone.D2,
            ios = false,
        ),
        PluginHookInfo(
            id = "instance/before-open",
            title = "打开实例前检查",
            description = "可返回允许 / 拒绝；只能否决，不能修改实例数据，超时视为允许。",
            kind = PluginHookKind.Waterfall,
            permission = "instance.guard",
            milestone = PluginMilestone.D2,
            ios = true,
        ),
        PluginHookInfo(
            id = "instance/before-edit",
            title = "编辑实例前检查",
            description = "编辑实例配置前的守卫钩子，语义同上。",
            kind = PluginHookKind.Waterfall,
            permission = "instance.guard",
            milestone = PluginMilestone.D2,
            ios = true,
        ),
        PluginHookInfo(
            id = "launch/prepare",
            title = "启动准备",
            description = "在启动参数组装前计算调优档位与启动属性。",
            kind = PluginHookKind.Serial,
            permission = "launch.tuning",
            milestone = PluginMilestone.D2,
            ios = true,
        ),
        PluginHookInfo(
            id = "launch/env",
            title = "启动环境变量",
            description = "合并静态 / 代码计算的环境变量，宿主保留变量在合并后统一剔除。",
            kind = PluginHookKind.Waterfall,
            permission = "launch.env",
            milestone = PluginMilestone.D2,
            ios = true,
        ),
        PluginHookInfo(
            id = "launch/jvmArgs",
            title = "追加 JVM 参数",
            description = "在主类之前追加裸 JVM 参数；宿主逐条审计并丢弃受保护参数。",
            kind = PluginHookKind.Waterfall,
            permission = "launch.args",
            milestone = PluginMilestone.D2,
            ios = true,
        ),
        PluginHookInfo(
            id = "launch/gameArgs",
            title = "追加游戏参数",
            description = "在游戏主类之后追加参数；受保护参数由宿主统一追加。",
            kind = PluginHookKind.Waterfall,
            permission = "launch.gameArgs",
            milestone = PluginMilestone.D2,
            ios = true,
        ),
        PluginHookInfo(
            id = "download/source",
            title = "追加下载源候选",
            description = "向下载引擎追加镜像候选 URL 模板；不能改变引擎顺序。",
            kind = PluginHookKind.Waterfall,
            permission = "download.source",
            milestone = PluginMilestone.D3,
            ios = true,
        ),
        PluginHookInfo(
            id = "download/pre-queue",
            title = "下载入队前",
            description = "下载任务入队前拦截；可拒绝或补充元数据（不写官方校验值）。",
            kind = PluginHookKind.Waterfall,
            permission = "download.fetch",
            milestone = PluginMilestone.D3,
            ios = false,
        ),
        PluginHookInfo(
            id = "network/request",
            title = "出站请求前",
            description = "只允许访问预声明域名；响应上限 8 MB。",
            kind = PluginHookKind.Waterfall,
            permission = "network.http",
            milestone = PluginMilestone.D3,
            ios = true,
        ),
    )
}
