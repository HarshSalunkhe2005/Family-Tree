import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.5.0"
    kotlin("plugin.serialization") version "2.5.0"
    kotlin("plugin.compose") version "2.5.0"
    id("org.jetbrains.compose") version "1.13.0"
}

version = "2.0.0"

dependencies {
    implementation("org.jetbrains.compose.desktop:desktop:1.13.0")
    implementation("org.jetbrains.compose.material3:material3:1.13.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.13.0")
    testImplementation(kotlin("test-junit"))
    testImplementation("org.jetbrains.compose.ui:ui-test-junit4:1.13.0")
}

kotlin {
    jvmToolchain(21)
    compilerOptions { allWarningsAsErrors.set(true)
        optIn.addAll(
            "androidx.compose.ui.ExperimentalComposeUiApi",
            "androidx.compose.material3.ExperimentalMaterial3Api",
        ) }
}

tasks.test {
    systemProperty("shots", providers.gradleProperty("shots").getOrElse(""))
}

compose.desktop.application {
    mainClass = "familytree.MainKt"
    // A small, quick-starting desktop app: no need for the server-size defaults.
    jvmArgs += listOf("-Xmx512m", "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-Dfile.encoding=UTF-8")
    nativeDistributions {
        targetFormats(TargetFormat.Msi)
        modules("java.instrument", "jdk.unsupported")
        packageName = "Family Tree"
        packageVersion = version.toString()
        description = "Family tree that names every relation in English, Hindi and Marathi"
        vendor = "Harsh Salunkhe"
        windows {
            iconFile.set(file("src/main/resources/icon.ico"))
            menu = true
            shortcut = true
            perUserInstall = true
            upgradeUuid = "6f0a2c1e-6d0b-4b67-9d53-2f3a7c1d9e84"
        }
    }
}
