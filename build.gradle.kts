import net.vivin.gradle.versioning.tasks.TagTask
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

plugins {
    id("com.gradle.plugin-publish") version "0.14.0"
    id("io.alcide.gradle-semantic-build-versioning") apply false
    kotlin("jvm") version "1.4.32"
    groovy
    `maven-publish`
    jacoco
    `java-gradle-plugin`
}


group = "io.alcide"

tasks.withType<TagTask> {
    dependsOn(tasks.publishPlugins)
}
tasks.publishPlugins {
    dependsOn(tasks.build)
}

repositories {
    mavenCentral()
}

java {
    sourceCompatibility = JavaVersion.VERSION_1_8
}

tasks.withType<KotlinCompile> {
    kotlinOptions {
        jvmTarget = "1.8"
        // match the Kotlin version embedded in the oldest supported Gradle
        apiVersion = "1.4"
        languageVersion = "1.4"
    }
}

extra["gradle.publish.key"] = System.getenv("PUBLISH_KEY")
extra["gradle.publish.secret"] = System.getenv("PUBLISH_SECRET")

val createPluginClasspathFile by tasks.registering {
    inputs.files(sourceSets.main.get().runtimeClasspath)
    outputs.dir(temporaryDir)
    doLast {
        File(temporaryDir, "plugin-classpath.txt").writeText(sourceSets.main.get().runtimeClasspath.joinToString("\n"))
    }
}

val jacocoRuntime by configurations.creating

val createJacocoAgentClasspathFile by tasks.registering {
    inputs.files(jacocoRuntime)
    outputs.dir(temporaryDir)
    doLast {
        File(temporaryDir, "jacoco-agent-classpath.txt").writeText(
            "${jacocoRuntime.asPath}\n${tasks.test.get().the<JacocoTaskExtension>().destinationFile!!.absolutePath}"
        )
    }
}

dependencies {
    implementation("org.eclipse.jgit:org.eclipse.jgit:5.11.0.202103091610-r")

    testImplementation("org.eclipse.jgit:org.eclipse.jgit.junit:5.11.0.202103091610-r")
    testImplementation("org.jmockit:jmockit:1.49")
    testImplementation("org.spockframework:spock-core:1.3-groovy-2.5") {
        exclude(group = "org.codehaus.groovy", module = "groovy-all")
    }
    testRuntimeOnly("cglib:cglib-nodep:3.3.0")
    testRuntimeOnly("org.objenesis:objenesis:3.2")

    jacocoRuntime("org.jacoco:org.jacoco.agent:${jacoco.toolVersion}:runtime")

    testRuntimeOnly(files(createPluginClasspathFile))
    testRuntimeOnly(files(createJacocoAgentClasspathFile))
}

tasks.jacocoTestReport {
    reports {
        xml.isEnabled = true
    }
}

tasks.test {
    if(System.getenv("CIRCLECI") != null) {
        maxHeapSize = "1G"
    }
    environment("message", "test env")
    environment("emptyMessage", "")
    the<JacocoTaskExtension>().includes = listOf("net.vivin.gradle.versioning.*")
    finalizedBy(tasks.jacocoTestReport)
    doFirst {
        delete(the<JacocoTaskExtension>().destinationFile!!)
    }
}

gradlePlugin {
    plugins {
        create("semanticBuildVersioningPlugin") {
            id = "io.alcide.gradle-semantic-build-versioning"
            implementationClass = "net.vivin.gradle.versioning.SemanticBuildVersioningPlugin"
        }
    }
}

pluginBundle {
    website = "https://github.com/alcideio/gradle-semantic-build-versioning"
    vcsUrl = "https://github.com/alcideio/gradle-semantic-build-versioning"
    description = "This is a Gradle settings-plugin that provides support for semantic versioning of builds. It is quite easy to use and extremely configurable. The plugin allows you to bump the major, minor, patch or pre-release version based on the latest version, which is identified from a git tag. It also allows you to bump pre-release versions based on a scheme that you define. The version can be bumped by using version-component-specific project properties or can be bumped automatically based on the contents of a commit message. If no manual bumping is done via commit message or project property, the plugin will increment the version-component with the lowest precedence; this is usually the patch version, but can be the pre-release version if the latest version is a pre-release one. The plugin does its best to ensure that you do not accidentally violate semver rules while generating your versions; in cases where this might happen the plugin forces you to be explicit about violating these rules. As this is a settings plugin, it is applied to settings.gradle and version calculation is therefore performed right at the start of the build, before any projects are configured. This means that the project version is immediately available (almost as if it were set explicitly - which it effectively is), and will never change during the build (barring some other, external task that attempts to modify the version during the build). While the build is running, tagging or changing the project properties will not influence the version that was calculated at the start of the build."
    tags = listOf("versioning", "semantic-versioning", "git", "build-versioning", "auto-versioning", "version")

    plugins {
        named("semanticBuildVersioningPlugin") {
            id = "io.alcide.gradle-semantic-build-versioning"
            displayName = "Gradle Semantic Build Versioning Plugin"
        }
    }
}

tasks.wrapper {
    gradleVersion = "6.8.3"
}
