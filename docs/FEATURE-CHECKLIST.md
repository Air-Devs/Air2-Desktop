# Air2 Desktop 功能实现清单

> 来源：审查员调研（Minecraft Wiki《使用第三方启动器游玩 Java 版》、PCL2 2.99.1.1 / PCL CE 2.15.1 更新日志、HMCL 官网功能页、Prism 11 官网、ATLauncher、MultiMC 0.6.16 changelog、2026 年国内整合包下载现状报道），结合 Air2-Desktop 现有代码整理。
> 优先级：P0 = MVP 必需，P1 = 与主流启动器对齐，P2 = 体验/生态增强。

## 零、行业结论

1. **合规红线**：PCL2 2.99.0.0（2026-10）因合规移除游戏本体在线下载，只保留本地版本导入；离线登录按 EULA 属未授权行为。Air2 需明确定位与授权提示，避免分发本体风险。
2. **国内镜像基建退化**：MCBBS 2024-03 闭站、BMCLAPI 2025-10 千兆节点停服；下载源必须多源可配、自动回退、断点续传。
3. **CurseForge 禁止第三方分发的模组会被跳过**：需生成缺失清单引导手动补齐，不能当成下载 Bug。
4. **平台基线**：Win10/11 x64、macOS 12+ x64/ARM64、Linux glibc x64/ARM64；Win7 与 32 位 x86 已被 JDK 21 + Compose 排除，Linux 建议补 AppImage / Flatpak。

## 一、功能清单

### 1. 版本 / 实例管理
- [P0] 实例 CRUD + 本地 versions 导入｜参考 Prism 硬隔离、HMCL 版本隔离｜每实例独立目录、目录名须与 JSON 同名、跨版本降级警告｜验收：多实例互不影响，删除不误删共享存档
- [P0] 版本 JSON 解析 / inheritsFrom 合并 / 规则过滤 / classpath｜HMCL / Prism｜递归合并 libraries、jvm/gameArguments、mainClass，处理 rules/os、mavenFiles｜验收：Forge/Fabric 子版本能拼出正确启动命令
- [P1] 分组 / 排序 / 收藏 / 搜索 / 自定义图标｜Prism / PCL｜分组拖放｜验收：筛选与批量启动正常
- [P1] 版本隔离与共享 .minecraft 双模式｜PCL / HMCL｜切换后路径重算｜验收：存档/Mod 路径正确

### 2. 下载与安装
- [P0] 版本清单（正式/快照/历史版）+ 资产/库/natives 下载与 SHA1 校验｜HMCL / 官方｜version_manifest_v2、并发 + 断点续传、校验失败自动重下｜验收：断网恢复可补齐，校验错有提示
- [P0] 多下载源（官方 / BMCLAPI / 自定义）+ 超时重试 + 代理｜PCL / HMCL｜超时 30s 可配、源切换不改哈希｜验收：主源失败自动回退并记日志
- [P0] 全局任务队列（暂停/继续/取消/重试/并发/限速）｜PCL「任务管理」｜队列持久化、去重、失败分类｜验收：重启可见未完成，暂停恢复有效
- [P1] .mrpack / .zip / MultiMC / CurseForge / HMCL 导入与拖拽｜HMCL 三格式导入导出｜无需解压｜验收：导入后可直接启动

### 3. 加载器安装
- [P0] Forge / NeoForge / Fabric / Quilt / OptiFine 安装｜HMCL / Prism｜Forge 1.20.1+ 用 installer 生成 install_profile.json；NeoForge/Forge 互斥、Fabric 需 API｜验收：安装后进主菜单且 Mod 生效
- [P1] 加载器升级 / 移除 / 冲突检测｜PCL 2.14｜避免误判加载器｜验收：冲突给明确选项而非静默失败

### 4. 账号与登录
- [P0] 微软 OAuth（PKCE / 设备码 / 二维码）+ 令牌刷新 + 多账号｜Prism 设备码、HMCL｜仅跳 login.live.com、令牌加密存储、绝不入日志｜验收：过期自动刷新，重启免登
- [P0] 离线登录 + authlib-injector 外置登录｜HMCL / BakaXL｜-javaagent 注入、离线 UUID 差异与在线服拒绝提示｜验收：LittleSkin 类认证服可登录进服
- [P1] 皮肤/披风预览更换、账号绑定实例｜PCL / HMCL｜切换即时生效

### 5. JRE 管理与内置 Java
- [P0] 内置探测（runtime/jre/java/runtimes）+ 系统 Java + 按版本选 Java（≤1.16→8，1.17–1.20.4→17，≥1.20.5→21，2026 新版本→25）｜HMCL 自动匹配｜校验可执行位与版本字符串、每实例可覆盖｜验收：缺 Java 时提示下载而非崩溃
- [P1] 托管 Java 下载（Adoptium / Microsoft）+ Java 管理页｜HMCL / Prism / 官方｜按架构选包、校验哈希、与启动器 jlink 运行时隔离｜验收：一键安装后自动选中
- [P1] JVM 参数预设（内存 / GC / 漏洞缓解参数）｜ATLauncher / HMCL｜参数在日志可核对

### 6. 启动参数与进程
- [P0] 命令行拼装与进程启动｜全平台｜Win 用 javaw、natives 按 OS 过滤、classpath 分隔符 Win `;` / Unix `:`｜验收：原版与各加载器均可启动
- [P0] 启动状态机与取消、退出码捕获｜PCL 2.14 Esc 取消、MultiMC 退出码解释｜取消不残留子进程｜验收：崩溃码有中文解释
- [P1] 多开 / 实例锁与 latest.log 冲突防护｜官方 MC-248288｜同实例重复启动有提示

### 7. Mod / 资源 / 光影 / 数据包
- [P1] Mod 启用禁用 / 删除 / 更新提醒 / 依赖冲突｜HMCL / Prism｜按 hash 匹配 Modrinth / CurseForge｜验收：禁用生效、缺依赖有提示
- [P1] 资源包 / 光影 / 数据包排序、截图与存档浏览备份｜Prism / PCL｜拖拽排序与备份还原可用

### 8. 整合包
- [P1] Modrinth / CurseForge / Technic / ATLauncher 安装更新与导出｜Prism 5 源、HMCL 多格式导出｜禁分发跳过清单、更新差异对比｜验收：导入可启动、缺件有清单
- [P2] 整合包增量更新（保留存档配置）｜Prism｜更新前后配置不丢

### 9. 存档与服务器
- [P1] 世界列表（版本/时间/大小）、备份还原、服务器延迟/版本匹配/收藏/直连｜PCL / Prism / HMCL｜验收：备份可还原，版本不匹配提示

### 10. 日志与崩溃分析
- [P0] 实时日志着色/过滤/搜索/复制/打开目录，crash-reports 与 hs_err 收集｜Prism / HMCL｜导出前脱敏 AccessToken（BakaXL 4.0.4）｜验收：诊断包不含令牌
- [P1] 崩溃规则分析（Java 版本、Mixin、Forge 安装不完整、重复 Mod、内存、GL/Vulkan）并定位可疑 Mod｜HMCL CrashReportAnalyzer、PCL｜验收：常见崩溃给中文原因与建议

### 11. 更新与自更新
- [P1] 启动器自更新（签名 / ECDSA 校验、回滚）｜PCL 2.99.1.0｜MSI 递增版本号 + 固定 upgradeUuid，macOS 签名公证｜验收：覆盖升级不丢设置、失败可回滚

### 12. 设置与持久化
- [P0] 补齐下载并发/限速/代理/日志级别/窗口位置记忆/界面缩放并持久化｜A2SettingsStore 已起步｜验收：重启全保留，导入导出可用
- [P1] 多语言（zh-CN / en-US）、主题背景、动效开关、无障碍（键盘导航/高对比/减少动态）｜HMCL / Prism｜验收：即时生效

### 13. 插件与扩展
- [P1] 保留现有 D0 契约/入口/管理页，D1–D4 渐进｜权限逐项授权、高危哈希绑定、可回滚｜验收：运行时未接入前不出现「已加载」误导文案

### 14. 安全与合规
- [P0] 凭据隔离、下载哈希校验、外链二次确认、EULA / 离线登录提示｜PCL CVE-2026-10701｜验收：日志与诊断包扫描无 token
- [P1] 本体签名校验、自定义源风险提示、第三方认证服风险提示

### 15. 桌面窗口 / 托盘 / 快捷键
- [P0] 已完成无边框、拖动缩放、最大化、托盘与关闭选择
- [P1] 补全局快捷键、窗口位置记忆、多屏 DPI 变化、macOS 菜单栏/Dock、Linux Wayland｜验收：跨屏/改缩放不飞出屏幕

## 二、技术坑清单

1. OAuth 令牌刷新与设备码、只走微软域；authlib-injector 兼容与离线 UUID 不一致会导致服务器背包/权限串号。
2. Forge/NeoForge installer 产出的 install_profile.json；inheritsFrom 递归合并与 rules/os 过滤；mavenFiles 与 libraries 语义不同。
3. natives 按 OS/arch 过滤解压；classpath 分隔符差异；Win 用 javaw 避免黑框。
4. Java 版本映射错误直接崩溃；jlink 精简运行时可能缺 JDK 模块（需 suggestModules 或 runDistributable 验证）。
5. 游戏资产/库用 SHA1，安装包/插件包用 SHA256；镜像重写 URL 不得改哈希。
6. 国内镜像不稳，必须多源 + 超时重试 + 代理；CurseForge API 鉴权变更需持续适配（Prism 11.0.3 已处理）。
7. 多开抢 `latest.log`（MC-248288）；旧版 Log4j 与跨版本存档降级损坏；日志脱敏防 AccessToken 泄露。
8. Windows MSI 覆盖升级需递增版本号；macOS 未签名有 Gatekeeper 警告；Windows 7 与 32 位 x86 不在支持范围。

## 三、建议实施顺序

1. P0 核心链路：实例硬隔离与 version JSON 合并 → 版本/资产/库下载与 SHA1 → Java 探测与内置 Java → 启动参数拼装与进程管理 → 微软 OAuth / 离线 / authlib-injector → 日志脱敏与崩溃收集。
2. P0 体验补齐：全局任务队列持久化、多下载源与回退、启动状态机与取消、设置项全部持久化。
3. P1 生态：加载器安装、Mod/资源/光影管理、整合包、存档与服务器、崩溃规则分析、自更新、多语言与无障碍。
4. P2：整合包增量更新、插件运行时 D1–D4、更多平台打包形态（AppImage/Flatpak）。

## 四、源码分析补充（PCL-CE / HMCL 仓库）

> 已克隆并分析 `PCL-Community/PCL-CE`（dev 分支，C#/.NET，`PCL.Core` + `PCL.Launcher`）与 `HMCL-Dev/HMCL`（main 分支，Java/JavaFX，`HMCLCore` + `HMCL`）。以下为仅靠搜索容易遗漏、但在源码中明确存在的模块与设计，建议纳入 Air2 Desktop 规划。

### 4.1 PCL-CE 源码要点
- **Java 探测多来源**（`PCL.Core/Minecraft/Java/Scanner/`）：除 `JAVA_HOME`/`PATH` 外，分别实现了 Windows 注册表扫描、`where` 命令扫描、Microsoft Store Java 扫描、Linux/MacOS 默认路径扫描；`JavaUserPreference` 记录用户偏好，`JavaManager/JavaService/JavaInstallation/JavaExecutableLayout` 管理多版本与来源。→ Air2 的 `JavaRuntimeDetector` 应补齐：Windows 注册表、Microsoft Store Java、macOS `/Library/Java/JavaVirtualMachines`、Linux `/usr/lib/jvm` 等常见路径扫描，并记录用户手动偏好。
- **Mod 解析器**（`PCL.Core/Minecraft/ModParser/`）：完整的 jar 元数据解析（Fabric/Forge/NeoForge/Quilt 元数据、`JarInJar` 嵌套 jar）、Maven 坐标、依赖类型（必需/可选/冲突/内置）、依赖解析与问题列表（`ModDependency`、`DependencyLink`、`JarProblem`、`Resolution/`）。→ Air2 的 Mod 管理不能只看文件名，需要读取 jar 内元数据做依赖与冲突分析。
- **存档编辑**（`PCL.Core/Minecraft/Saves/Editing/`）：`ISaveEditor` / `SaveChanges` 支持直接编辑存档（NBT 级），不只是备份。→ 可作为 P2 增强（改存档游戏模式、玩家数据等）。
- **游戏会话与日志观察**（`PCL.Core/Minecraft/Watcher/`）：`GameWatcherService`、`GameSession`、`GameLogParser`、`GameLogLevel`、`GameLogCounters` 持续解析游戏 stdout 日志，识别日志级别、统计错误/崩溃信号。→ Air2 启动后应有独立的日志观察器，实时解析并驱动崩溃检测与 UI 状态。
- **加密与凭据保护**（`PCL.Core/Utils/Encryption`、`Utils/Secret`）：AES-CBC / AES-GCM / ChaCha20-Poly1305 多套实现；按平台提供 `WindowsKeyProtector`（DPAPI）、`MacOsMachineId`、`UnixKeyProtector` 保护本地凭据。→ Air2 的令牌存储不能明文落盘，需按平台用系统密钥链/DPAPI 等保护。
- **联机与服务器探测**（`PCL.Core/Link/`）：`McPing` 服务器延迟/状态探测；`Lobby`、`EasyTier`、`BroadcastLocal/BroadcastListener` 等局域网发现与联机大厅能力。→ 服务器列表的延迟探测可参考 `McPing`；联机大厅属于 P2。
- **账户模型**（`PCL.Core/Minecraft/IdentityModel/`）：Microsoft OAuth（PKCE / OpenId）、Yggdrasil、Yggdrasil Connect 扩展、`Profile/Authentication`。→ 微软登录应优先 PKCE + 设备码；第三方认证除经典 Yggdrasil 外需兼容 Yggdrasil Connect（OAuth 风格）。
- **桌面集成**（`PCL.Launcher/UI/SystemIntegration/`）：`WindowStateStore`（窗口状态持久化）、`TaskbarProgress`（Windows/Linux 任务栏进度）、`LinuxDesktopEntry`（Linux 桌面入口）。→ Air2 应补窗口大小/位置持久化、任务栏进度（下载/启动）、Linux `.desktop` 安装项。
- **UI 基础设施**（`PCL.Core.UI/`）：独立动画系统（Easing/Motion/Animatable）、主题、背景（壁纸/自定义）、图标包（lucide）、本地化、通知/提示（Notifications/Hints）、Markdown 控件、对话框。→ 与 Air2 已有 MD3 主题/动效互补，可参考其背景与图标包设置。
- **页面结构**（`PCL.Launcher/Views/Pages/`）：`Homepage`（含 News）、`Instance`、`Download`（Version/Install/Loader/Comp/CompDetail/Favorites）、`Launch`、`Log`、`Select`、`Setup`、`Speed`（测速）、`Tools`、`Help`、`Crash`、`Diagnostics`。→ Air2 可补「测速/网络诊断」「帮助」「首次 Setup 引导」「Select 实例选择页」。

### 4.2 HMCL 源码要点
- **完整加载器安装器**（`HMCLCore/download/`）：`game`、`fabric`、`legacyfabric`、`forge`、`neoforge`、`quilt`、`optifine`、`cleanroom`、`liteloader` 各自独立的安装流程与依赖管理（`DependencyManager`、`GameBuilder`、`InstallStage`、`VersionMismatchException`）。→ Air2 应按加载器拆分安装器接口，而不是一个通用下载器硬编码。
- **下载基础设施**：`DownloadProvider`（官方/Mojang、BMCLAPI、平衡、镜像等来源可切换）、`DownloadCandidate(s)` 候选源回退、`CacheRepository/CacheIndex/ETagIndex` 本地缓存与 ETag 校验、`FileDownloadTask`/`FetchTask` 任务体系。→ Air2 下载器应内置「候选源列表 + 缓存索引 + ETag/哈希复用」，减少重复下载。
- **Mod/整合包生态**（`HMCLCore/addon/`、`modpack/`）：`AddonLoader`（mod/pack/resourcepack/shader/datapack）、`LocalAddonManager`、`RemoteAddonRepository`（Modrinth/CurseForge）、`AddonCheckUpdatesTask`；整合包支持 Curse、Modrinth、MultiMC、MCBBS、Server 自动更新五种 provider，并有 `ModpackUpdateTask`、`ModpackExportInfo`、`ModAdviser`（禁分发模组提示）。→ Air2 应把 Mod/资源/光影/数据包统一成 Addon 抽象；整合包 provider 化，并预留更新任务。
- **账户体系**（`HMCLCore/auth/`）：`AccountFactory`、`AccountID`、`CharacterSelector`（多角色选择）、`CredentialExpiredException`、`NoCharacterException` 等明确异常类型；`microsoft`/`offline`/`yggdrasil`/`authlibinjector` 分目录实现；`OAuth` 独立。→ Air2 账户层应显式建模错误类型（令牌过期/角色删除/未登录/服务器不可达），UI 才能给出准确提示。
- **启动核心**（`HMCLCore/launch/`）：`DefaultLauncher`、`Launcher`、`ExitWaiter`、`ProcessListener`、`StreamPump`、`CommandTooLongException`（Windows 命令行长度限制）、`ExecutionPolicyLimitException`、`PermissionException`。→ Air2 需处理 Windows 命令行超长（classpath 写参数文件或缩短）、进程流泵与退出等待。
- **游戏元数据建模**（`HMCLCore/game/`）：`CompatibilityRule`、`ExtractRules`、`OSRestriction`、`Library`、`Arguments/RuledArgument/StringArgument`、`LaunchManifestNormalizer`、`GameInstancePatch`、`JavaVersionConstraint`、`GraphicsAPI`（OpenGL/Vulkan）、`ProcessPriority`、`QuickPlayOption`、`WorldLockedException`、`GameDumpGenerator`。→ 版本合并时需支持 `ExtractRules`（natives 解压排除）、图形 API 选择、进程优先级、Quick Play（直接进世界/服务器）、世界锁检测。
- **崩溃与组件分析**：`CrashReportAnalyzer`、`GameComponentAnalyzer`、`GameComponentType`。→ 对应 Air2 的崩溃规则分析与实例完整性/组件检测。
- **Java 管理**（`HMCLCore/java/` + `HMCL/ui/main/JavaManagementPage`、`JavaInstallPage`、`JavaDownloadDialog`、`JavaRestorePage`）：`JavaRepository`、`JavaInfo`、`JavaRuntime`，带下载、修复、恢复默认。→ Air2 的 Java 管理页可对齐这套「探测/下载/修复/恢复」流程。
- **设置体系**（`HMCL/setting/`）：`SettingFileUtils`、`SettingsManager`、`SettingsMap`、`InheritableProperty`（实例继承全局设置）、`DownloadProviders`、`ProxyManager/ProxyType`、`GameDirectories/GameDirectoryManager`、`GameWindowType`、`LauncherVisibility`、`BackgroundType`、`ThemeColorType`、`FontManager`、`StyleSheets`、`GameSettingsPresets`、`LegacyConfigMigrator`。→ Air2 设置应支持「全局默认 + 实例覆盖」继承、代理配置、配置迁移与导入导出。
- **其他特色功能**：`ui/nbt`（NBT 编辑器）、`schematic`（投影/原理图）、`ui/skin`（3D 皮肤动画预览）、`terracotta`（联机大厅）、`ModTranslations`（模组中文名映射）、`WorldBackupTask/WorldExportPage`（世界备份导出）、`ModpackExportWizard`（导出向导）、`upgrade/`（启动器自更新）、`ui/download` 聚合搜索、按 ID 搜索、收藏夹。→ 多为 P2，可作为差异化功能候选。

### 4.3 对 Air2 Desktop 的补充建议（按优先级）
- **P0 增补**：
  - Java 探测补齐 Windows 注册表 / Microsoft Store / macOS `/Library/Java/JavaVirtualMachines` / Linux `/usr/lib/jvm` 与用户手动偏好；
  - 下载器支持「候选源列表 + 本地缓存/ETag + 哈希复用」，并处理 Windows 命令行超长（`CommandTooLongException` 同类问题）；
  - 日志观察器常驻解析游戏输出，驱动崩溃检测；
  - 凭据按平台用系统安全存储保护（Windows DPAPI、macOS Keychain、Linux Secret Service/文件权限）。
- **P1 增补**：
  - 加载器安装按 Fabric/Quilt/Forge/NeoForge/OptiFine/Cleanroom/LiteLoader 拆分安装器与依赖管理；
  - Addon 统一抽象（Mod/资源包/光影/数据包）+ jar 元数据解析（含 JarInJar 依赖）；
  - 整合包 provider 化（Curse/Modrinth/MultiMC/Server 更新）与导出向导；
  - 设置「全局 + 实例继承」模型与代理配置；账户显式错误类型；
  - 窗口状态持久化、任务栏进度、Linux `.desktop`；NBT 世界信息展示、世界锁检测、Quick Play。
- **P2 增补**：
  - 存档编辑（NBT 级）、皮肤 3D 预览、NBT 编辑器、原理图、联机大厅/局域网发现、测速与网络诊断页、模组中文名映射、启动器自更新。
