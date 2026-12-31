rootProject.name = "Ingenia"

pluginManagement {
    repositories {
        gradlePluginPortal()
        maven("https://repo.papermc.io/repository/maven-public/")
    }
}

// The code that depends on the version of the game, one module per family of versions
include("nms:v1_21", "nms:v26")
include("test-plugin")
