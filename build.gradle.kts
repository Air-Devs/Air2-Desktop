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
        val jdkHome = java.io.File(System.getProperty("java.home"))
        val jdkBin = jdkHome.resolve("bin")
        val launcherNames = if (System.getProperty("os.name").startsWith("Windows", ignoreCase = true)) {
            listOf("java.exe", "javaw.exe")
        } else {
            listOf("java")
        }
        // 只处理本任务声明的输出目录，不遍历整个 build 目录
        val runtimeDirs = outputs.files.files
            .filter { it.isDirectory && (java.io.File(it, "bin").isDirectory || java.io.File(it, "Contents/Home/bin").isDirectory) }
        if (runtimeDirs.isEmpty()) {
            logger.warn("[Air2] createRuntimeImage 未找到 runtime 输出目录，跳过 java 启动器补拷")
        }
        runtimeDirs.forEach { runtimeDir ->
            val binDir = java.io.File(runtimeDir, "bin").takeIf { it.isDirectory }
                ?: java.io.File(runtimeDir, "Contents/Home/bin").takeIf { it.isDirectory }
                ?: return@forEach
            launcherNames.forEach { name ->
                val src = jdkBin.resolve(name)
                if (src.isFile) {
                    src.copyTo(java.io.File(binDir, name), overwrite = true)
                    java.io.File(binDir, name).setExecutable(true)
                }
            }
        }
    }
}
