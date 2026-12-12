plugins {
    java
    id("com.gradleup.shadow") version "9.6.1"
    id("xyz.jpenilla.run-paper") version "3.1.0"
}

group = "dev.timberlite"
version = "1.1.0"
description = "Modern, smart and visual tree felling for Spigot, Paper and Folia servers."

// The oldest supported server version. The plugin is compiled against this API so it runs on 1.21.x through 26.x.
val spigotApi = "1.21.1-R0.1-SNAPSHOT"
val paperApi = "1.21.1-R0.1-SNAPSHOT"
val adventure = "4.26.1"
val adventurePlatform = "4.4.1"

repositories {
    mavenCentral()
    maven("https://hub.spigotmc.org/nexus/content/repositories/snapshots/")
    maven("https://repo.papermc.io/repository/maven-public/")
}

// Folia-only code (region and entity schedulers). It is compiled against the Paper API and loaded only on Folia,
// so the main code can stay on the plain Spigot API.
val folia: SourceSet by sourceSets.creating {
    compileClasspath += sourceSets.main.get().output
}

dependencies {
    compileOnly("org.spigotmc:spigot-api:$spigotApi")

    implementation("net.kyori:adventure-api:$adventure")
    implementation("net.kyori:adventure-text-minimessage:$adventure")
    implementation("net.kyori:adventure-platform-bukkit:$adventurePlatform")

    "foliaCompileOnly"("io.papermc.paper:paper-api:$paperApi")

    testImplementation("org.spigotmc:spigot-api:$spigotApi")
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

configurations {
    // The Folia code also sees the main dependencies (Adventure) but must not pull in the Spigot API.
    named("foliaCompileClasspath") { extendsFrom(getByName("implementation")) }
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}

tasks {
    withType<JavaCompile>().configureEach {
        options.encoding = "UTF-8"
        // Minecraft 1.21.x servers run on Java 21.
        options.release = 21
    }

    processResources {
        filteringCharset = "UTF-8"
        val props = mapOf("version" to project.version, "description" to project.description)
        inputs.properties(props)
        filesMatching("plugin.yml") { expand(props) }
    }

    jar {
        enabled = false
    }

    shadowJar {
        archiveBaseName = "TimberLite"
        archiveClassifier = ""
        from(folia.output)
        // Relocate the bundled libraries so they never clash with the server's or another plugin's copy.
        relocate("net.kyori", "dev.timberlite.lib.kyori")
        exclude("META-INF/maven/**", "META-INF/versions/**/module-info.class", "module-info.class")
        mergeServiceFiles()
    }

    assemble {
        dependsOn(shadowJar)
    }

    test {
        useJUnitPlatform()
    }

    runServer {
        minecraftVersion("1.21.1")
    }
}
