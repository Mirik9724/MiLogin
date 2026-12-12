import org.jetbrains.gradle.ext.settings
import org.jetbrains.gradle.ext.taskTriggers

plugins {
    kotlin("jvm") version "2.4.21"
    kotlin("kapt") version "2.4.21"
    id("com.gradleup.shadow") version "9.4.1"
    id("eclipse")
    id("org.jetbrains.gradle.plugin.idea-ext") version "1.1.8"
    id("xyz.jpenilla.run-velocity") version "3.1.0"
    id("xyz.jpenilla.run-paper") version "3.1.0"
}

group = "net.Mirik9724"
version = "0.3.3"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/") {
        name = "papermc-repo"
    }
    maven { url = uri("https://jitpack.io") }
    maven {
        url = uri("https://dv8tion.net")
    }
}

dependencies {
    compileOnly("com.velocitypowered:velocity-api:4.3.0")
    kapt("com.velocitypowered:velocity-api:4.3.0")

    implementation("com.nulab-inc:zxcvbn:1.9.0")

//    implementation("org.telegram:telegrambots-longpolling:7.1.0")
//    implementation("net.dv8tion:jda:5.0.0-beta.20") {
//        exclude(module = "opus-java")
//    }

    compileOnly("com.github.Mirik9724:MirikAPI:v0.1.5.10")
    compileOnly(files("libs/WLU.jar"))
    compileOnly(files("libs/limboapi-1.2.0.jar"))
}

tasks {
    runVelocity {
        velocityVersion("4.3.0")
    }

    runServer {
        minecraftVersion("1.20.1")
        runDirectory(file("run2"))
        pluginJars.setFrom()
    }
}

val targetJavaVersion = 25
kotlin {
    jvmToolchain(targetJavaVersion)
}

val templateSource = file("src/main/templates")
val templateDest = layout.buildDirectory.dir("generated/sources/templates")
val generateTemplates = tasks.register<Copy>("generateTemplates") {
    val props = mapOf("version" to project.version)
    inputs.properties(props)

    from(templateSource)
    into(templateDest)
    expand(props)
}

sourceSets.main.configure { java.srcDir(generateTemplates.map { it.outputs }) }

project.idea.project.settings.taskTriggers.afterSync(generateTemplates)
project.eclipse.synchronizationTasks(generateTemplates)

tasks.shadowJar {
    exclude("net/Mirik9724/MiLogin/linking/**")
}

kotlin {
    sourceSets {
        main {
            kotlin.exclude("net/Mirik9724/MiLogin/linking/**")
        }
    }
}
