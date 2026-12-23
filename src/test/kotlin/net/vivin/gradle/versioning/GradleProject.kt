package net.vivin.gradle.versioning

import org.gradle.testkit.runner.GradleRunner
import java.io.File

class GradleProject(val repo: TestRepository = TestRepository()) : AutoCloseable {
    val directory: File get() = repo.directory
    private val classpath = javaClass.getResource("/plugin-classpath.txt")!!.readText().lineSequence()
        .filter { it.isNotBlank() }.joinToString(", ") { "\"${it.replace('\\', '/')}\"" }

    private var settingsBody = ""
    private var configBody: String? = "startingVersion = \"0.1.0\""

    init {
        settings()
        build("")
        val agent = javaClass.getResource("/jacoco-agent-classpath.txt")!!.readText().lines()
        directory.resolve("gradle.properties").writeText(
            "org.gradle.jvmargs=-javaagent:${agent[0].replace('\\', '/')}=destfile=${agent[1].replace('\\', '/')},includes=net.vivin.gradle.versioning.*\n"
        )
    }

    fun settings(body: String = settingsBody) {
        settingsBody = body
        directory.resolve("settings.gradle.kts").writeText("""
            buildscript { dependencies { classpath(files($classpath)) } }
            apply(plugin = "de.vloeck.gradle-semantic-build-versioning")
            ${configBody?.let { "configure<net.vivin.gradle.versioning.SemanticBuildVersioningExtension> { $it }" } ?: ""}
            $settingsBody
        """.trimIndent())
    }

    fun config(body: String?) {
        configBody = body
        settings()
    }

    fun build(body: String) { directory.resolve("build.gradle.kts").writeText("plugins { id(\"de.vloeck.gradle-semantic-build-versioning\") apply false }\n" + body) }
    fun commit() { repo.add(".").commit("Gradle project") }
    fun run(vararg arguments: String, fail: Boolean = false) = GradleRunner.create()
        .withPluginClasspath().withProjectDir(directory).withArguments(*arguments, "--stacktrace", "--console=plain")
        .let { if(fail) it.buildAndFail() else it.build() }

    override fun close() = repo.close()
}
