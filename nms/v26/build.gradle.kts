plugins {
    id("io.papermc.paperweight.userdev")
}

// Used on 26.x, whose classes need Java 25 to compile. The result stays readable by Java 21, like the rest of the jar
java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(25))
    disableAutoTargetJvm()
}

dependencies {
    paperweight.paperDevBundle("26.1.2.build.74-stable")
    compileOnly(project(":"))
}
