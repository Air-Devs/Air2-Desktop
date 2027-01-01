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
