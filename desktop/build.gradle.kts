import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.pdfbox.jvm)

    testImplementation(libs.junit)
}

compose.desktop {
    application {
        mainClass = "com.arifsdocviewer.desktop.MainKt"

        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Exe)
            packageName = "ArifsDocViewer"
            packageVersion = "4.0.1"
            includeAllModules = true
            description = "Minimal Document Viewer, Light Editor & Offline PDF Toolkit"
            vendor = "ArifsDocViewer"

            macOS {
                bundleID = "com.arifsdocviewer.desktop"
            }
            windows {
                menuGroup = "ArifsDocViewer"
                upgradeUuid = "9a616027-8c76-4df0-9adc-76a5273dca93"
                perUserInstall = true
            }
        }
    }
}
