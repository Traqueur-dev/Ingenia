import com.vanniktech.maven.publish.JavaLibrary
import com.vanniktech.maven.publish.JavadocJar
import com.vanniktech.maven.publish.SourcesJar

plugins {
    id("java-library")
    id("jacoco")
    id("com.vanniktech.maven.publish") version "0.37.0"
    id("io.papermc.paperweight.userdev") version "2.0.0-beta.24" apply false
}

allprojects {
    group = "dev.traqueur.ingenia"
    version = rootProject.property("version") as String

    apply(plugin = "java-library")

    repositories {
        mavenCentral()
        maven("https://repo.papermc.io/repository/maven-public/")
    }

    java {
        toolchain.languageVersion.set(JavaLanguageVersion.of(21))
    }

    tasks.withType<JavaCompile>().configureEach {
        options.release.set(21)
        options.encoding = "UTF-8"
    }

    tasks.withType<Javadoc>().configureEach {
        options.encoding = "UTF-8"
    }
}

// The modules of nms/, put inside the published jar
val nms = configurations.create("nms") {
    isTransitive = false
}

dependencies {
    // The oldest supported version, and only its API: the internal code of the game is in nms/
    compileOnly("io.papermc.paper:paper-api:1.21.4-R0.1-SNAPSHOT")

    nms(project(":nms:v1_21", "runtimeElements"))
    nms(project(":nms:v26", "runtimeElements"))

    testImplementation("io.papermc.paper:paper-api:1.21.4-R0.1-SNAPSHOT")
    testImplementation("org.junit.jupiter:junit-jupiter:6.1.0")
    // Gradle 9 no longer provides the JUnit Platform launcher, it has to be declared
    testRuntimeOnly("org.junit.platform:junit-platform-launcher:6.1.0")
}

// Maven Central (Central Portal). The credentials and the signing key come from Gradle properties, in the CI from the
// environment: ORG_GRADLE_PROJECT_mavenCentralUsername, ORG_GRADLE_PROJECT_mavenCentralPassword,
// ORG_GRADLE_PROJECT_signingInMemoryKey, ORG_GRADLE_PROJECT_signingInMemoryKeyPassword.
mavenPublishing {
    configure(JavaLibrary(javadocJar = JavadocJar.Javadoc(), sourcesJar = SourcesJar.Sources()))
    coordinates(project.group.toString(), "core", project.version.toString())
    publishToMavenCentral()
    // Signed when a key is given: always in the release workflow, never needed for a local build
    if (providers.gradleProperty("signingInMemoryKey").isPresent) {
        signAllPublications()
    }

    pom {
        name.set("Ingenia")
        description.set("Custom machines for Paper plugins: any block, a menu, fuel, progress and storage")
        inceptionYear.set("2026")
        url.set("https://github.com/Traqueur-dev/Ingenia")
        licenses {
            license {
                name.set("MIT License")
                url.set("https://opensource.org/licenses/MIT")
                distribution.set("repo")
            }
        }
        developers {
            developer {
                id.set("traqueur")
                name.set("Traqueur")
                url.set("https://github.com/Traqueur-dev")
            }
        }
        scm {
            connection.set("scm:git:git://github.com/Traqueur-dev/Ingenia.git")
            developerConnection.set("scm:git:ssh://git@github.com/Traqueur-dev/Ingenia.git")
            url.set("https://github.com/Traqueur-dev/Ingenia")
        }
        issueManagement {
            system.set("GitHub")
            url.set("https://github.com/Traqueur-dev/Ingenia/issues")
        }
    }
}

tasks.javadoc {
    // Not for the plugins that use the library
    exclude("fr/traqueur/ingenia/internal/**")
    (options as StandardJavadocDocletOptions).addBooleanOption("Xdoclint:all", true)
    (options as StandardJavadocDocletOptions).addBooleanOption("Werror", true)
}

tasks.jar {
    dependsOn(nms)
    from({ nms.map { zipTree(it) } }) {
        exclude("META-INF/**")
    }
    manifest {
        attributes["Implementation-Version"] = project.version.toString()
    }
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("skipped", "failed")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
    finalizedBy(tasks.jacocoTestReport)
}

tasks.jacocoTestReport {
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
}
