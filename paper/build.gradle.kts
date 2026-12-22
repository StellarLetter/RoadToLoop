import java.io.File
import org.gradle.api.file.FileTreeElement
import org.gradle.api.specs.Spec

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
// plugin is installed. Same local-jar convention as the Fabric build.
val voicechatJar = listOf(
    rootProject.file("../../../dist/paper-plugins/voicechat-bukkit-2.6.28.jar"),
    rootProject.file("../../../../dist/paper-plugins/voicechat-bukkit-2.6.28.jar"),
    rootProject.file("../voicechat-bukkit-2.6.28.jar"),
).firstOrNull { it.isFile }

dependencies {
    if (voicechatJar != null) {
        compileOnly(files(voicechatJar))
    }
    // Server internals (Mojang-mapped, same names as the Fabric project's net.minecraft.* sources).
    paperweight.paperDevBundle(paperBundleVersion)

    testImplementation("org.junit.jupiter:junit-jupiter:5.11.4")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.11.4")
}

// Reuse the platform-neutral part of the Fabric project's sources. The files listed here are the
// Fabric platform layer (entry point, Fabric events/attachments/networking/config/commands, mixins,
// client-only code) and are replaced by Paper implementations in paper/src with the same packages.
val sharedJava: File = layout.projectDirectory.dir("../src/main/java").asFile

val replaced = listOf(
    "me/stellarletter/enchants/RoadToLoopMod.java",
    "me/stellarletter/enchants/mixin/**",
    "me/stellarletter/enchants/client/**",
    "me/stellarletter/enchants/network/**",
    "me/stellarletter/enchants/config/ModConfig.java",
    "me/stellarletter/enchants/command/ModCommands.java",
    "me/stellarletter/enchants/command/DebugCommands.java",
    "me/stellarletter/enchants/compat/VoiceChatIntegration.java",
    "me/stellarletter/enchants/anvil/EilesAnvilEvents.java",
    "me/stellarletter/enchants/anvil/EilesAnvilMenu.java",
    "me/stellarletter/enchants/shelf/ShelfEvents.java",
    "me/stellarletter/enchants/xp/ModAttachments.java",
    "me/stellarletter/enchants/xp/CrimsonXpManager.java",
    "me/stellarletter/enchants/cost/CostAttachments.java",
    "me/stellarletter/enchants/cost/CostStatusManager.java",
    "me/stellarletter/enchants/potion/PotionAttachments.java",
    "me/stellarletter/enchants/potion/PotionStatusManager.java",
    "me/stellarletter/enchants/expansion/ExpansionStorage.java",
    "me/stellarletter/enchants/expansion/ExpansionContainer.java",
    "me/stellarletter/enchants/shelf/SpecialShelfContainer.java",
    "me/stellarletter/enchants/shelf/SpecialShelfMenu.java",
    "me/stellarletter/enchants/expansion/ExpansionInventory.java",
    "me/stellarletter/enchants/expansion/ExpansionInventoryHost.java",
    "me/stellarletter/enchants/table/EnchantmentTablePosAccess.java",
)

fun under(file: File, root: File): Boolean =
    file.canonicalPath.startsWith(root.canonicalPath + File.separator)

val replacedExact = replaced.filterNot { it.endsWith("/**") }.toSet()
val replacedDirs = replaced.filter { it.endsWith("/**") }.map { it.removeSuffix("/**") + "/" }

sourceSets {
    main {
        java {
            srcDir(sharedJava)
            // Only skip the Fabric platform files in the shared tree; paper/src keeps its own
            // replacements with the same package and class names.
            exclude(object : Spec<FileTreeElement> {
                override fun isSatisfiedBy(element: FileTreeElement): Boolean {
                    val file = element.file
                    if (!under(file, sharedJava)) {
                        return false
                    }
                    val rel = sharedJava.toPath().relativize(file.toPath()).toString().replace('\\', '/')
                    return rel in replacedExact || replacedDirs.any { rel.startsWith(it) }
                }
            })
        }
        resources {
            srcDir("../src/main/resources")
            exclude("fabric.mod.json", "roadtoloop.mixins.json")
        }
    }
    test {
        java {
            srcDir("../src/test/java")
            // Client-only and mixin-layout tests do not apply to the Paper platform layer.
            exclude(
                "me/stellarletter/enchants/client/**",
                "me/stellarletter/enchants/expansion/ExpansionInventoryTest.java",
            )
        }
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = javaVersion
    options.compilerArgs.addAll(listOf("-Xlint:-classfile", "-Xlint:-processing", "-Xlint:-deprecation"))
}

tasks.test {
    useJUnitPlatform()
    // Shared tests address resources relative to the mod repository root (as under Fabric).
    workingDir = project.projectDir.parentFile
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
