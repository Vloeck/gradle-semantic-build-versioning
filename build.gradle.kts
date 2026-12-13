import net.vivin.gradle.versioning.tasks.TagTask
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    id("com.gradle.plugin-publish") version "2.2.1"
    id("io.alcide.gradle-semantic-build-versioning") apply false
    kotlin("jvm") version "2.5.0"
    groovy
    jacoco
}


group = "de.vloeck"

tasks.withType<TagTask> {
    dependsOn(tasks.publishPlugins)
}
tasks.publishPlugins {
    dependsOn(tasks.build)
}

repositories {
    mavenCentral()
}

kotlin {
    // JGit 8 requires Java 25
    jvmToolchain(25)
    compilerOptions {
        // match the Kotlin version embedded in the oldest supported Gradle (9.1, the first one running on Java 25)
        apiVersion = KotlinVersion.KOTLIN_2_2
        languageVersion = KotlinVersion.KOTLIN_2_2
    }
}

extra["gradle.publish.key"] = System.getenv("PUBLISH_KEY")
extra["gradle.publish.secret"] = System.getenv("PUBLISH_SECRET")

val createPluginClasspathFile = tasks.register("createPluginClasspathFile") {
    val runtimeClasspath = sourceSets.main.get().runtimeClasspath
    val outputFile = temporaryDir.resolve("plugin-classpath.txt")
    inputs.files(runtimeClasspath)
    outputs.dir(temporaryDir)
    doLast {
        outputFile.writeText(runtimeClasspath.joinToString("\n"))
    }
}

val jacocoRuntime = configurations.create("jacocoRuntime")

val createJacocoAgentClasspathFile = tasks.register("createJacocoAgentClasspathFile") {
    val jacocoAgentClasspath = jacocoRuntime
    val destinationFile = tasks.test.map { it.the<JacocoTaskExtension>().destinationFile!!.absolutePath }
    val outputFile = temporaryDir.resolve("jacoco-agent-classpath.txt")
    inputs.files(jacocoAgentClasspath)
    outputs.dir(temporaryDir)
    doLast {
        outputFile.writeText("${jacocoAgentClasspath.asPath}\n${destinationFile.get()}")
    }
}

dependencies {
    implementation("org.eclipse.jgit:org.eclipse.jgit:8.0.0.202612020050-r")

    testImplementation("org.eclipse.jgit:org.eclipse.jgit.junit:8.0.0.202612020050-r")
    // provided dependency of jgit.junit (RepositoryTestCase)
    testImplementation("junit:junit:4.13.2")
    // the JUnit version Spock 2.5 is built against
    testImplementation(platform("org.junit:junit-bom:5.14.4"))
    testImplementation("org.spockframework:spock-core:2.5-groovy-4.0") {
        // Groovy comes with the Gradle API
        exclude(group = "org.apache.groovy")
    }
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    // enable Spock to mock classes
    testRuntimeOnly("net.bytebuddy:byte-buddy:1.18.17")
    testRuntimeOnly("org.objenesis:objenesis:3.6")

    jacocoRuntime("org.jacoco:org.jacoco.agent:${jacoco.toolVersion}:runtime")

    testRuntimeOnly(files(createPluginClasspathFile))
    testRuntimeOnly(files(createJacocoAgentClasspathFile))
}

jacoco {
    toolVersion = "0.8.16"
}

tasks.jacocoTestReport {
    reports {
        xml.required = true
    }
}

tasks.test {
    useJUnitPlatform()
    environment("message", "test env")
    environment("emptyMessage", "")
    the<JacocoTaskExtension>().includes = listOf("net.vivin.gradle.versioning.*")
    finalizedBy(tasks.jacocoTestReport)
    val destinationFile = the<JacocoTaskExtension>().destinationFile!!
    doFirst {
        destinationFile.delete()
    }
}

gradlePlugin {
    website = "https://github.com/Vloeck/gradle-semantic-build-versioning"
    vcsUrl = "https://github.com/Vloeck/gradle-semantic-build-versioning"

    plugins {
        create("semanticBuildVersioningPlugin") {
            id = "de.vloeck.gradle-semantic-build-versioning"
            implementationClass = "net.vivin.gradle.versioning.SemanticBuildVersioningPlugin"
            displayName = "Gradle Semantic Build Versioning Plugin"
            description = "This is a Gradle settings-plugin that provides support for semantic versioning of builds. It is quite easy to use and extremely configurable. The plugin allows you to bump the major, minor, patch or pre-release version based on the latest version, which is identified from a git tag. It also allows you to bump pre-release versions based on a scheme that you define. The version can be bumped by using version-component-specific project properties or can be bumped automatically based on the contents of a commit message. If no manual bumping is done via commit message or project property, the plugin will increment the version-component with the lowest precedence; this is usually the patch version, but can be the pre-release version if the latest version is a pre-release one. The plugin does its best to ensure that you do not accidentally violate semver rules while generating your versions; in cases where this might happen the plugin forces you to be explicit about violating these rules. As this is a settings plugin, it is applied to settings.gradle and version calculation is therefore performed right at the start of the build, before any projects are configured. This means that the project version is immediately available (almost as if it were set explicitly - which it effectively is), and will never change during the build (barring some other, external task that attempts to modify the version during the build). While the build is running, tagging or changing the project properties will not influence the version that was calculated at the start of the build."
            tags = listOf("versioning", "semantic-versioning", "git", "build-versioning", "auto-versioning", "version")
        }
    }
}
