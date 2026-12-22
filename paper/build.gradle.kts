plugins {
    java
    id("io.papermc.paperweight.userdev") version "2.0.0-beta.21"
}

group = "me.stellarletter"
version = "0.6.1"
base {
    archivesName = "RoadToLoop-Paper"
}

// Paper 26.4 / Minecraft 26.4 need Java 25.
val javaVersion = 25
val paperBundleVersion = "26.4.build.71-alpha"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(javaVersion)
    }
}

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

// Optional Simple Voice Chat integration: compile only, absent at runtime unless the voicechat
// plugin is installed.
val voicechatJar = listOf(
    rootProject.file("../../../dist/paper-plugins/voicechat-bukkit-2.6.28.jar"),
    rootProject.file("../../../../dist/paper-plugins/voicechat-bukkit-2.6.28.jar"),
    rootProject.file("../voicechat-bukkit-2.6.28.jar"),
).firstOrNull { it.isFile }

dependencies {
    if (voicechatJar != null) {
        compileOnly(files(voicechatJar))
    }
    // Server internals (Mojang-mapped Minecraft 26.4 classes).
    paperweight.paperDevBundle(paperBundleVersion)

    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.11.4")
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = javaVersion
    options.compilerArgs.addAll(listOf("-Xlint:-classfile", "-Xlint:-processing", "-Xlint:-deprecation"))
}

tasks.test {
    useJUnitPlatform()
    // Tests address resources relative to this plugin project's root.
    workingDir = project.projectDir
    testLogging {
        events("passed", "failed", "skipped")
    }
}

tasks.processResources {
    val props = mapOf("version" to project.version.toString())
    inputs.properties(props)
    filesMatching("*.yml") {
        expand(props)
    }
}
