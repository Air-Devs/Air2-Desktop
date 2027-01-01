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
| `src/test/kotlin/dev/airdevs/air2/` | JUnit 5 单元测试（与 main 包结构镜像） | `core`、`kotlin.test` |
| `docs/` | 设计文档（`PLUGIN-SYSTEM.md`、`ROADMAP.md`、`ARCHITECTURE.md`）与原型 | 无 |

## 插件系统

插件系统的设计、权限目录、里程碑与 D0 实现清单见 [PLUGIN-SYSTEM.md](PLUGIN-SYSTEM.md)。规则速查：

- `core/plugin` 不依赖 `presentation`；
- 注册表是唯一事实来源，写操作先原子落盘再更新内存；
- 新扩展点（slot / page slot / override target / hook）在 `PluginExtensionPoints.kt` 登记，并同步更新 `docs/PLUGIN-SYSTEM.md` 的贡献点表；
- 新权限在 `PluginPermission.kt` 登记，并同步 iOS 契约与 `docs/PLUGIN-SYSTEM.md` 的权限表。
