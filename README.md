# Air2 Desktop

> Air2 桌面客户端 —— Windows / Linux / macOS

## 技术栈

| 层 | 选型 |
|---|---|
| UI | Kotlin + Compose Desktop + Material3 |
| 业务 | Kotlin |
| 启动核心 | **Kotlin 自研**（参考 HMCL 的逻辑） |
| Java 层 | **不需要**（直接 `java -cp ... Main`） |

## 关键设计

### 1. 不写 Java 层

MC 的入口就是 `net.minecraft.client.main.Main`，
启动器只要拼好 classpath 和参数，用 `ProcessBuilder` 起子进程即可。

```bash
java -Xmx4G \
  -Djava.library.path=<natives> \
  -cp <libraries + client.jar> \
  net.minecraft.client.main.Main \
  --username Steve --gameDir ... --version 1.21.1
```

### 2. JRE 管理

- **内置完整 JDK 21**（能跑 Forge 安装）
- 其他版本（8 / 17 / 25）按需下载

详见 [Air2-Spec / JRE-STRATEGY](https://github.com/Air-Devs/Air2-Spec/blob/main/docs/JRE-STRATEGY.md)

### 3. 与 iOS 的差异

| 项 | iOS | Desktop |
|---|---|---|
| JVM | 进程内 `JLI_Launch` | **子进程** |
| 崩溃影响 | 整个 App | 只影响游戏 |
| 内存 | 受 jetsam 限制 | **不限** |
| 多开 | ❌ | **✅** |

## 构建产物

| 平台 | 架构 | 格式 |
|---|---|---|
| Windows | x64 / ARM64（实验性） | `.msi` / 应用目录 |
| macOS | Intel x64 / Apple Silicon arm64 | `.dmg` / `.app` |
| Linux | x64 / ARM64（实验性） | `.deb` + 通用 `.tar.gz`（Arch 等） |

> 构建使用 JDK 21（Gradle 8.11.1）。游戏运行时按版本 JSON 的 `javaVersion.majorVersion` 匹配，支持 Java 8 / 17 / 21 / 25；内置 Java 探测与分发将在运行时模块中实现（规划中）。
>
> Windows 7 不受 JDK 21 / Compose Desktop 支持，当前目标为 Windows 10/11；如需 Win7 需另起兼容构建线。

### 构建方式

- 本地：`./gradlew :packageDistributionForCurrentOS`（`build.sh` 同）
- CI：GitHub Actions 矩阵在对应平台原生 runner 上打包（见 `.github/workflows/build.yml`），不在本机交叉构建

## 插件

插件系统的契约、24 项权限目录、D0 安装器与管理页设计见 [docs/PLUGIN-SYSTEM.md](docs/PLUGIN-SYSTEM.md)，
目录分层与依赖规则见 [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)。
当前里程碑 D0：支持导入 `.air2plugin`、完整性与权限审查、逐项授权、高危三步确认、启停 / 回退 / 卸载；插件代码尚未加载。

## 规范

设计规范见 [Air2-Spec](https://github.com/Air-Devs/Air2-Spec)

## 状态

🚧 项目初始化中
