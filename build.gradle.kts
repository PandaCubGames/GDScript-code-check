import org.jetbrains.intellij.platform.gradle.IntelliJPlatformType
import org.jetbrains.intellij.platform.gradle.TestFrameworkType
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    id("org.jetbrains.kotlin.jvm") version "2.3.0"
    id("org.jetbrains.intellij.platform") version "2.20.1"
}

group = providers.gradleProperty("pluginGroup").get()
version = providers.gradleProperty("pluginVersion").get()

kotlin {
    // Rider 2026.3 runs on Java 25, so building and testing against it needs a JDK 25.
    // The bytecode stays at Java 21 to keep the plugin loadable in the older IDEs it supports.
    jvmToolchain(25)
}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_21
        // The oldest supported IDE bundles the Kotlin 2.2 standard library.
        apiVersion = KotlinVersion.KOTLIN_2_2
        // Call the platform's interface defaults directly instead of copying a bridge for each
        // of them into the plugin's classes.
        freeCompilerArgs.add("-jvm-default=no-compatibility")
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 21
}

repositories {
    mavenCentral()
    intellijPlatform {
        defaultRepositories()
    }
}

dependencies {
    intellijPlatform {
        rider(providers.gradleProperty("platformVersion"))
        testFramework(TestFrameworkType.Platform)
        pluginVerifier()
    }
    testImplementation("junit:junit:4.13.2")
}

intellijPlatform {
    pluginConfiguration {
        ideaVersion {
            sinceBuild = providers.gradleProperty("pluginSinceBuild")
            untilBuild = provider { null }
        }
    }
    pluginVerification {
        ides {
            // The newest and the oldest Rider the plugin declares support for.
            for (rider in listOf(providers.gradleProperty("platformVersion"), providers.gradleProperty("pluginOldestRider"))) {
                create(IntelliJPlatformType.Rider, rider) {
                    useInstaller = false
                }
            }
        }
    }
}

// Rider cannot open a project in tests without a .NET solution behind it, so the tests that need
// a running IDE (the `ide` package) run in IntelliJ IDEA, which shares the platform code the
// plugin uses. `test` keeps to the analyzer tests; `testIdea` runs everything.
val ideTests = "**/gdcodecheck/ide/**"

tasks.test {
    exclude(ideTests)
    // Lets `-Pgdcodecheck.fixtures=<dir>` point the gdradon comparison at another set of scripts.
    providers.gradleProperty("gdcodecheck.fixtures").orNull?.let { systemProperty("gdcodecheck.fixtures", it) }
}

val testIdea = intellijPlatformTesting.testIde.register("testIdea") {
    type = IntelliJPlatformType.IntellijIdea
    version = providers.gradleProperty("platformVersion")
    useInstaller = false
    testFramework(TestFrameworkType.Platform)
    task {
        testClassesDirs = sourceSets.test.get().output.classesDirs
        include(ideTests)
    }
}

tasks.check {
    dependsOn(testIdea.map { it.task })
}
