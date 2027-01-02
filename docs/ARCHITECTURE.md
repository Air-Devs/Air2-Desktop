# Air2 Desktop 架构与目录登记

> 与 iOS 的 `Air2/docs/ARCHITECTURE.md` 对应，本文登记 Air2-Desktop 的目录职责与依赖方向。
> 新增目录前先在此登记，再写代码。

## 分层

```
presentation/  (Compose Desktop UI · Material Design 3)
      │ 只允许调用 core 与 theme/components
      ▼
core/          (纯 Kotlin 业务核心，无 Compose / 无 java.awt / 无 UI 依赖)
      ▼
      JDK 标准库 + kotlinx-serialization-json + OkHttp
```

- 依赖严格单向：`presentation → core`；`core` 禁止 import `presentation`、Compose 或任何 UI 类型。
- 状态由对象实例持有并通过构造参数注入根目录 / 时钟等依赖，不使用全局可变单例。
- 业务逻辑放 `core`，保证能以 JUnit 5 直接单测；UI 不直接读写文件或发网络请求。

## 目录登记

| 目录 | 职责 | 允许依赖 |
|---|---|---|
| `src/main/kotlin/dev/airdevs/air2/` | 应用入口与根装配 | 全部 |
| `.../presentation/` | Compose 界面、导航、主题与组件 | `core`、`theme`、`components` |
| `.../presentation/navigation/` | 导航目标枚举（`AppDestination`）与路由 | `presentation/screens/*` |
| `.../presentation/screens/plugins/` | 插件管理页、导入对话框、高危确认、扩展点与安全模型页签 | `core/plugin`、`presentation/components`、`theme` |
| `.../core/` | 无 UI 业务核心 | JDK、kotlinx-serialization-json、OkHttp |
| `.../core/plugin/` | 插件契约：24 项权限目录、manifest 解析校验、`.air2plugin` 包校验与 `packageHash`、注册表与 `PluginManager` 生命周期、扩展点目录 | JDK、kotlinx-serialization-json |
| `.../core/instance/` | 实例分组/排序/收藏/搜索、隔离目录、组件完整性与世界锁检测 | JDK |
| `.../core/download/` | 下载缓存（ETag/SHA1 复用、LRU 清理）、可持久化任务队列与并发/限速/代理配置 | JDK、kotlinx-serialization-json |
| `.../core/account/` | 账户错误类型、多角色选择、皮肤/披风更新 | JDK、kotlinx-serialization-json |
| `.../core/java/` | JVM 参数预设（含 Log4j 漏洞缓解）、托管 Java 下载描述 | JDK、kotlinx-serialization-json |
| `.../core/launch/` | 实例锁、进程优先级枚举、退出码解释、常驻日志观察器、日志脱敏（统一委托 Redactor） | JDK、kotlinx-serialization-json |
| `.../core/addon/` | Addon 统一抽象、Mod jar 元数据解析、依赖冲突检查、模组中文名映射 | JDK、kotlinx-serialization-json |
| `.../core/modpack/` | 整合包 provider（Modrinth / CurseForge / HMCL / MultiMC）格式识别与清单解析 | JDK、kotlinx-serialization-json |
| `.../core/world/` | 世界列表/备份/还原、服务器 ping JSON 解析 | JDK、kotlinx-serialization-json |
| `.../core/crash/` | 崩溃规则分析与可疑 Mod 提取 | JDK |
| `.../core/settings/` | 配置 schema 迁移、导入导出（脱敏）、代理/窗口状态、多语言字符串表 | JDK、kotlinx-serialization-json |
| `.../core/diagnostics/` | 诊断包生成与脱敏导出 | JDK |
| `.../core/update/` | 更新清单、SHA-256 与签名校验、版本比较 | JDK、kotlinx-serialization-json |
| `src/test/kotlin/dev/airdevs/air2/` | JUnit 5 单元测试（覆盖 core 主要模块，部分模块测试合并在同文件） | `core`、`kotlin.test` |
| `docs/` | 设计文档（`PLUGIN-SYSTEM.md`、`ROADMAP.md`、`ARCHITECTURE.md`）与原型 | 无 |

## 插件系统

插件系统的设计、权限目录、里程碑与 D0 实现清单见 [PLUGIN-SYSTEM.md](PLUGIN-SYSTEM.md)。规则速查：

- `core/plugin` 不依赖 `presentation`；
- 注册表是唯一事实来源，写操作先原子落盘再更新内存；
- 新扩展点（slot / page slot / override target / hook）在 `PluginExtensionPoints.kt` 登记，并同步更新 `docs/PLUGIN-SYSTEM.md` 的贡献点表；
- 新权限在 `PluginPermission.kt` 登记，并同步 iOS 契约与 `docs/PLUGIN-SYSTEM.md` 的权限表。

## 启动与下载核心（进行中）

- `core/game/DownloadSupport.kt`：HTTP 下载封装，支持 SHA1 校验、已存在跳过、官方源失败回退 BMCLAPI 镜像。
- `core/game/GameInstaller.kt`：版本清单获取、版本 JSON、client jar、libraries（含 natives classifiers）、assets 索引与对象下载，进度回调。
- `core/launch/GameLauncher.kt`：版本 `inheritsFrom` 合并、Java 选择（内置/系统/指定）、natives 解压、classpath 与 JVM/游戏参数拼装、`ProcessBuilder` 启动与日志泵。
- `core/repository/LocalA2Repositories.kt`：从当前游戏目录读取 versions/mods/resourcepacks/shaderpacks/saves/logs/crash-reports，提供原版版本列表与后台下载安装，离线账号启动。
- 注意：当前仅实现了原版安装与离线账号启动；微软正版登录、第三方认证、加载器安装与 Mod/整合包下载仍待接入。
