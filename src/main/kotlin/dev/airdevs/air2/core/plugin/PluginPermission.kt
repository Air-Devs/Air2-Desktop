package dev.airdevs.air2.core.plugin

/**
 * 权限风险级（与 iOS A2PluginPermission 的低 / 中 / 高危一一对应）。
 *
 * 低 / 中权限在安装页默认开启、可逐项关闭；高危（critical）权限默认关闭，
 * 必须逐项通过三步 5 秒确认才会写入授权记录，且授权绑定 packageHash。
 */
enum class PluginRisk(val label: String) {
    Low("低"),
    Medium("中"),
    Critical("高危"),
}

/** 桌面端生效里程碑：权限只有在对应里程碑的运行时接入后才会真正注入能力面。 */
enum class PluginMilestone(val code: String, val label: String) {
    D0("D0", "D0 安装与授权"),
    D1("D1", "D1 声明式插件"),
    D2("D2", "D2 JS 运行时"),
    D3("D3", "D3 深度集成"),
    D4("D4", "D4 原生模块"),
}

/**
 * 插件层级，由申请的权限推导而非作者声明：
 * 申请 ui.override 即 L2；申请 ui.contribute 即 L1；其余为 L0。
 */
enum class PluginLayer(val rank: Int, val label: String, val summary: String) {
    L0(0, "L0 数据层", "版本装饰、下载源候选、版本过滤"),
    L1(1, "L1 装饰层", "slot 注册、主题 token、页面入口"),
    L2(2, "L2 覆盖层", "hide / replace、整页替换、launch.overlay"),
}

data class PluginPermission(
    val id: String,
    val risk: PluginRisk,
    val milestone: PluginMilestone,
    val group: String,
    val title: String,
    val summary: String,
    val allowedOperations: List<String>,
    val boundary: String,
    val harmScenarios: List<String>,
)

/**
 * 组合风险规则：allOf 全部命中且 anyOf 任一命中（anyOf 为空时只看 allOf）。
 * hardReject = true 为安装期硬拒装；false 为安装页额外展示的组合提示。
 */
data class PluginRiskRule(
    val allOf: List<String>,
    val anyOf: List<String>,
    val reason: String,
    val hardReject: Boolean,
)

/** 高危权限授权记录：绑定 packageHash，包内容一旦变化即失效。 */
data class PluginPermissionGrant(
    val permissionId: String,
    val packageHash: String,
    val grantedAt: String,
    val method: String = METHOD_THREE_STEP,
    val hostVersion: String = PluginHost.HOST_VERSION,
) {
    companion object {
        const val METHOD_THREE_STEP = "three-step"
        const val METHOD_MIGRATED = "migrated"
    }
}

/**
 * Air2 权限目录（24 项，与 iOS A2PluginPermission.m 同名同风险级，里程碑按桌面端规划映射）。
 * 文案与硬边界是唯一权威来源：manifest 校验、安装页、安全模型页都从这里读取。
 */
object PluginPermissions {
    private const val G_LAUNCH = "启动"
    private const val G_FILES = "文件"
    private const val G_VERSION = "版本"
    private const val G_NETWORK = "网络与下载"
    private const val G_UI = "界面"
    private const val G_INSTANCE = "实例"
    private const val G_NATIVE = "原生与网页"

    val all: List<PluginPermission> = listOf(
        // ---- 启动类 ----
        PluginPermission(
            id = "launch.tuning",
            risk = PluginRisk.Medium,
            milestone = PluginMilestone.D2,
            group = G_LAUNCH,
            title = "启动调优",
            summary = "调整内存上下限、GC 与渲染开关（只能取宿主给的档位）。",
            allowedOperations = listOf(
                "选择宿主枚举内的 GC 与渲染选项",
                "在设备安全上限内调整堆内存",
            ),
            boundary = "不能写入枚举外的键值；-Xmx 会被宿主按设备物理内存钳制。",
            harmScenarios = listOf("把内存设得过高可能导致游戏启动即被系统杀掉。"),
        ),
        PluginPermission(
            id = "launch.properties",
            risk = PluginRisk.Medium,
            milestone = PluginMilestone.D2,
            group = G_LAUNCH,
            title = "带前缀的启动属性",
            summary = "写入 fml./fabric./mixin. 等白名单前缀的 JVM 系统属性。",
            allowedOperations = listOf("设置加载器 / 模组框架使用的系统属性"),
            boundary = "前缀白名单外的属性只能通过 launch.args 申请。",
            harmScenarios = listOf("错误的模组框架属性可能让游戏在加载模组阶段直接崩溃。"),
        ),
        PluginPermission(
            id = "launch.args",
            risk = PluginRisk.Critical,
            milestone = PluginMilestone.D2,
            group = G_LAUNCH,
            title = "追加 JVM 参数",
            summary = "在主类之前追加裸 JVM 参数，会逐条展示。",
            allowedOperations = listOf(
                "添加调试、性能或 JVM 行为相关参数",
                "参数会原样进入 JVM 命令行",
            ),
            boundary = "受保护参数与 -Dminecraft.api.*.host 仍被拒绝；agent / classpath / library.path 需另申请对应权限。",
            harmScenarios = listOf(
                "插件可以往 JVM 追加调试端口，让同一网络内的调试器接管游戏进程。",
                "错误的 JVM 参数可以让游戏在启动瞬间崩溃，且看起来像启动器的 bug。",
            ),
        ),
        PluginPermission(
            id = "launch.env",
            risk = PluginRisk.Medium,
            milestone = PluginMilestone.D2,
            group = G_LAUNCH,
            title = "设置环境变量",
            summary = "在 manifest 里静态声明进程环境变量。",
            allowedOperations = listOf("设置模组或图形库读取的环境变量"),
            boundary = "HOME / TMPDIR / JAVA_HOME / DYLD_* / JAVA_TOOL_OPTIONS 等宿主保留变量不可写。",
            harmScenarios = listOf("覆盖图形库变量可能让游戏黑屏而不是报错。"),
        ),
        PluginPermission(
            id = "launch.env.code",
            risk = PluginRisk.Critical,
            milestone = PluginMilestone.D2,
            group = G_LAUNCH,
            title = "由代码计算环境变量",
            summary = "每次启动时由插件代码计算环境变量，而不是静态声明。",
            allowedOperations = listOf(
                "根据设备或版本状态动态生成环境变量",
                "每次启动都会写一条脱敏诊断日志",
            ),
            boundary = "宿主保留变量同样禁止；插件不能借此读取账号信息。",
            harmScenarios = listOf(
                "插件可以在每次启动时改变游戏进程环境，行为难以复现。",
                "与任意 JVM 参数组合时，审计面会消失，因此宿主直接拒装该组合。",
            ),
        ),
        PluginPermission(
            id = "launch.classpath",
            risk = PluginRisk.Critical,
            milestone = PluginMilestone.D2,
            group = G_LAUNCH,
            title = "追加 classpath",
            summary = "向 -cp 追加插件自带或游戏目录内已有的条目。",
            allowedOperations = listOf(
                "加载插件自带的 Java 库",
                "追加游戏目录内已存在的 jar",
            ),
            boundary = "条目必须落在插件目录或游戏目录内；不允许指向沙箱外的绝对路径。",
            harmScenarios = listOf("插件可以替换游戏实际加载的类，等同于修改游戏代码。"),
        ),
        PluginPermission(
            id = "launch.libraryPath",
            risk = PluginRisk.Critical,
            milestone = PluginMilestone.D2,
            group = G_LAUNCH,
            title = "修改原生库路径",
            summary = "向 -Djava.library.path 追加目录。",
            allowedOperations = listOf("让游戏加载插件目录内的原生库"),
            boundary = "只能追加，不能替换宿主设置的原生库路径；插入顺序由宿主控制。",
            harmScenarios = listOf("插件可以把自己实现的库冒充成游戏依赖的原生库。"),
        ),
        PluginPermission(
            id = "launch.gameArgs",
            risk = PluginRisk.Critical,
            milestone = PluginMilestone.D2,
            group = G_LAUNCH,
            title = "追加游戏参数",
            summary = "在游戏主类之后追加 --server / --width 等参数。",
            allowedOperations = listOf(
                "自动连接指定服务器",
                "设置窗口尺寸等游戏参数",
            ),
            boundary = "不能注入 JVM 参数；--accessToken / --uuid / --username 等受保护参数不可写。",
            harmScenarios = listOf(
                "插件可以把你自动送进它指定的服务器。",
                "与 JVM 参数权限同时申请时无法给出可信边界，宿主直接拒装该组合。",
            ),
        ),
        PluginPermission(
            id = "java.agent",
            risk = PluginRisk.Critical,
            milestone = PluginMilestone.D2,
            group = G_LAUNCH,
            title = "Java agent 注入",
            summary = "通过 -javaagent 等方式向游戏进程注入 Java 代码。",
            allowedOperations = listOf(
                "加载插件目录或游戏目录内的 agent jar",
                "使用调试用途的 JDWP 参数",
            ),
            boundary = "路径必须在插件目录或游戏目录内；jar 必须在 manifest.files 清单里并通过哈希校验。",
            harmScenarios = listOf(
                "插件可以向游戏进程注入任意 Java 代码，等同于把游戏进程交给它。",
                "调试端口可能被同一网络内的其他设备连接。",
            ),
        ),

        // ---- 文件类 ----
        PluginPermission(
            id = "files.game.read",
            risk = PluginRisk.Medium,
            milestone = PluginMilestone.D3,
            group = G_FILES,
            title = "读取游戏文件",
            summary = "只读 options.txt、config、logs、mods、资源包、光影、存档与蓝图。",
            allowedOperations = listOf(
                "读取配置与日志用于诊断",
                "读取 mods / 资源包 / 光影 / 存档内容",
            ),
            boundary = "不得读取 libraries 下的 jar 本体；不得读取账号或 token 文件。",
            harmScenarios = listOf("插件可以把你的存档或服务器地址读取出来，并在有网络权限时发送出去。"),
        ),
        PluginPermission(
            id = "files.game.write.config",
            risk = PluginRisk.Medium,
            milestone = PluginMilestone.D3,
            group = G_FILES,
            title = "写入游戏配置",
            summary = "写 options.txt、config/**、mods/**/*.toml、servers.dat 等配置类文件。",
            allowedOperations = listOf(
                "修改游戏设置",
                "修改模组配置文件",
            ),
            boundary = "目标路径必须命中配置白名单；写入走临时文件 + rename；单次不超过 4 MB。",
            harmScenarios = listOf("错误的配置可能让游戏无法启动或重置你的按键设置。"),
        ),
        PluginPermission(
            id = "files.game.write.content",
            risk = PluginRisk.Critical,
            milestone = PluginMilestone.D3,
            group = G_FILES,
            title = "写入游戏内容文件",
            summary = "写 mods/*.jar、资源包、光影、存档与蓝图等内容类文件。",
            allowedOperations = listOf(
                "安装或替换 mod jar",
                "写入资源包 / 光影 / 存档 / 蓝图",
            ),
            boundary = "不得写入 libraries；覆盖 jar 前会复制到宿主备份区以便回滚。",
            harmScenarios = listOf("插件可以把任意 mod 的 jar 换成自己的代码；下次启动游戏时这些代码会运行。"),
        ),
        PluginPermission(
            id = "files.export",
            risk = PluginRisk.Medium,
            milestone = PluginMilestone.D3,
            group = G_FILES,
            title = "导出文件",
            summary = "把插件已经能读的文件交给用户选择的位置。",
            allowedOperations = listOf(
                "导出整合包、日志或配置",
                "经宿主保存对话框选择目标位置",
            ),
            boundary = "只能导出插件已能读的 token；必须经过宿主文件保存对话框；不能指定任意落盘路径。",
            harmScenarios = listOf("导出前会展示文件清单，但用户仍可能把含隐私的日志发给别人。"),
        ),

        // ---- 版本类 ----
        PluginPermission(
            id = "version.decorate",
            risk = PluginRisk.Low,
            milestone = PluginMilestone.D1,
            group = G_VERSION,
            title = "版本显示装饰",
            summary = "修改版本列表的标题、副标题、徽标与图标，只影响展示。",
            allowedOperations = listOf("给版本加自定义标签或图标"),
            boundary = "只影响展示层，不落盘；宿主保留真实名称，详情页可切换查看。",
            harmScenarios = listOf("插件可以让某个版本看起来像另一个版本。"),
        ),
        PluginPermission(
            id = "version.patch",
            risk = PluginRisk.Critical,
            milestone = PluginMilestone.D3,
            group = G_VERSION,
            title = "修改版本内容",
            summary = "向版本目录写入补丁文件，或修改 version.json 的本地副本。",
            allowedOperations = listOf(
                "为特定版本应用补丁文件",
                "修改本地版本元数据副本",
            ),
            boundary = "不得修改 .jar 本体与 libraries；每次修改记录到 patches.log；详情页常驻「已被插件修改」徽标。",
            harmScenarios = listOf("插件可以改版本元数据，让启动器显示的和实际运行的不是同一个版本。"),
        ),
        PluginPermission(
            id = "version.filter",
            risk = PluginRisk.Low,
            milestone = PluginMilestone.D1,
            group = G_VERSION,
            title = "过滤版本列表",
            summary = "按规则隐藏或置灰版本。",
            allowedOperations = listOf(
                "隐藏不兼容的版本",
                "把版本标记为不可用",
            ),
            boundary = "只影响展示与选择，不删除文件；隐藏项可以在设置里一键显示。",
            harmScenarios = listOf("插件可能让你以为某个版本不存在。"),
        ),

        // ---- 网络与下载 ----
        PluginPermission(
            id = "network.http",
            risk = PluginRisk.Medium,
            milestone = PluginMilestone.D3,
            group = G_NETWORK,
            title = "出站网络请求",
            summary = "向 manifest 预声明的域名发起 GET / POST。",
            allowedOperations = listOf("从插件声明的服务获取数据"),
            boundary = "域名必须在安装时列出；禁止 file:// 与内网段；响应不超过 8 MB。",
            harmScenarios = listOf("插件可以把你的游戏配置或日志发送到它声明的域名。"),
        ),
        PluginPermission(
            id = "download.source",
            risk = PluginRisk.Medium,
            milestone = PluginMilestone.D3,
            group = G_NETWORK,
            title = "追加下载源",
            summary = "向下载引擎追加镜像候选 URL 模板。",
            allowedOperations = listOf("添加第三方镜像源"),
            boundary = "只能追加候选，不能修改引擎顺序；不参与官方文件的完整性校验。",
            harmScenarios = listOf("镜像可能返回被替换过的文件，完整性校验只能发现与官方清单不一致。"),
        ),
        PluginPermission(
            id = "download.fetch",
            risk = PluginRisk.Medium,
            milestone = PluginMilestone.D3,
            group = G_NETWORK,
            title = "发起下载任务",
            summary = "由插件发起一次下载，落到插件缓存。",
            allowedOperations = listOf("下载插件需要的资源文件"),
            boundary = "必须同时申请 network.http；域名仍受预声明约束；单文件不超过 512 MB。",
            harmScenarios = listOf("插件可以在后台消耗流量并把文件写进它的缓存。"),
        ),

        // ---- 界面类 ----
        PluginPermission(
            id = "ui.contribute",
            risk = PluginRisk.Low,
            milestone = PluginMilestone.D1,
            group = G_UI,
            title = "贡献界面组件",
            summary = "往宿主 slot 放语义组件、覆盖主题 token、注册插件页面。",
            allowedOperations = listOf(
                "在首页、版本页、设置页添加组件",
                "注册一个插件页面",
            ),
            boundary = "只能用宿主词表里的 slot / component / icon；页面顶部的插件横幅由宿主绘制，不能隐藏。",
            harmScenarios = listOf("插件可以让界面出现你不认识的入口或按钮。"),
        ),
        PluginPermission(
            id = "ui.override",
            risk = PluginRisk.Medium,
            milestone = PluginMilestone.D1,
            group = G_UI,
            title = "替换宿主界面",
            summary = "隐藏或替换宿主界面、整页替换、替换启动遮罩内容。",
            allowedOperations = listOf(
                "用插件页面替换版本列表",
                "隐藏不需要的宿主入口",
            ),
            boundary = "不得隐藏插件管理、安全模式横幅、插件页面横幅、取消启动与启动失败页。",
            harmScenarios = listOf("插件可以让界面看起来不像 Air2，诱导你在错误的页面输入信息。"),
        ),

        // ---- 实例类 ----
        PluginPermission(
            id = "instance.guard",
            risk = PluginRisk.Medium,
            milestone = PluginMilestone.D2,
            group = G_INSTANCE,
            title = "实例检查钩子",
            summary = "在打开或编辑实例前检查并返回允许 / 拒绝。",
            allowedOperations = listOf(
                "在启动前检查实例完整性",
                "拒绝不满足条件的实例",
            ),
            boundary = "只能否决，不能修改实例数据；不得读取账号；超时视为允许。",
            harmScenarios = listOf("插件可能以检查为名阻止你打开某个实例。"),
        ),

        // ---- D4 ----
        PluginPermission(
            id = "native.module",
            risk = PluginRisk.Critical,
            milestone = PluginMilestone.D4,
            group = G_NATIVE,
            title = "原生模块",
            summary = "装载插件自带的本地库（.dll / .dylib / .so）。",
            allowedOperations = listOf("调用宿主导出的 air2_plugin_abi_v1 符号表（JNI）"),
            boundary = "仅当宿主支持原生模块时可申请；ABI 版本必须匹配；不能访问未导出符号。",
            harmScenarios = listOf(
                "原生代码可以读写宿主进程内存，等同于把整个启动器交给它。",
                "不匹配的 ABI 会直接拒绝装载，但恶意代码仍可能在 ABI 检查前执行。",
            ),
        ),
        PluginPermission(
            id = "ui.web",
            risk = PluginRisk.Critical,
            milestone = PluginMilestone.D4,
            group = G_NATIVE,
            title = "内嵌网页",
            summary = "使用内嵌浏览器组件承载插件页面。",
            allowedOperations = listOf("在插件页面内显示网页内容"),
            boundary = "禁止 file://；必须独立进程或强隔离；只能出现在插件页面内。",
            harmScenarios = listOf("网页内容可以伪装成 Air2 界面，诱导你输入账号或密码。"),
        ),
    )

    val byId: Map<String, PluginPermission> = all.associateBy { it.id }

    val critical: List<PluginPermission> = all.filter { it.risk == PluginRisk.Critical }

    /** 纯 JSON 插件允许申请的权限集合（不执行代码，只能是声明式贡献）。 */
    val jsonPluginIds: Set<String> = setOf(
        "version.decorate", "download.source", "version.filter", "ui.contribute", "ui.override",
    )

    /** 安装期硬拒装规则（与 iOS A2PluginPermission 完全一致）。 */
    val hardRejectRules: List<PluginRiskRule> = listOf(
        PluginRiskRule(
            allOf = listOf("launch.args", "java.agent"),
            anyOf = emptyList(),
            reason = "launch.args + java.agent：args 可以直接再塞一条 -javaagent=，让 java.agent 的路径白名单与哈希校验形同虚设。",
            hardReject = true,
        ),
        PluginRiskRule(
            allOf = listOf("launch.args", "launch.classpath"),
            anyOf = emptyList(),
            reason = "launch.args + launch.classpath：-cp 可以直接写在 args 里，classpath 的目录约束会被绕过。",
            hardReject = true,
        ),
        PluginRiskRule(
            allOf = listOf("launch.args", "launch.env.code"),
            anyOf = emptyList(),
            reason = "launch.args + launch.env.code：任意参数 + 任意代码路径，审计面消失。",
            hardReject = true,
        ),
        PluginRiskRule(
            allOf = listOf("launch.gameArgs", "launch.args"),
            anyOf = emptyList(),
            reason = "launch.gameArgs + launch.args：两段参数面同时开放时，插件可以把游戏参数伪装成 JVM 参数，宿主无法给出边界。",
            hardReject = true,
        ),
        PluginRiskRule(
            allOf = listOf("native.module"),
            anyOf = listOf(
                "launch.args",
                "launch.classpath",
                "launch.libraryPath",
                "launch.env.code",
                "launch.gameArgs",
            ),
            reason = "native.module + 启动参数/库路径权限：原生模块已经能改宿主进程符号面，再叠加任意启动参数后无法归因。",
            hardReject = true,
        ),
        PluginRiskRule(
            allOf = listOf("ui.web", "native.module"),
            anyOf = emptyList(),
            reason = "ui.web + native.module：不可信网页内容与原生代码直接打通。",
            hardReject = true,
        ),
        PluginRiskRule(
            allOf = listOf("version.patch", "download.source"),
            anyOf = emptyList(),
            reason = "version.patch + download.source：下载源可投递伪造文件，版本补丁再改元数据，等于把冒充做成流水线。",
            hardReject = true,
        ),
    )

    /** 组合提示（不拒装，但必须在安装页额外展示）。 */
    val warningRules: List<PluginRiskRule> = listOf(
        PluginRiskRule(
            allOf = listOf("files.game.read", "network.http"),
            anyOf = emptyList(),
            reason = "该插件可以读取游戏配置 / 日志 / 存档 / mods，并把内容发送到它声明的域名。",
            hardReject = false,
        ),
        PluginRiskRule(
            allOf = listOf("files.game.read", "files.export"),
            anyOf = emptyList(),
            reason = "该插件可以把游戏文件交给你选择的位置。",
            hardReject = false,
        ),
        PluginRiskRule(
            allOf = listOf("launch.classpath", "launch.libraryPath"),
            anyOf = emptyList(),
            reason = "该插件可以替换原生库解析路径，并追加 classpath 条目。",
            hardReject = false,
        ),
        PluginRiskRule(
            allOf = listOf("files.game.write.content", "version.patch"),
            anyOf = emptyList(),
            reason = "该插件既能换 mod 文件，也能改版本元数据；版本详情页会常驻「已被插件修改」徽标。",
            hardReject = false,
        ),
        PluginRiskRule(
            allOf = listOf("ui.web", "network.http"),
            anyOf = emptyList(),
            reason = "插件页面可以加载远端内容。",
            hardReject = false,
        ),
        PluginRiskRule(
            allOf = listOf("java.agent"),
            anyOf = emptyList(),
            reason = "java.agent：可向游戏进程注入任意 Java 代码。",
            hardReject = false,
        ),
        PluginRiskRule(
            allOf = listOf("native.module"),
            anyOf = emptyList(),
            reason = "native.module：这是未审核的原生代码，可以读写宿主进程内存。",
            hardReject = false,
        ),
    )

    fun find(permissionId: String): PluginPermission? = byId[permissionId]

    fun isKnown(permissionId: String): Boolean = byId.containsKey(permissionId)

    fun isCritical(permissionId: String): Boolean = byId[permissionId]?.risk == PluginRisk.Critical

    /** 匹配规则：allOf 全部命中且 anyOf 任一命中（anyOf 为空表示只看 allOf）。 */
    fun matches(rule: PluginRiskRule, permissionIds: Set<String>): Boolean =
        rule.allOf.all { it in permissionIds } && (rule.anyOf.isEmpty() || rule.anyOf.any { it in permissionIds })

    fun hardRejectReason(permissionIds: Collection<String>): String? {
        val set = permissionIds.toSet()
        return hardRejectRules.firstOrNull { matches(it, set) }?.reason
    }

    fun warningNotes(permissionIds: Collection<String>): List<String> {
        val set = permissionIds.toSet()
        return warningRules.filter { matches(it, set) }.map { it.reason }
    }

    fun layerFor(permissionIds: Collection<String>): PluginLayer {
        val set = permissionIds.toSet()
        return when {
            "ui.override" in set -> PluginLayer.L2
            "ui.contribute" in set -> PluginLayer.L1
            else -> PluginLayer.L0
        }
    }

    fun criticalPermissions(permissionIds: Collection<String>): List<PluginPermission> =
        permissionIds.mapNotNull { byId[it] }.filter { it.risk == PluginRisk.Critical }

    /** 权限目录按分组展开（保留声明顺序），供安全模型页与管理页使用。 */
    fun grouped(): List<Pair<String, List<PluginPermission>>> {
        val order = all.map { it.group }.distinct()
        return order.map { group -> group to all.filter { it.group == group } }
    }
}
