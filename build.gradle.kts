import java.io.File
import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.0.21"
    id("org.jetbrains.compose") version "1.7.3"
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21"
    kotlin("plugin.serialization") version "2.0.21"
}

group = "dev.airdevs.air2"
// 每次 CI 构建使用递增的补丁版本（1.0.<run_number>），保证 Windows MSI 能按同一 upgradeUuid 升级覆盖安装
val appVersion = System.getenv("AIR2_VERSION")?.takeIf { it.isNotBlank() } ?: "1.0.0"
version = appVersion

repositories {
    google()
    mavenCentral()
    maven("https://maven.pkg.jetbrains.space/public/p/compose/dev")
}

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    testImplementation(kotlin("test"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

kotlin {
    jvmToolchain(21)
}

compose.desktop {
    application {
        mainClass = "dev.airdevs.air2.MainKt"

        nativeDistributions {
            // 完整 JDK 模块集：启动器自身与游戏共用同一份 runtime
            includeAllModules = true
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "Air2"
            packageVersion = appVersion

            description = "Air2 Minecraft Launcher"
            copyright = "© 2026 Air-Devs"
            vendor = "Air-Devs"

            linux {
                menuGroup = "Games"
                appCategory = "games"
                shortcut = true
            }
            windows {
                menuGroup = "Air2"
                shortcut = true
                // 固定升级标识，后续安装包升级时能覆盖安装
                upgradeUuid = "3f0d7f3e-6d9a-4b1e-9f1a-2a6c8b0d4e51"
            }
            macOS {
                bundleID = "dev.airdevs.air2.desktop"
            }
        }
    }
}

tasks.test {
    useJUnitPlatform()
}


/**
 * jpackage 生成的 jlink runtime 默认不带 java / java.exe 启动器，
 * 导致启动器无法把它当作游戏 Java 使用。这里在 runtime 镜像生成后把 JDK 的
 * java / javaw 启动器复制进 runtime/bin，使启动器与游戏共用同一份 Java。
 */
tasks.matching { it.name == "createRuntimeImage" || it.name == "createReleaseRuntimeImage" }.configureEach {
    doLast {
        val jdkHome = File(System.getProperty("java.home"))
        val jdkBin = jdkHome.resolve("bin")
        val launcherNames = if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
            listOf("java.exe", "javaw.exe")
        } else {
            listOf("java")
        }
        // 优先取任务声明的输出；不同 Compose 版本可能只暴露目录列表，兜底扫描 build/compose/tmp 下的 runtime
        fun hasBin(dir: File) = dir.isDirectory && (File(dir, "bin").isDirectory || File(dir, "Contents/Home/bin").isDirectory)
        val declared = outputs.files.files.filter { hasBin(it) || File(it, "runtime").let { r -> hasBin(r) } }
            .map { if (hasBin(it)) it else File(it, "runtime") }
        val tmpRoot = layout.buildDirectory.dir("compose/tmp").get().asFile
        val scanned = if (tmpRoot.isDirectory) {
            tmpRoot.walkTopDown().filter { it.isDirectory && it.name == "runtime" && hasBin(it) }.toList()
        } else emptyList()
        val runtimeDirs = (declared + scanned).distinctBy { it.absolutePath }
        logger.lifecycle("[Air2] createRuntimeImage runtime 目录: " + runtimeDirs.joinToString { it.absolutePath })
        if (runtimeDirs.isEmpty()) {
            logger.warn("[Air2] createRuntimeImage 未找到 runtime 输出目录，跳过 java 启动器补拷")
        }
        runtimeDirs.forEach { runtimeDir ->
            val binDir = File(runtimeDir, "bin").takeIf { it.isDirectory }
                ?: File(runtimeDir, "Contents/Home/bin").takeIf { it.isDirectory }
                ?: return@forEach
            launcherNames.forEach { name ->
                val src = jdkBin.resolve(name)
                if (src.isFile) {
                    src.copyTo(File(binDir, name), overwrite = true)
                    File(binDir, name).setExecutable(true)
                }
            }
        }
    }
}
