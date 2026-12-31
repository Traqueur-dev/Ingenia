plugins {
    id("com.gradleup.shadow") version "9.6.1"
    id("xyz.jpenilla.run-paper") version "3.2.0"
}

// A plugin to try the library on a real server: ./gradlew :test-plugin:runServer
dependencies {
    compileOnly("io.papermc.paper:paper-api:1.21.4-R0.1-SNAPSHOT")
    implementation(project(":"))
}

tasks.processResources {
    val version = project.version.toString()
    inputs.property("version", version)
    filteringCharset = "UTF-8"
    filesMatching("plugin.yml") {
        expand("version" to version)
    }
}

tasks.shadowJar {
    archiveFileName.set("test-plugin.jar")
    relocate("fr.traqueur.ingenia", "fr.traqueur.testplugin.libs.ingenia")
    // Paper then keeps its own names, instead of the ones of Spigot
    manifest {
        attributes["paperweight-mappings-namespace"] = "mojang"
    }
}

tasks.jar {
    archiveClassifier.set("plain")
}

tasks.build {
    dependsOn(tasks.shadowJar)
}

tasks.runServer {
    minecraftVersion("1.21.4")
}
