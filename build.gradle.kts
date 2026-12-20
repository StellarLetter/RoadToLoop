plugins {
    id("net.fabricmc.fabric-loom") version "1.19-SNAPSHOT"
    id("java")
}

group = "me.stellarletter"
version = "0.5.0"
base {
    archivesName = "roadtoloop"
}

fun prop(name: String): String =
    providers.gradleProperty(name).orNull
        ?: throw GradleException("gradle.properties is missing $name")

val minecraftVersion = prop("minecraft_version")
val loaderVersion = prop("loader_version")
val fabricVersion = prop("fabric_version")
val javaVersion = prop("java_version")

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(javaVersion.toInt())
    }
}

repositories {
    mavenCentral()
}

// Simple Voice Chat 是可选依赖：只在编译期使用它的 API，运行时若没装则 voicechat 入口点不会被调用。
// 本地工作区（mods/SpecialEnchant 与 .worktrees/roadtoloop/<task>）两种目录都能找到它。
val voicechatJar = listOf(
    rootProject.file("../voicechat-fabric-2.6.28+26.4.jar"),
    rootProject.file("../../../mods/voicechat-fabric-2.6.28+26.4.jar")
).firstOrNull { it.isFile }
if (voicechatJar == null) {
    logger.warn("Simple Voice Chat jar not found; the optional voicechat entrypoint will not compile")
}

dependencies {
    minecraft("com.mojang:minecraft:$minecraftVersion")
    implementation("net.fabricmc:fabric-loader:$loaderVersion")
    implementation("net.fabricmc.fabric-api:fabric-api:$fabricVersion")
    if (voicechatJar != null) {
        compileOnly(files(voicechatJar))
    }

    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.11.4")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = javaVersion.toInt()
    options.compilerArgs.addAll(listOf("-Xlint:-classfile", "-Xlint:-processing", "-Xlint:-deprecation"))
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "failed", "skipped")
    }
}

tasks.processResources {
    val props = mapOf("version" to project.version.toString())
    inputs.properties(props)
    filesMatching("fabric.mod.json") {
        expand(props)
    }
}

// Explicit test-server deploy; never touch the production server from `build`.
val testServerModsDir = layout.projectDirectory.dir("../../server/26.4-fabric-localtest/mods")

tasks.register<Copy>("deployToTestServer") {
    group = "fabric"
    description = "Copy the built mod jar into the local 26.4 test server mods folder"
    dependsOn(tasks.named("jar"))
    from(tasks.named<Jar>("jar").flatMap { it.archiveFile })
    into(testServerModsDir)
}
