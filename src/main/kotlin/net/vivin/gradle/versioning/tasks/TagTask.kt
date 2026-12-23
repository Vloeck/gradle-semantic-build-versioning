package net.vivin.gradle.versioning.tasks

import net.vivin.gradle.versioning.BuildVersion
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.storage.file.FileRepositoryBuilder
import org.gradle.api.DefaultTask
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.UntrackedTask
import org.gradle.api.tasks.options.Option
import org.gradle.tooling.BuildException

/**
 * Created on 6/23/16 at 10:26 AM
 * @author vivin
 */
@UntrackedTask(because = "Creates a tag in the Git repository")
open class TagTask : DefaultTask() {
    @get:Internal
    var message: (() -> String?)? = { "" }

    @get:Internal
    lateinit var hasUncommittedChanges: () -> Boolean

    @get:Internal
    var tagPrefix: String = ""

    @get:Internal
    @set:Option(option = "push", description = "Automatically push the created tag")
    var push = false

    // Task.project must not be used at execution time, so everything needed from the project is captured here
    private val projectDir = project.projectDir
    private val projectVersion = project.let { p -> p.provider { p.version } }
    private val providers = project.providers

    @TaskAction
    fun tag() {
        // Both values are supplied by the settings plugin.
        val version = projectVersion.get() as BuildVersion
        if(hasUncommittedChanges()) {
            throw BuildException("Cannot create a tag when there are uncommitted changes", null)
        } else if(version.snapshot) {
            throw BuildException("Cannot create a tag for a snapshot version", null)
        }

        val repository = FileRepositoryBuilder()
            .setWorkTree(projectDir)
            .findGitDir(projectDir)
            .build()

        val tag = "$tagPrefix$version"

        val git = Git(repository)

        val tagMessage = message?.invoke()?.trim()

        val tagRef = git.tag()
            .setAnnotated(tagMessage != null)
            .setMessage(tagMessage)
            .setName(tag)
            .call()

        if(push) {
            git.push().add(tagRef).call()
        }
    }

    fun message(messageProvider: (() -> String?)?) {
        message = messageProvider
    }

    fun fromEnvironmentVariable(variableName: String): () -> String? = { System.getenv(variableName) }

    fun fromMandatoryEnvironmentVariable(variableName: String): () -> String = {
        fromEnvironmentVariable(variableName).invoke()
            ?: throw BuildException("Mandatory environment variable '$variableName' was not found", null)
    }

    fun fromSystemProperty(propertyName: String): () -> String? = { System.getProperty(propertyName) }

    fun fromMandatorySystemProperty(propertyName: String): () -> String = {
        fromSystemProperty(propertyName).invoke()
            ?: throw BuildException("Mandatory system property '$propertyName' was not found", null)
    }

    // Gradle properties, i.e. set with -P or in gradle.properties
    fun fromProjectProperty(propertyName: String): () -> String? = { providers.gradleProperty(propertyName).orNull }

    fun fromMandatoryProjectProperty(propertyName: String): () -> String = {
        fromProjectProperty(propertyName).invoke()
            ?: throw BuildException("Mandatory project property '$propertyName' was not found", null)
    }
}
