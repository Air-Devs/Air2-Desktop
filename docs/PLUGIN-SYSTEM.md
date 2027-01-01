# Air2 Desktop 插件系统设计

> 状态：**D0 已落地**（安装器 / 24 项权限目录 / 逐项授权 / 注册表 / 管理页入口）；D1–D4 运行时按里程碑推进，当前宿主不加载任何插件代码（`PluginHost.RUNTIME_AVAILABLE = false`）。
>
> 权威来源：
> - iOS 插件契约 `Air2-PluginP0-Docs-v2/`（`plugin.schema.json`、`PLUGIN-SYSTEM.md`、`PLUGIN-SECURITY.md`）
> - iOS 权限目录 `Air2/Air2/Core/Plugin/A2PluginPermission.m`
> - 桌面端实现 `src/main/kotlin/dev/airdevs/air2/core/plugin/`

---

## 1. 目标与边界

插件要能**全面且彻底地修改客户端**：新增页面、改设置、替换或隐藏宿主界面、装饰版本列表、追加下载源、参与启动参数组装、读取/写入游戏文件，后续还可加载原生模块。权限极大，因此系统必须同时满足四个约束：

1. **可审计**：每项权限都有唯一 id、风险级、允许操作、明确边界与危害场景；安装页逐项展示、可逐项关闭。
2. **可撤销**：低/中权限随时可关；高危权限默认关闭，必须三步 5 秒确认，授权记录绑定 `packageHash`，包内容一变授权即失效。
3. **可回滚**：版本目录保留 active + previous 两份快照，回退瞬时完成并恢复旧版授权快照；注册表原子替换写，损坏时隔离而不是猜修。
4. **可归因**：运行时的每个贡献点都标记所属插件；插件崩溃、超时只影响它自己的贡献，并可自动禁用进入安全模式（注册表已预留 `suspectCount` / `autoDisabled` / `safeMode` / `bootStage`）。

三条硬红线（任何权限都不能突破）：

- **账号与凭据**：插件不能读取账号 token、凭据文件，不能写 `--accessToken` / `--uuid` / `--username` 等受保护游戏参数，不能改 `-Dminecraft.api.*.host`。
- **安全界面**：插件管理、安全模式横幅、插件页面横幅、取消启动与启动失败页不可隐藏或替换。
- **官方完整性**：下载源只能追加候选，不能修改引擎顺序，不能覆盖官方文件的校验值。

---

## 2. iOS 插件系统现状分析

| 维度 | iOS 现状 |
|---|---|
| 包格式 | `.air2plugin` 就是普通 zip，根目录 `manifest.json` + 声明的文件；`formatVersion` 2 / 3；≤ 64 MB；拒绝嵌套 manifest、路径穿越、Windows 保留名、遗留 `AIR2SIG.json` |
| 身份与完整性 | `packageHash = sha256("AIR2-PKG-V1\n" + manifestDigest + "\n" + filesDigest)`；manifest 规范化后哈希，文件清单按 path 排序；同包不同压缩工具必须得到同一 hash |
| 类型 | `json`（纯声明式，不执行代码）与 `js`（带 `entry` 的脚本插件） |
| 权限目录 | `A2PluginPermission.m` 定义 24 项权限，低 / 中 / 高危三级，含允许操作、边界、危害场景 |
| 授权模型 | 安装时逐项授权；低/中默认开启；高危默认关闭且三步确认，授权绑定 `packageHash` |
| 组合风险 | 7 条硬拒装规则 + 7 条组合提示（`launch.args` 能绕过 `java.agent` / `launch.classpath` / `launch.env.code` 的边界，因此直接拒装；`version.patch + download.source` 把"投递伪造文件 + 改元数据"串成流水线，同样拒装） |
| 扩展点 | slots / theme token / v3 原生 JSON 页面模型（`root` 组件树或 `source` 文件）/ `hide` & `replace` override |
| 分层 | 由权限推导：L0 数据层（`version.decorate` / `version.filter` / `download.source`）→ L1 装饰层（`ui.contribute`）→ L2 覆盖层（`ui.override`） |

**结论**：iOS 已经把**契约层**打磨得相当完整，但真正放开执行的只有受限的声明式/渲染器能力，24 项权限里的大部分（启动参数、文件读写、网络、原生模块）仍停留在契约与授权阶段。桌面端不应另起炉灶发明一套包格式，而是：

- **契约对齐 iOS**：包格式、`packageHash`、24 项权限同名同风险级、组合规则、v3 页面词表、slot/override 名称全部沿用，iOS 插件改 `platforms` 即可复用到桌面端。
- **扩展按桌面场景补充**：桌面有导航栏、顶栏、实例详情标签、下载中心、多人服务器等 iOS 没有的界面，在 `formatVersion 3` 下扩展桌面专属 slot / page slot / override target。
- **吸取 iOS 的教训：先落地 D0**。D0 把「安装 → 审查 → 逐项授权 → 落盘 → 可回退」做扎实，并让注册表结构提前为运行时的崩溃归因与安全模式留好字段；运行时按 D1–D4 分阶段接入，每个阶段只让对应里程碑的权限真正生效。

---

## 3. DeepSeek Harness（Cordis）调研要点与取舍

DeepSeek Harness 的插件底座 Cordis 是典型的「微内核 + 类型化扩展点」模型，值得吸收的设计：

| 模式 | Cordis 做法 | 桌面端采纳方式 |
|---|---|---|
| 一切皆插件 | 核心功能（模型、工具、界面、命令）都以插件形式注册，内建与第三方走同一接口 | 内建模块（版本、下载、实例、主题）在 D1 起以**内建插件**身份注册到同一套贡献点；第三方可替换的范围受权限与不可覆盖清单限制 |
| 类型化拦截点 | 不用万能事件总线，而是 `waterfall`（取 `(value, next)`，可改写可短路）、`serial`（按序副作用）、`emit`（广播）三种语义 | `PluginHooks` 为每个钩子声明 `kind`，宿主按固定语义调用，避免监听者互相踩踏 |
| 可回滚注册 | 插件在作用域内注册贡献，卸载 / 重载时统一回收 | 贡献点按 `pluginId` 归属；禁用 / 卸载 / 回退时整组撤销；排序键固定 `(priority ↑, layer ↑, pluginId ↑)` |
| 声明式能力注入 | 插件声明依赖的能力，由宿主注入，而不是自己 `import` 全局对象 | `manifest.permissions` → 宿主按**已授权且里程碑已生效**的权限构建门面（facade）注入；未授权能力在门面上直接拒绝并记诊断 |
| guard facade | 底层能力被包装后暴露，包装层做参数校验、钳制与审计 | 例如 `LaunchFacade.addJvmArgs()` 逐条过滤受保护参数，`FileFacade` 只认白名单路径，`NetworkFacade` 只允许预声明域名且响应 ≤ 8 MB |
| 分层组合 | 分层叠加贡献，冲突按优先级决定 | L0 / L1 / L2 与 `priority` 组成稳定排序键；`ui.override` 才允许 L2 覆盖 |
| slot 归属与崩溃归因 | UI 扩展点记录提供者，渲染失败可定位到具体插件 | 每个 slot / page 宿主都包裹错误边界；插件回调异常 / 超时记入 `suspectCount`，连续失败自动禁用并进入安全模式 |
| host / client 双半部与沙箱审批 | 宿主与插件分域运行，危险能力单独审批 | D2 JS 运行时独立沙箱上下文（无反射、无裸 Java 互操作）；D4 原生模块单独三类确认并校验 ABI |

**不照搬的部分**：Cordis 是完整的依赖注入容器与热重载微内核，全套引入会让桌面端启动路径变得难以推理；D0 只需要「契约 + 注册表 + 授权」，D1 起再按拦截点逐个接入，保持宿主对顺序与边界的完全控制。

---

## 4. 桌面端架构（D0 已实现）

### 4.1 分层与依赖方向

```
presentation/screens/plugins/  (Compose UI，MD3)
            │  只读调用
            ▼
core/plugin/                   (纯 Kotlin，无 Compose / 无 UI 依赖)
            │  JVM 标准库 + kotlinx-serialization-json
            ▼
      文件系统（注册表 / 插件目录 / 暂存目录）
```

- `core/plugin` 不引用任何 `presentation` 或 Compose 类型，可被 JUnit 直接单测。
- 注册表是**唯一事实来源**；插件目录只是载荷。所有写操作先原子落盘注册表，再更新内存状态。
- 所有状态由 `PluginManager` 实例持有（构造参数可注入 `root` 与 `clock`），不使用全局可变单例。

| 文件 | 职责 |
|---|---|
| `core/plugin/PluginPermission.kt` | 24 项权限目录、7 硬拒 + 7 提示规则、授权记录 `PluginPermissionGrant`、层级推导、权限分组 |
| `core/plugin/PluginExtensionPoints.kt` | `PluginHost` 宿主能力声明、slot / page slot / override target / hook 目录与桌面扩展 |
| `core/plugin/PluginErrors.kt` | 与 iOS 同名的错误码与 `PluginException` |
| `core/plugin/PluginSemver.kt` | 语义化版本与依赖版本约束解析 / 比较 |
| `core/plugin/PluginPaths.kt` | 包内路径校验（穿越 / 反斜杠 / 保留名 / 深度 / 字节长度） |
| `core/plugin/PluginManifest.kt` | manifest 数据类与严格解析器（formatVersion 2 / 3、页面词表、权限依赖校验） |
| `core/plugin/PluginPackage.kt` | zip 中央目录预检、安全解压、manifest UTF-8 无 BOM 解码、逐文件 SHA-256、`packageHash` 与 JSON 规范化 |
| `core/plugin/PluginRegistry.kt` | `PluginRegistryStore`（原子写 / 损坏隔离）与 `PluginManager`（inspect / install / setEnabled / updateGrants / rollback / uninstall） |
| `presentation/screens/plugins/PluginsScreen.kt` | 插件管理页：页头（导入 / 刷新 / 打开插件目录）、已安装列表与详情、路线图卡片 |
| `presentation/screens/plugins/PluginImportDialog.kt` | 导入流程：选包 → 审查关系与权限 → 低/中逐项勾选 → 高危三步确认 → 安装（绑定 `expectedPackageHash`） |
| `presentation/screens/plugins/PluginDialogs.kt` | 对话框骨架、高危三步确认对话框（5 秒倒计时 / 高风险文案 / 不授权与确认） |
| `presentation/screens/plugins/PluginCatalogTabs.kt` | 扩展能力（slots / pages / hooks）与安全模型（规则、不可授予边界与 24 项权限目录）两个页签 |
| `presentation/screens/plugins/PluginBadges.kt` | 风险级别与里程碑徽标 |

入口：`AppDestination.Plugins`（导航栏"插件"项，位于账号与设置之间），路由到 `PluginsScreen()`。

### 4.2 包格式与校验

`.air2plugin`（zip）：

| 限制 | 值 |
|---|---|
| 包大小 | ≤ 64 MB |
| 解压后总大小 | ≤ 256 MB |
| 文件数量 | ≤ 4096（`manifest.files` ≤ 4096） |
| 单文件 | ≤ 32 MB |
| 路径 | ≤ 255 字节、深度 ≤ 8、仅 `[A-Za-z0-9._/-]`、禁止 `..` / 反斜杠 / 盘符 / 结尾 `.` / Windows 保留名 |
| 压缩 | 仅 stored / deflate；拒绝 zip64、加密、分卷；单文件压缩比 ≤ 100:1 |
| `manifest.json` | 根目录唯一，UTF-8 无 BOM，≤ 1 MB，严格解析（未知字段直接拒绝） |

校验顺序：中央目录预检（路径 / 重名 / 特殊条目 `AIR2SIG.json` / 嵌套 manifest / 大小与压缩比）→ 读并解析 manifest（含权限组合、平台、宿主版本、贡献点权限依赖）→ `manifest.files` 与包内实际文件**双向相等**且声明大小一致 → 解压到暂存目录并逐文件校验 SHA-256 与字节数 → 计算 `packageHash`。任何一步失败都抛 `PluginException(code, message)`，不留下可提交到注册表的状态。

错误码（`PluginErrors`，与 iOS 同名，桌面端补充包处理错误码）：

`E_INVALID_MANIFEST` `E_FORMAT_VERSION` `E_TYPE_UNSUPPORTED` `E_PLATFORM` `E_API_VERSION` `E_HOST_VERSION` `E_UNKNOWN_PERMISSION` `E_PERMISSION_COMBO` `E_PERMISSION_REQUIRED` `E_PERMISSION_NOT_ALLOWED` `E_SAME_VERSION_DIFFERENT_CONTENT` `E_DOWNGRADE` `E_DEPENDENCY` `E_MISSING_MANIFEST` `E_MANIFEST_ENCODING` `E_EXTRA_MANIFEST` `E_LEGACY_SIGNATURE` `E_UNSAFE_PATH` `E_INVALID_PACKAGE` `E_TOO_LARGE` `E_FILE_SET_MISMATCH` `E_HASH_MISMATCH` `E_PACKAGE_CHANGED` `E_INSTALL_FAILED` `E_ROLLBACK_UNAVAILABLE` `E_NOT_FOUND` `E_ITEM_KEY_MISSING` `E_NATIVE_UNSUPPORTED`

`packageHash`：

```
manifestDigest = sha256(canonical(manifest 原始 JSON 对象))        // key 按字典序、无空白、数组顺序敏感
filesDigest    = sha256(按 path 排序的 "path\0sha256\0size\n" 清单)
packageHash    = "sha256:" + sha256("AIR2-PKG-V1\n" + manifestDigest + "\n" + filesDigest)
```

因此同一份内容用不同压缩工具重打包，`packageHash` 不变；manifest key 顺序或空白也不影响哈希。

### 4.3 24 项权限目录

权限目录是唯一事实来源：manifest 校验、安装页、安全模型页都读取 `PluginPermissions`。**里程碑**表示该权限在桌面端真正开始注入能力面的阶段（D0 没有任何权限生效）。

| # | 权限 id | 名称 | 风险 | 里程碑 |
|---|---|---|---|---|
| 1 | `launch.tuning` | 启动调优 | 中 | D2 |
| 2 | `launch.properties` | 带前缀的启动属性 | 中 | D2 |
| 3 | `launch.args` | 追加 JVM 参数 | 高危 | D2 |
| 4 | `launch.env` | 设置环境变量 | 中 | D2 |
| 5 | `launch.env.code` | 由代码计算环境变量 | 高危 | D2 |
| 6 | `launch.classpath` | 追加 classpath | 高危 | D2 |
| 7 | `launch.libraryPath` | 修改原生库路径 | 高危 | D2 |
| 8 | `launch.gameArgs` | 追加游戏参数 | 高危 | D2 |
| 9 | `java.agent` | Java agent 注入 | 高危 | D2 |
| 10 | `files.game.read` | 读取游戏文件 | 中 | D3 |
| 11 | `files.game.write.config` | 写入游戏配置 | 中 | D3 |
| 12 | `files.game.write.content` | 写入游戏内容文件 | 高危 | D3 |
| 13 | `files.export` | 导出文件 | 中 | D3 |
| 14 | `version.decorate` | 版本显示装饰 | 低 | D1 |
| 15 | `version.patch` | 修改版本内容 | 高危 | D3 |
| 16 | `version.filter` | 过滤版本列表 | 低 | D1 |
| 17 | `network.http` | 出站网络请求 | 中 | D3 |
| 18 | `download.source` | 追加下载源 | 中 | D3 |
| 19 | `download.fetch` | 发起下载任务 | 中 | D3 |
| 20 | `ui.contribute` | 贡献界面组件 | 低 | D1 |
| 21 | `ui.override` | 替换宿主界面 | 中 | D1 |
| 22 | `instance.guard` | 实例检查钩子 | 中 | D2 |
| 23 | `native.module` | 原生模块 | 高危 | D4 |
| 24 | `ui.web` | 内嵌网页 | 高危 | D4 |

合计：低 3 项、中 11 项、高危 10 项。每项还带 `allowedOperations` / `boundary` / `harmScenarios` 文案（见 `PluginPermission.kt`）。

**类型限制**：`type=json` 只能申请 5 项声明式权限：`version.decorate`、`version.filter`、`download.source`、`ui.contribute`、`ui.override`；其余一律 `E_PERMISSION_NOT_ALLOWED`。

**层级推导**：申请 `ui.override` → L2；否则申请 `ui.contribute` → L1；否则 L0。

**硬拒装组合（7 条）**：

1. `launch.args` + `java.agent`：args 可再塞 `-javaagent=`，绕过路径白名单与哈希校验。
2. `launch.args` + `launch.classpath`：`-cp` 可直接写进 args，绕过目录约束。
3. `launch.args` + `launch.env.code`：任意参数 + 任意代码路径，审计面消失。
4. `launch.gameArgs` + `launch.args`：两段参数面同时开放，宿主无法给出边界。
5. `native.module` + 任一启动参数/库路径权限（`launch.args` / `launch.classpath` / `launch.libraryPath` / `launch.env.code` / `launch.gameArgs`）。
6. `ui.web` + `native.module`：不可信网页与原生代码直通。
7. `version.patch` + `download.source`：伪造文件投递 + 元数据篡改流水线。

**组合提示（7 条，不拒装但安装页额外展示）**：`files.game.read + network.http`、`files.game.read + files.export`、`launch.classpath + launch.libraryPath`、`files.game.write.content + version.patch`、`ui.web + network.http`、单独的 `java.agent`、单独的 `native.module`。

### 4.4 授权模型

- **低 / 中权限**：全新安装默认授予全部申请项，用户可在安装页逐项取消；升级时**沿用已授予项**，并默认开启新版本新增的申请项（`defaultLowMediumGrants`）。撤销/补授通过 `updateGrants` 或详情页操作。
- **高危权限**：默认不授予。必须对每一项完成三步 5 秒确认，传入 `install(..., criticalGrants = ...)` 或 `updateGrants(...)` 后才写入 `PluginPermissionGrant`：
  - `permissionId`、`packageHash`、`grantedAt`（注入时钟）、`method = "three-step"`、`hostVersion`。
  - 校验与读取授权时同时比对 `permissionId` 与 `packageHash`：升级 / 重装换包后旧授权自动失效，需要重新确认。
  - `sanitizeInstallation` 只保留 manifest 实际申请且（高危时）hash 匹配的记录，防止手改注册表凭空授予。
- **升级与回退的授权快照**：升级时当前授权集合整体存入 `previousLowMediumGrants` / `previousCriticalGrants`；回退交换 active / previous 快照，旧版授权（含高危绑定旧 hash 的记录）随旧版本一起恢复；再次前滚又恢复新版权限。
- **防替换**：`inspect(package)` 先得到 `packageHash`，用户审查授权后调用 `install(package, expectedPackageHash = ...)`；若包在审查后被替换导致 hash 不一致，抛 `E_PACKAGE_CHANGED` 且不落盘。

### 4.5 安装 / 升级 / 回退 / 卸载

```
inspect(package)                 非破坏性：暂存目录解包 → 全部校验 → 关系判定 → 依赖检查 → 清理暂存
   │
install(package, expectedPackageHash, lowMediumGrants, criticalGrants)
   ├─ 再次完整校验 + 比对 expectedPackageHash
   ├─ 关系判定：New / Reinstall（同版本同 hash，幂等直接返回，不写注册表）
   │            Upgrade（版本更高） / 同版本不同内容 → E_SAME_VERSION_DIFFERENT_CONTENT
   │            / 版本更低 → E_DOWNGRADE
   ├─ 依赖校验：缺失 / 版本约束不满足 / 自依赖 / 循环依赖 → E_DEPENDENCY
   ├─ 暂存 root 移动到 plugins/<id>/<version>（若目标目录已存在先挪到 displaced 备份）
   ├─ 原子写注册表（失败则回滚目录）
   └─ 清理旧版本目录：只保留 active + previous
```

- **存储目录**：`<root>/plugins/<id>/<version>/`（active + previous 最多两份）、`<root>/.staging/<uuid>/root`（启动时清理残留）、`<root>/registry.json`。
- **数据根目录**（`PluginManager.defaultRoot()`）：
  - Windows：`%APPDATA%/Air2/Plugins`
  - macOS：`~/Library/Application Support/Air2/Plugins`
  - Linux：`${XDG_DATA_HOME:-~/.local/share}/air2/plugins`
- **注册表**：`registry.json`，`formatVersion = 1`，字段包括 `seq` / `userSeq` / `safeMode` / `bootStage` / `plugins[]`。每条记录保存原始 manifest JSON（`manifest.raw`，重载时不重新序列化）、`packageHash`、`installedAt`、`enabled`、授权列表、`grantRevision`、previous 快照五元组、`sourceName`、`lastEnabledChangeAt`、`suspectCount`、`autoDisabled`、`tampered`、`invalidReason`。
- **写入策略**：写 `registry.json.tmp` → `FileChannel.force(true)` → `ATOMIC_MOVE` 替换（不支持时退化为普通替换）。读取解析失败时把文件改名为 `registry.json.corrupt-<ts>` 并以空表重建，不猜不修。
- **启停**：`setEnabled` 只改注册表与 `lastEnabledChangeAt`，无变化时不写盘；D0 没有运行时，启停只影响记录与后续运行时加载。
- **卸载**：先提交注册表删除条目，再删插件目录；删目录失败不改变注册表结果，残留目录不会进入注册表。
- **回退**：`rollback(id)` 需要 previous 快照；校验上一版本目录仍在，否则 `E_ROLLBACK_UNAVAILABLE`。交换 manifest / hash / 授权快照，可反复来回切换。

### 4.6 界面（Material Design 3）

- 插件管理页（二级页面，遵循 `air2-ui`：MD3、无玻璃、语义色、`A2Radius`、触控 ≥ 44）：
  - **已安装**：空态（说明当前没有插件 + 导入按钮）、插件卡片（名称 / id / 版本 / 层级 / 风险 / 里程碑 / 启停 / 警告数量）、详情（描述、权限清单与逐项授权状态、高危 chip 与撤销 / 补授、上一版本与回退、卸载确认）。
  - **扩展能力**：slots / pages / override 目标 / hooks 目录，标注 iOS 基线或桌面扩展、所需权限与里程碑（组合规则与权限目录在安全模型页展示）。
  - **安全模型**：硬拒规则、组合提示规则、24 项权限目录按分组展开。
- **导入对话框**：选择 `.air2plugin` / `.zip` 文件（JFileChooser）→ 展示名称、作者、版本、层级、`packageHash` 短串、与已装版本的关系（全新 / 幂等 / 升级）及警告 → 低/中权限逐项开关 → 高危权限逐项进入三步确认（在内嵌 consent 视图中替换正文并隐藏底部动作区，避免嵌套 Dialog）→ 安装。整个流程把 `inspection.packageHash` 作为 `expectedPackageHash` 传入安装。
- 错误统一通过 `PluginException.display()` 展示 `[E_XXX] 说明`。

---

## 5. 运行时设计（D1–D4 规划）

### 5.1 里程碑

| 里程碑 | 内容 | 生效权限 |
|---|---|---|
| **D0 安装与授权（已完成）** | 包校验、权限目录、安装 / 升级 / 回退 / 卸载、注册表、管理页与导入授权 UI。`type=js` 可安装入注册表但不执行；`native` 声明在结构校验后以 `E_NATIVE_UNSUPPORTED` 拒绝 | 无（`RUNTIME_AVAILABLE = false`） |
| **D1 声明式插件** | 读取已授权 `type=json`（以及已安装 js 的静态声明），渲染 slot 静态组件、theme token、静态页面、版本装饰与过滤、数据类下载源候选；`ui.override` 的 hide / replace 接入宿主界面；内建模块以同一贡献接口接入 | `version.decorate` `version.filter` `ui.contribute` `ui.override` |
| **D2 JS 运行时** | 宿主 / 插件双半部；JS 沙箱（独立上下文、禁反射与裸 Java 互操作、执行超时与内存预算）；`dynamic` 页面、`page/render`、`page/action`、启动参数组装（tuning / properties / env / args / classpath / libraryPath / gameArgs / java.agent）、`instance.guard`、`app/ready` / `app/closing` | 启动类 9 项 + `instance.guard` |
| **D3 深度集成** | 文件门面（只读集合、配置白名单、内容白名单、备份与 `patches.log`）、`version.patch`、网络门面（预声明域名、禁内网/file、响应 ≤ 8 MB）、下载源与插件下载任务 | 文件类 4 项 + `version.patch` + `network.http` `download.source` `download.fetch` |
| **D4 原生模块** | `native.module`：校验 ABI `air2_plugin_abi_v1`、装载 `native/desktop/*.{dll,dylib,so}`、单独审批与诊断；`ui.web`：独立进程或强隔离的网页容器，禁止 `file://`，只能出现在插件页面内 | `native.module` `ui.web` |

### 5.2 贡献点目录

**UI 插槽（formatVersion 3；v2 只允许 iOS 基线 7 个）**

| 类别 | slot | 说明 |
|---|---|---|
| iOS 基线 | `home.toolbar.action` `home.card.badge` `versions.list.badge` `version.detail.header` `settings.section` `home.section` `launch.overlay` | 与 iOS v2 一致；`settings.section` 可在设置页插入插件分区（如插件自己的开关） |
| iOS v3 页面入口 | `home.page` `versions.list.page` | `versions.list.page` 需同时具备 `ui.override` |
| 桌面扩展 | `nav.rail.action` | 左侧导航栏底部快捷动作 |
| 桌面扩展 | `topbar.action` | 窗口顶栏快捷图标按钮 |
| 桌面扩展 | `versions.toolbar.action` | 版本与实例页工具栏动作 |
| 桌面扩展 | `downloads.toolbar.action` | 下载中心工具栏动作 |
| 桌面扩展 | `downloads.list.item.badge` | 下载任务条目状态徽标 |
| 桌面扩展 | `instance.detail.tab` | 实例详情页新增标签页 |
| 桌面扩展 | `instance.settings.section` | 单个实例设置页分区 |
| 桌面扩展 | `accounts.card.action` | 账号卡片操作按钮 |
| 桌面扩展 | `multiplayer.server.action` | 多人游戏服务器条目动作 |

**页面槽位（`ui.pages`，仅 v3）**：`home.page`（L1）、`versions.list.page`（L2，需 `ui.override`）、`settings.page`（桌面扩展，L1：设置页独立插件页面）。页面 `mode` 为 `static`（`root` 内联组件树或 `source` JSON 文件）或 `dynamic`（仅 `type=js`，D2 起通过 `page/render` 返回组件树）。组件词表 v3：`column` `row` `card` `section` `scroll` `list` `grid` `text.heading` `text.label` `text.caption` `button.primary` `button.secondary` `button.text` `switch.toggle` `list.row` `badge.status` `icon.glyph` `divider` `spacer` `progress.linear` `image.asset` `text.field` `select.menu`。节点支持 `visibleWhen` / `enabledWhen` 条件（`equals` / `notEquals` / `in` / `exists`）与 `binding`（`state.*` / `item.*`）。

**override 目标（`ui.overrides`，仅 v3，mode = `hide` / `replace`）**

- iOS：`home.card` `home.toolbar` `versions.list` `version.detail` `settings` `launch.overlay`（只允许 replace，且不能遮挡「取消启动」）。
- 桌面扩展：`downloads.page` `accounts.page` `multiplayer.page` `nav.rail` `topbar`。
- 禁止覆盖：插件管理、安全模式横幅、插件页面横幅、取消启动、启动失败页（校验器与运行时双重拒绝）。

**类型化拦截点（`PluginHooks`）**

| hook id | 语义 | 所需权限 | 里程碑 |
|---|---|---|---|
| `version/list` | waterfall | `version.decorate` | D1 |
| `version/decorate` | serial | `version.decorate` | D1 |
| `version/filter` | waterfall | `version.filter` | D1 |
| `theme/tokens` | waterfall | `ui.contribute` | D1 |
| `ui/command`（桌面命令面板 Ctrl+K） | serial | `ui.contribute` | D1 |
| `page/render` | serial | `ui.contribute` | D2 |
| `page/action` | serial | `ui.contribute` | D2 |
| `app/ready` / `app/closing` | emit | 无 | D2 |
| `instance/before-open` / `instance/before-edit` | waterfall | `instance.guard` | D2 |
| `launch/prepare` | serial | `launch.tuning` | D2 |
| `launch/env` | waterfall | `launch.env` | D2 |
| `launch/jvmArgs` | waterfall | `launch.args` | D2 |
| `launch/gameArgs` | waterfall | `launch.gameArgs` | D2 |
| `download/source` | waterfall | `download.source` | D3 |
| `download/pre-queue`（桌面扩展） | waterfall | `download.fetch` | D3 |
| `network/request` | waterfall | `network.http` | D3 |

排序键固定为 `(priority ↑, layer ↑, pluginId ↑)`；同一插件的回调在独立串行队列执行，不与其他插件并发交错。`waterfall` 监听者拿到 `(value, next)`，可以改写后交给下一个或短路；`serial` 只按序执行副作用；`emit` 忽略返回值。

### 5.3 能力门面（guard facade）草案

运行时不会把宿主对象直接交给插件，而是按「已授权 + 里程碑已生效」的权限集合构建门面：

```kotlin
interface LaunchFacade {
    fun setHeap(mb: Int)                              // 受设备安全上限钳制
    fun addJvmArg(arg: String)                        // 逐条审计，丢弃受保护参数与 -javaagent/-cp/-Djava.library.path
    fun addPrefixProperty(key: String, value: String) // 仅 fml./fabric./mixin. 等白名单前缀
    fun addGameArg(arg: String)                       // 丢弃 --accessToken/--uuid/--username 等受保护参数
}

interface InstanceGuardFacade {
    fun reject(reason: String): Nothing               // 只能否决，不能改实例数据；超时视为允许
}

interface FileFacade {
    fun read(path: String): ByteArray                 // 仅 files.game.read 白名单；不触达 libraries/、账号、token
    fun writeConfig(path: String, bytes: ByteArray)   // 临时文件 + rename，≤ 4 MB，配置白名单
    fun writeContent(path: String, bytes: ByteArray)  // 覆盖 jar 前先备份；不触达 libraries
}

interface NetworkFacade {
    fun request(req: HostRequest): HostResponse        // 仅 manifest 预声明域名；禁 file:// 与内网段；响应 ≤ 8 MB
}
```

未授权的门面不会注入（而不是注入后再拒绝），因此插件无法探测未授权能力；门面内部仍独立校验，防止 manifest 与运行时状态不一致。

### 5.4 隔离、超时与安全模式

- 插件定义的 UI 节点与回调都带 `pluginId` 归属；宿主用错误边界包裹 slot / page 渲染，单个插件抛错只降级该插件的贡献并记诊断日志（只写「是什么」：插件 id、hook、异常类型、耗时）。
- 超时预算：页面渲染 / 动作回调默认 2 秒；`app/closing` 总预算有硬超时，超时直接继续退出；`instance/*` 守卫超时视为**允许**（不能因插件卡死阻断用户打开实例）。
- 失败计数：异常 / 超时累加 `suspectCount`，达到阈值自动 `autoDisabled = true` 并在启动阶段进入 `safeMode`（只加载内建模块、跳过第三方插件），用户可在插件管理页手动重新启用并清零计数。
- 注册表已预留 `tampered` / `invalidReason`：启动时发现插件目录被外部改动（manifest 或文件哈希与记录不符）时标记，不加载并提示修复/重装。
- D4 原生模块：只允许加载 `native/desktop/` 下的库，导出符号必须匹配 `air2_plugin_abi_v1`；原生模块不能申请与启动参数叠加的权限组合（D0 已硬拒）。

### 5.5 一切皆插件（内建模块）

D1 起，版本列表装饰/过滤、下载源、主题 token、设置分区、命令面板等内建能力也通过同一套贡献点注册，只是内建模块拥有固定 id（如 `air2.builtin.versions`）、不受第三方卸载影响、且不经过 `packageHash` 授权流程。这样做的收益：

- 宿主界面只认识「贡献点」，不需要为内建功能写特权分支；
- 第三方插件与内建模块的冲突按同一排序键解决，行为可预测；
- 内建模块同样走拦截点与错误边界，避免「内建永远正确」的隐式假设。

内建模块不可被 `ui.override` 隐藏的范围见第 1 节三条硬红线。

---

## 6. manifest 示例（桌面端 v3 声明式插件）

```json
{
  "formatVersion": 3,
  "id": "com.airdevs.hello",
  "name": "示例扩展",
  "version": "1.0.0",
  "type": "json",
  "description": "在设置页添加分区、注册插件页并装饰版本列表",
  "author": { "name": "Air-Devs" },
  "air2": { "host": { "apiVersion": 1 } },
  "platforms": ["desktop"],
  "permissions": ["version.decorate", "ui.contribute"],
  "contributes": {
    "versionDecorate": {
      "titleTemplate": "%s · 已装饰",
      "badge": { "text": "示例" }
    }
  },
  "ui": {
    "priority": 10,
    "slots": [
      {
        "slot": "settings.section",
        "component": "switch.toggle",
        "id": "hello_toggle",
        "label": { "text": "示例开关" },
        "action": "toggle_hello"
      }
    ],
    "theme": {
      "tokens": { "color.primary": "primary", "shape.corner": "12" }
    },
    "pages": [
      {
        "id": "hello_page",
        "slot": "settings.page",
        "title": { "text": "示例页面" },
        "icon": "settings.plugin",
        "mode": "static",
        "root": {
          "component": "column",
          "children": [
            { "component": "text.heading", "label": { "text": "你好，Air2" } },
            { "component": "button.primary", "label": { "text": "运行" }, "action": "run_hello" }
          ]
        }
      }
    ]
  },
  "files": []
}
```

> 说明：实现严格校验未知字段，manifest 中不能出现 schema 之外的键；图标名必须是 `类别.名称` 形式（如 `settings.plugin`）。实际打包时 `manifest.files` 必须与 zip 内除 `manifest.json` 外的文件双向一致（本示例 `files` 为空，则 zip 内只能有 `manifest.json`）。主题 token 名按 `组.名` 校验，宿主不认识的 token 在 D1 会被忽略并记诊断。该示例可直接作为 `hello.air2plugin` 的 `manifest.json` 安装进 D0 注册表。

---

## 7. D0 实现清单与后续任务

### 已落地（D0）

- [x] 24 项权限目录、风险规则、授权记录、层级推导、里程碑映射（`PluginPermission.kt`）
- [x] slot / page slot / override target / hook 目录与桌面扩展（`PluginExtensionPoints.kt`）
- [x] manifest 严格解析：formatVersion 2/3、平台与宿主版本、权限组合硬拒、贡献点权限依赖、v3 页面组件树、locales、依赖声明、保留名校验、`native` 结构校验后 D0 拒绝（`PluginManifest.kt`）
- [x] zip 包校验与安全解压、`packageHash` 规范化计算、`expectedPackageHash` 防替换（`PluginPackage.kt`、`PluginRegistry.kt`）
- [x] 安装 / 升幂等 / 升级 / 回退 / 启停 / 授权调整 / 卸载、注册表原子写与损坏隔离、版本目录只保留 active + previous（`PluginRegistry.kt`）
- [x] 插件管理页入口（导航栏「插件」项）与管理页三页签、导入对话框、高危三步确认、详情页授权 / 撤销 / 回退 / 卸载（`presentation/screens/plugins/`）
- [x] 单元测试：manifest 解析与校验、安装器生命周期与授权、权限目录一致性（`src/test/kotlin/dev/airdevs/air2/core/plugin/`）

### 后续任务

- **D1**：贡献点运行时注册表（贡献按 `pluginId` 归属、排序键 `(priority, layer, pluginId)`）、静态 slot 渲染、theme token 应用、v3 静态页面渲染、版本装饰/过滤接入、`ui.override` 的 hide/replace 接入且锁定不可覆盖目标；内建模块改走同一接口。
- **D2**：JS 沙箱与双半部协议、`page/render` / `page/action`、启动参数组装接入 `LaunchFacade`、`instance.guard`、`app/ready` / `app/closing`；崩溃归因与安全模式落地。
- **D3**：`FileFacade` / `NetworkFacade` / 下载源与插件下载任务、`version.patch` 与 `patches.log`、`已被插件修改` 徽标。
- **D4**：原生模块 ABI 与装载器、`ui.web` 隔离容器；再评估是否把 `native` 声明从 `E_NATIVE_UNSUPPORTED` 打开。
- 其他：插件更新检查与来源记录、导出/备份注册表、设置页「插件」分区快捷入口、安全模式恢复 UI、键盘可达性与空/加载/错误态补全。

---

## 8. 测试与验证

本机不做 Gradle 构建（项目约定），所有编译与测试由 GitHub Actions 在 Windows / macOS / Linux 矩阵上执行（`.github/workflows/build.yml` 的 `Build Desktop`）。测试基于 JUnit 5 + `kotlin.test`，临时目录用 `Files.createTempDirectory` 并在 `finally` 清理：

- `PluginManifestTest`：v3 声明式 / JS manifest、v2 基线、平台与宿主版本、权限与硬拒组合、贡献权限依赖、页面词表与绑定、native 拒绝、locales / files、semver、路径与保留名。
- `PluginInstallerTest`：安装与持久化、低/中默认授权、高危绑定 `packageHash` 与升级/回退、幂等重装、同版本不同内容、降级、升级授权继承、旧版本清理、回退与缺失目录、启停与卸载、依赖（缺失 / 版本不满足 / 自依赖 / 升级成环）、注册表损坏隔离、`expectedPackageHash`、manifest key 顺序无关、包校验错误码（缺 manifest / BOM / 非 zip / 遗留签名 / 嵌套 manifest / 路径穿越与保留名 / 文件集合与哈希不一致）。
- `PluginPermissionsTest`：24 项唯一、规则引用已知权限、JSON 插件权限限制、层级推导、分组覆盖、里程碑映射。
