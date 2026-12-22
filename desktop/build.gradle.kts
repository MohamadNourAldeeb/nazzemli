import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    kotlin("jvm") version "2.4.21"
    kotlin("plugin.compose") version "2.4.21"
    kotlin("plugin.serialization") version "2.4.21"
    id("org.jetbrains.compose") version "1.13.0"
}

group = "com.nazzemli"
version = "1.0.0"

kotlin { jvmToolchain(21) }
tasks.test { useJUnitPlatform(); testLogging { showStandardStreams = true; exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL } }

dependencies {
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.9.0")
    implementation("org.xerial:sqlite-jdbc:3.50.3.0")
    implementation("com.google.zxing:core:3.5.3")
    implementation("net.java.dev.jna:jna-platform:5.17.0")
    testImplementation(kotlin("test"))
    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.11.4")
}

compose.desktop {
    application {
        mainClass = "com.nazzemli.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi)
            packageName = "Nazzemli"
            packageVersion = "1.0.0"
            vendor = "Nazzemli"
            windows { menu = true; shortcut = true; perUserInstall = true; upgradeUuid = "5b1f8e0e-6b8a-4c55-9a43-2f6f1c0a7d11" }
        }
    }
}

tasks.register<JavaExec>("fakePhone") {
    classpath = sourceSets["test"].runtimeClasspath
    mainClass.set("FakePhoneKt")
    args = (project.findProperty("phoneArgs") as String? ?: "").split(" ")
}

// ---- Windows package built from Linux: app jar + Windows-flavoured dependencies ----
val winRuntime: Configuration by configurations.creating {
    extendsFrom(configurations["implementation"])
    exclude(group = "org.jetbrains.skiko", module = "skiko-awt-runtime-linux-x64")
    exclude(group = "org.jetbrains.compose.desktop", module = "desktop-jvm-linux-x64")
    isCanBeResolved = true; isCanBeConsumed = false
    val src = configurations["runtimeClasspath"].attributes
    attributes { src.keySet().forEach { k -> @Suppress("UNCHECKED_CAST") attribute(k as Attribute<Any>, src.getAttribute(k)!!) } }
}
dependencies { winRuntime(compose.desktop.windows_x64) }

tasks.register("windowsLibs") {
    dependsOn(tasks.jar)
    val out = layout.buildDirectory.dir("win/app/lib")
    doLast {
        val dir = out.get().asFile; dir.deleteRecursively(); dir.mkdirs()
        tasks.jar.get().archiveFile.get().asFile.copyTo(File(dir, "nazzemli.jar"))
        winRuntime.resolvedConfiguration.resolvedArtifacts.forEach { a ->
            val id = a.moduleVersion.id
            a.file.copyTo(File(dir, "${id.group}.${a.file.name}"), overwrite = true)
        }
    }
}
