plugins {
    id("io.papermc.paperweight.userdev")
}

// Used from 1.21.4 to 1.21.11
dependencies {
    paperweight.paperDevBundle("1.21.4-R0.1-SNAPSHOT")
    compileOnly(project(":"))
}
