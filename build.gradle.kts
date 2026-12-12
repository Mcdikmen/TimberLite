plugins {
    java
    id("xyz.jpenilla.run-paper") version "3.1.0"
}

group = "dev.timberlite"
version = "1.0.0"
description = "Modern, smart and visual tree felling for Paper servers."

val paperApi = "26.1.2.build.74-stable"

repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
}

dependencies {
    compileOnly("io.papermc.paper:paper-api:$paperApi")

    testImplementation("io.papermc.paper:paper-api:$paperApi")
    testImplementation(platform("org.junit:junit-bom:6.1.3"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(25)
}

tasks {
    compileJava {
        options.encoding = "UTF-8"
        options.release = 25
    }

    processResources {
        filteringCharset = "UTF-8"
        val props = mapOf("version" to project.version, "description" to project.description)
        inputs.properties(props)
        filesMatching("plugin.yml") { expand(props) }
    }

    jar {
        archiveBaseName = "TimberLite"
    }

    test {
        useJUnitPlatform()
    }

    runServer {
        minecraftVersion("26.1.2")
    }
}
