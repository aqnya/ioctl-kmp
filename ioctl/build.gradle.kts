@file:OptIn(org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi::class)

import org.gradle.api.publish.maven.MavenPublication
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.library")
    id("maven-publish")
}

// JitPack multi-module coordinate prefix: com.github.<user>.<repo>
group = "com.github.aqnya.ioctl-kmp"
version = providers.gradleProperty("version")
    .orElse(providers.environmentVariable("VERSION"))
    .orElse("1.0.0")
    .get()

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

publishing {
    publications.withType<MavenPublication>().configureEach {
        pom {
            name.set("ioctl-kmp")
            description.set("Direct Linux ioctl(2) access for Kotlin Multiplatform")
            url.set("https://github.com/aqnya/ioctl-kmp")
            licenses {
                license {
                    name.set("The Apache License, Version 2.0")
                    url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                }
            }
            developers {
                developer {
                    id.set("aqnya")
                    name.set("aqnya")
                    url.set("https://github.com/aqnya")
                    email.set("aqnya@users.noreply.github.com")
                }
            }
            scm {
                url.set("https://github.com/aqnya/ioctl-kmp")
                connection.set("scm:git:https://github.com/aqnya/ioctl-kmp.git")
                developerConnection.set("scm:git:ssh://git@github.com/aqnya/ioctl-kmp.git")
            }
        }
    }
}

tasks.withType<Test>().configureEach {
    // On Termux/Android hosts the JVM needs the bionic JNA dispatch library.
    val jnaBootLibraryPath = providers.gradleProperty("jnaBootLibraryPath").orNull
        ?: providers.environmentVariable("JNA_BOOT_LIBRARY_PATH").orNull
    jnaBootLibraryPath?.let {
        systemProperty("jna.boot.library.path", it)
    }
    testLogging {
        events("passed", "skipped", "failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}
