plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlin.multiplatform.library)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    android {
        namespace = "com.empyr.connect.shared"
        compileSdk {
            version = release(37) {
                minorApiLevel = 0
            }
        }
        minSdk = 24
    }

    jvm()

    iosArm64()
    iosSimulatorArm64()
    iosX64()

    listOf(iosArm64(), iosSimulatorArm64(), iosX64()).forEach { target ->
        target.binaries.framework {
            baseName = "EmpyrShared"
            isStatic = true
        }
    }

    sourceSets {
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.ui)
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
            implementation("dev.gitlive:firebase-auth:3.0.0")
            implementation("dev.gitlive:firebase-firestore:3.0.0")
        }
        jvmMain.dependencies {
            implementation(compose.desktop.currentOs)
            implementation("com.github.javakeyring:java-keyring:1.0.4")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

compose.desktop {
    application {
        mainClass = "com.empyr.connect.desktop.MainKt"
        nativeDistributions {
            packageName = "EMPYR CONNECT"
            packageVersion = "1.0.0"
            targetFormats(
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Msi,
                org.jetbrains.compose.desktop.application.dsl.TargetFormat.Dmg
            )
        }
    }
}
