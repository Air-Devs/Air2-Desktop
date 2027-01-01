# Air2 Desktop 功能实现清单

> 来源：审查员调研（Minecraft Wiki《使用第三方启动器游玩 Java 版》、PCL2 2.99.1.1 / PCL CE 2.15.1 更新日志、HMCL 官网功能页、Prism 11 官网、ATLauncher、MultiMC 0.6.16 changelog、2026 年国内整合包下载现状报道），并结合 PCL-CE 与 HMCL 源码分析、Air2-Desktop 现有代码整理。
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
- [P1] 分组 / 排序 / 收藏 / 搜索 / 自定义图标｜Prism / PCL｜分组拖放｜验收：筛选与批量启动正常 （核心逻辑已实现，未接入 UI）
- [P1] 版本隔离与共享 .minecraft 双模式｜PCL / HMCL｜切换后路径重算｜验收：存档/Mod 路径正确 （核心逻辑已实现，未接入 UI）
- [P1] 实例组件完整性与世界锁检测｜HMCL `GameComponentAnalyzer`、`WorldLockedException`｜检测实例文件完整性、游戏运行时锁定世界并提示｜验收：损坏组件可定位，世界被占用时给出明确提示 （核心逻辑已实现，未接入 UI；仅检查目录/版本文件存在性，不含库/资产逐项校验与一键修复；WorldLock 仅检测 session.lock）
- [P1] Quick Play（直接进入世界/服务器）与图形 API 选择（OpenGL/Vulkan）｜HMCL `QuickPlayOption`、`GraphicsAPI`｜启动参数携带 quickPlay 选项｜验收：可从实例直接进入指定世界/服务器 （未实现，待启动核心）
- [P2] 分组/实例继承设置｜HMCL `InheritableProperty`｜全局默认 + 实例覆盖｜验收：修改全局默认不影响已覆盖实例

### 2. 下载与安装
- [P0] 版本清单（正式/快照/历史版）+ 资产/库/natives 下载与 SHA1 校验｜HMCL / 官方｜version_manifest_v2、并发 + 断点续传、校验失败自动重下｜验收：断网恢复可补齐，校验错有提示
- [P0] 多下载源（官方 / BMCLAPI / 自定义）+ 超时重试 + 代理｜PCL / HMCL｜超时 30s 可配、源切换不改哈希｜验收：主源失败自动回退并记日志
- [P0] 全局任务队列（暂停/继续/取消/重试/并发/限速）｜PCL「任务管理」｜队列持久化、去重、失败分类｜验收：重启可见未完成，暂停恢复有效
- [P1] .mrpack / .zip / MultiMC / CurseForge / HMCL 导入与拖拽｜HMCL 三格式导入导出｜无需解压｜验收：导入后可直接启动 （格式识别与解析已实现：`core/modpack`；拖拽与解压安装待接入）
- [P1] 本地下载缓存与 ETag 复用｜HMCL `CacheRepository/CacheIndex/ETagIndex`、PCL-CE `IO/Storage/Cache`｜按哈希/ETag 复用已下载文件，镜像切换不改哈希｜验收：重复安装不重复下载，缓存可清理 （核心逻辑已实现，未接入下载器；按 URL 索引与 SHA1 匹配，未实现 HTTP ETag 条件请求与磁盘内容校验）
- [P1] 下载任务持久化与并发/限速配置｜PCL-CE 任务管理、HMCL `FileDownloadTask`｜队列状态落盘、失败分类｜验收：重启后恢复未完成任务 （核心逻辑已实现，未接入下载执行；支持持久化/去重/并发上限/暂停恢复，重启时 RUNNING 任务复位为 QUEUED；无实际限速实现）
- [P2] 启动器测速与网络诊断页｜PCL-CE `Speed` 页｜测各下载源延迟/速度｜验收：能给出来源推荐

### 3. 加载器安装
- [P0] Forge / NeoForge / Fabric / Quilt / OptiFine 安装｜HMCL / Prism｜Forge 1.20.1+ 用 installer 生成 install_profile.json；NeoForge/Forge 互斥、Fabric 需 API｜验收：安装后进主菜单且 Mod 生效
- [P1] 加载器升级 / 移除 / 冲突检测｜PCL 2.14｜避免误判加载器｜验收：冲突给明确选项而非静默失败 （未实现，待加载器安装器）
- [P1] 加载器安装器按类型拆分并统一接口｜HMCL `download/{fabric,legacyfabric,forge,neoforge,quilt,optifine,cleanroom,liteloader}`、`DependencyManager/GameBuilder/InstallStage`｜每种加载器独立安装流程与依赖管理｜验收：新增加载器只需实现接口 （未实现，待加载器安装器）

### 4. 账号与登录
- [P0] 微软 OAuth（PKCE / 设备码 / 二维码）+ 令牌刷新 + 多账号｜Prism 设备码、HMCL｜仅跳 login.live.com、令牌加密存储、绝不入日志｜验收：过期自动刷新，重启免登
- [P0] 离线登录 + authlib-injector 外置登录｜HMCL / BakaXL｜-javaagent 注入、离线 UUID 差异与在线服拒绝提示｜验收：LittleSkin 类认证服可登录进服
- [P1] 皮肤/披风预览更换、账号绑定实例｜PCL / HMCL｜切换即时生效 （仅皮肤/披风数据更新核心逻辑已实现，未接入 UI；账号绑定实例待实现）
- [P1] 账户错误类型显式建模｜HMCL `CredentialExpiredException`、`NoCharacterException`、`NotLoggedInException`、`ServerDisconnectException` 等｜区分令牌过期/角色删除/未登录/服务器不可达｜验收：UI 给出对应中文提示与操作 （核心逻辑已实现，未接入 UI）
- [P1] 多角色选择｜HMCL `CharacterSelector`｜同一账号多角色切换｜验收：切换后启动使用所选角色 （核心逻辑已实现，未接入 UI）
- [P2] 3D 皮肤预览｜HMCL `ui/skin`｜动画播放/旋转预览｜验收：皮肤与披风正确渲染

### 5. JRE 管理与内置 Java
- [P0] 内置探测（runtime/jre/java/runtimes）+ 系统 Java + 按版本选 Java（≤1.16→8，1.17–1.20.4→17，≥1.20.5→21，2026 新版本→25）｜HMCL 自动匹配｜校验可执行位与版本字符串、每实例可覆盖｜验收：缺 Java 时提示下载而非崩溃
- [P0] 多来源 Java 扫描与用户偏好｜PCL-CE `Java/Scanner`（Windows 注册表、`where`、Microsoft Store Java、Linux/macOS 默认路径、PATH）、`JavaUserPreference`｜记录用户手动指定/偏好｜验收：常见安装位置的 Java 都能被探测到
- [P1] 托管 Java 下载（Adoptium / Microsoft）+ Java 管理页｜HMCL `JavaRepository/JavaInfo` 及 `JavaManagementPage`、`JavaInstallPage`、`JavaRestorePage`｜按架构选包、校验哈希、与启动器 jlink 运行时隔离｜验收：一键安装后自动选中 （仅下载描述生成已实现；实际下载与管理页待接入）
- [P1] JVM 参数预设（内存 / GC / 漏洞缓解参数）｜ATLauncher / HMCL｜参数在日志可核对｜验收：实例可覆盖预设 （核心逻辑已实现，未接入 UI）

### 6. 启动参数与进程
- [P0] 命令行拼装与进程启动｜全平台｜Win 用 javaw、natives 按 OS 过滤、classpath 分隔符 Win `;` / Unix `:`｜验收：原版与各加载器均可启动
- [P0] 启动状态机与取消、退出码捕获｜PCL 2.14 Esc 取消、MultiMC 退出码解释｜取消不残留子进程｜验收：崩溃码有中文解释
- [P1] 多开 / 实例锁与 latest.log 冲突防护｜官方 MC-248288｜同实例重复启动有提示 （实例锁核心逻辑已实现，未接入启动流程；原子创建锁文件，未实现跨进程 PID 存活探测）
- [P0] Windows 命令行超长处理｜HMCL `CommandTooLongException`｜classpath/参数过长时改用参数文件或缩短路径｜验收：大量 Mod 时仍可启动
- [P1] 进程流泵与退出等待、进程优先级｜HMCL `StreamPump`、`ExitWaiter`、`ProcessListener`、`ProcessPriority`｜stdout/stderr 实时转发，可设优先级｜验收：日志实时可见，退出码正确 （仅退出码解释已实现；流泵、退出等待与进程优先级待启动核心）
- [P1] 常驻游戏日志观察器｜PCL-CE `GameWatcherService/GameSession/GameLogParser/GameLogCounters`｜解析日志级别、统计错误/崩溃信号并驱动 UI｜验收：崩溃/警告能即时识别 （核心逻辑已实现，未接入启动流程）
- [P2] 联机大厅 / 局域网发现｜PCL-CE `Link/{Lobby,EasyTier,BroadcastLocal,McPing}`、HMCL `terracotta`｜局域网广播、联机大厅、服务器延迟探测｜验收：同局域网可发现并连接

### 7. Mod / 资源 / 光影 / 数据包
- [P1] Mod 启用禁用 / 删除 / 更新提醒 / 依赖冲突｜HMCL / Prism｜按 hash 匹配 Modrinth / CurseForge｜验收：禁用生效、缺依赖有提示 （启停/删除与依赖冲突检查核心逻辑已实现，未接入 UI；更新提醒待资源 API）
- [P1] Addon 统一抽象（Mod/资源包/光影/数据包）｜HMCL `AddonLoader`、`LocalAddonManager`、`RemoteAddonRepository`、`AddonCheckUpdatesTask`｜统一安装/启停/更新检查｜验收：四类资源共用一套管理流程（核心逻辑已实现多目录扫描与 Mod 启停/删除，未接入 UI；统一安装与远程更新检查待资源 API）
- [P1] Mod jar 元数据解析与依赖解析｜PCL-CE `ModParser`（JarInJar、Maven 坐标、依赖类型/冲突、问题列表）｜读取 Fabric/Forge/NeoForge/Quilt 元数据｜验收：能识别缺失依赖、重复 Mod 与冲突 （核心逻辑已实现，未接入 UI；解析 Fabric/Quilt/Forge/NeoForge/旧 Forge 元数据，依赖检查支持缺失/重复/简化版本约束/服务端 side 跳过）
- [P1] 资源包 / 光影 / 数据包排序、截图与存档浏览备份｜Prism / PCL｜拖拽排序与备份还原可用
- [P1] 模组中文名映射｜HMCL `ModTranslations`｜按 Modrinth/CurseForge 映射中文名｜验收：列表显示中文名 （核心逻辑已实现，当前为内置静态表，未接远程映射）
- [P2] 收藏夹与聚合搜索｜HMCL 聚合搜索、PCL-CE `Favorites`｜跨来源搜索并收藏｜验收：可收藏并快速定位

### 8. 整合包
- [P1] Modrinth / CurseForge / Technic / ATLauncher 安装更新与导出｜Prism 5 源、HMCL 多格式导出｜禁分发跳过清单、更新差异对比｜验收：导入可启动、缺件有清单
- [P1] 整合包 provider 化（Curse/Modrinth/MultiMC/MCBBS/Server 自动更新）｜HMCL `modpack/*`、`ModpackUpdateTask`、`ModpackExportInfo`、`ModAdviser`｜每种格式独立 provider，导出向导｜验收：新增格式不改主流程 （格式识别已实现 4 种 provider；仅 Modrinth 解析文件清单，CurseForge/HMCL/MultiMC 仅解析名称/版本，MCBBS/Server 更新待接入）
- [P2] 整合包增量更新（保留存档配置）｜Prism｜更新前后配置不丢

### 9. 存档与服务器
- [P1] 世界列表（版本/时间/大小）、备份还原、服务器延迟/版本匹配/收藏/直连｜PCL / Prism / HMCL｜验收：备份可还原，版本不匹配提示 （世界列表/备份/还原核心逻辑已实现，未接入 UI；备份拒绝热存档、还原采用临时目录替换并校验路径穿越；服务器收藏/直连待接入）
- [P1] 服务器延迟/状态探测｜PCL-CE `Link/McPing`｜解析服务器 MOTD/延迟/在线人数｜验收：列表显示延迟与状态
- [P2] 存档 NBT 级编辑｜PCL-CE `Saves/Editing`、HMCL `ui/nbt`、`schematic`｜修改游戏模式/玩家数据、NBT 编辑器、原理图｜验收：修改后存档可正常加载

### 10. 日志与崩溃分析
- [P0] 实时日志着色/过滤/搜索/复制/打开目录，crash-reports 与 hs_err 收集｜Prism / HMCL｜导出前脱敏 AccessToken（BakaXL 4.0.4）｜验收：诊断包不含令牌
- [P1] 崩溃规则分析（Java 版本、Mixin、Forge 安装不完整、重复 Mod、内存、GL/Vulkan）并定位可疑 Mod｜HMCL `CrashReportAnalyzer`、PCL｜验收：常见崩溃给中文原因与建议
- [P1] 实例组件完整性分析｜HMCL `GameComponentAnalyzer/GameComponentType`、`GameDumpGenerator`｜检查库/资源/加载器组件是否齐全｜验收：缺失组件可一键修复 （核心逻辑已实现，未接入 UI）
- [P2] 测速/网络诊断与帮助页｜PCL-CE `Speed`、`Help`、`Diagnostics`｜测下载源速度、常见问题引导｜验收：网络异常可定位

### 11. 更新与自更新
- [P1] 启动器自更新（签名 / ECDSA 校验、回滚）｜PCL 2.99.1.0、HMCL `upgrade/`｜MSI 递增版本号 + 固定 upgradeUuid，macOS 签名公证｜验收：覆盖升级不丢设置、失败可回滚 （清单与 SHA-256/签名校验、版本比较核心逻辑已实现；尚未内置可信公钥，下载替换与回滚待接入）

### 12. 设置与持久化
- [P0] 补齐下载并发/限速/代理/日志级别/窗口位置记忆/界面缩放并持久化｜A2SettingsStore 已起步｜验收：重启全保留，导入导出可用
- [P0] 全局默认 + 实例覆盖的继承式设置｜HMCL `InheritableProperty`、`SettingsManager`、`SettingsMap`｜实例可覆盖全局默认｜验收：修改全局不影响已覆盖实例
- [P1] 代理配置（HTTP/SOCKS5、类型、认证）｜HMCL `ProxyManager/ProxyType`｜下载与登录共用｜验收：代理设置生效并持久化 （配置模型核心逻辑已实现，未接入 UI；代理地址/端口/用户名写入配置，密码存入 AES-GCM 加密凭据存储并在加载时恢复，导出时脱敏）
- [P1] 配置迁移与导入导出｜HMCL `LegacyConfigMigrator`、`GameSettingsPresets`｜旧版本配置迁移、预设｜验收：导入后设置完整 （核心逻辑已实现，未接入 UI）
- [P1] 多语言（zh-CN / en-US）、主题背景、动效开关、无障碍（键盘导航/高对比/减少动态）｜HMCL / Prism、PCL-CE `Theme/Background/IconPacks`｜验收：即时生效
- [P1] 窗口状态持久化与任务栏进度｜PCL-CE `WindowStateStore`、`TaskbarProgress`（Windows/Linux）、`LinuxDesktopEntry`｜记住位置/大小、任务栏显示下载/启动进度、Linux 桌面入口｜验收：重启恢复窗口位置 （仅窗口状态模型已实现；窗口记忆与任务栏进度待接入）

### 13. 插件与扩展
- [P1] 保留现有 D0 契约/入口/管理页，D1–D4 渐进｜权限逐项授权、高危哈希绑定、可回滚｜验收：运行时未接入前不出现「已加载」误导文案

### 14. 安全与合规
- [P0] 凭据隔离、下载哈希校验、外链二次确认、EULA / 离线登录提示｜PCL CVE-2026-10701｜验收：日志与诊断包扫描无 token
- [P0] 平台级凭据加密存储｜PCL-CE `Utils/Secret`（Windows DPAPI、macOS 机器 ID、Unix KeyProtector）、`Utils/Encryption`（AES-GCM/ChaCha20-Poly1305）｜令牌/密码加密落盘，绝不入日志｜验收：本机文件不含明文令牌
- [P1] 诊断包脱敏导出｜HMCL `GameDumpGenerator`、PCL-CE `Diagnostics`｜导出前扫描并移除 token/凭据｜验收：诊断包可安全分享 （核心逻辑已实现，未接入 UI；与日志共用统一脱敏器 Redactor）
- [P1] 本体签名校验、自定义源风险提示、第三方认证服风险提示

### 15. 桌面窗口 / 托盘 / 快捷键
- [P0] 已完成无边框、拖动缩放、最大化、托盘与关闭选择
- [P1] 补全局快捷键、窗口位置记忆、多屏 DPI 变化、macOS 菜单栏/Dock、Linux Wayland｜PCL-CE `SystemIntegration`、`WindowStateStore`｜验收：跨屏/改缩放不飞出屏幕
- [P2] 首次启动 Setup 向导与实例选择页｜PCL-CE `Setup`、`Select` 页｜首次引导选择目录/Java/账号｜验收：新用户可跟随完成初始化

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

## 四、参考来源

- 调研：Minecraft Wiki《使用第三方启动器游玩 Java 版》、PCL2 2.99.1.1 / PCL CE 2.15.1 更新日志、HMCL 官网功能页、Prism 11 官网、ATLauncher、MultiMC 0.6.16 changelog、2026 年国内整合包下载现状报道
- 源码：`PCL-Community/PCL-CE`（dev 分支，`PCL.Core`、`PCL.Launcher`、`PCL.Core.UI` 等）、`HMCL-Dev/HMCL`（main 分支，`HMCLCore`、`HMCL`）
