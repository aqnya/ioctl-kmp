@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)

import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.library")
    id("maven-publish")
}

group = "dev.ioctl"
version = "1.0.0"

kotlin {
    applyDefaultHierarchyTemplate {
        common {
            // Implementation shared by JVM and Android (JNA is available on both).
            group("jna") {
                withJvm()
                withAndroidTarget()
            }
        }
    }

    jvm {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    androidTarget {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
        publishLibraryVariants("release")
    }

    sourceSets {
        val commonTest by getting {
            dependencies {
                implementation(kotlin("test"))
            }
        }

        val jnaMain by getting

        val jvmMain by getting {
            dependencies {
                implementation("net.java.dev.jna:jna:5.19.1")
            }
        }

        val jvmTest by getting {
            dependencies {
                implementation(kotlin("test"))
            }
        }

        val androidMain by getting {
            dependencies {
                implementation("net.java.dev.jna:jna:5.19.1@aar")
            }
        }
    }
}

android {
    namespace = "dev.ioctl"
    compileSdk = 34
    buildToolsVersion = "34.0.0"

    defaultConfig {
        minSdk = 21
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

tasks.withType<Test>().configureEach {
    // On Termux/Android hosts the JVM needs the bionic JNA dispatch library.
    providers.environmentVariable("JNA_BOOT_LIBRARY_PATH").orNull?.let {
        systemProperty("jna.boot.library.path", it)
    }
    testLogging {
        events("passed", "skipped", "failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
