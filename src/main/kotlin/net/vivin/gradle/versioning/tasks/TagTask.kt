package net.vivin.gradle.versioning.tasks

import groovy.lang.Closure
import org.codehaus.groovy.runtime.InvokerHelper
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.storage.file.FileRepositoryBuilder
import org.gradle.api.DefaultTask
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.UntrackedTask
import org.gradle.api.tasks.options.Option
import org.gradle.tooling.BuildException
import java.util.concurrent.Callable

/**
 * Created on 6/23/16 at 10:26 AM
 * @author vivin
 */
@UntrackedTask(because = "Creates a tag in the Git repository")
open class TagTask : DefaultTask() {
    @get:Internal
    var message: Callable<*>? = Callable { "" }

    @get:Internal
    var tagPrefix: Any? = null

    @get:Internal
    @set:Option(option = "push", description = "Automatically push the created tag")
    var push = false

    // Task.project must not be used at execution time, so everything needed from the project is captured here
    private val projectDir = project.projectDir
    private val extraProperties = project.extensions.extraProperties
    private val projectVersion = project.let { p -> p.provider { p.version } }
    private val providers = project.providers

    @TaskAction
    fun tag() {
        // both are attached by the plugin: hasUncommittedChanges as extra property, snapshot to the version's meta class
        val version = projectVersion.get()
        if((extraProperties.get("hasUncommittedChanges") as Closure<*>).call() as Boolean) {
            throw BuildException("Cannot create a tag when there are uncommitted changes", null)
        } else if(InvokerHelper.getProperty(version, "snapshot") as Boolean) {
            throw BuildException("Cannot create a tag for a snapshot version", null)
        }

        val repository = FileRepositoryBuilder()
            .setWorkTree(projectDir)
            .findGitDir(projectDir)
            .build()

        val tag = "$tagPrefix$version"

        val git = Git(repository)

        val tagMessage = message?.call()?.toString()?.trim()

        val tagRef = git.tag()
            .setAnnotated(tagMessage != null)
            .setMessage(tagMessage)
            .setName(tag)
            .call()

        if(push) {
            git.push().add(tagRef).call()
        }
    }

    fun message(messageProvider: Callable<*>?) {
        message = messageProvider
    }

    fun fromEnvironmentVariable(variableName: String) = Callable<String?> { System.getenv(variableName) }

    fun fromMandatoryEnvironmentVariable(variableName: String) = Callable {
        fromEnvironmentVariable(variableName).call()
            ?: throw BuildException("Mandatory environment variable '$variableName' was not found", null)
    }

    fun fromSystemProperty(propertyName: String) = Callable<String?> { System.getProperty(propertyName) }

    fun fromMandatorySystemProperty(propertyName: String) = Callable {
        fromSystemProperty(propertyName).call()
            ?: throw BuildException("Mandatory system property '$propertyName' was not found", null)
    }

    // Gradle properties, i.e. set with -P or in gradle.properties
    fun fromProjectProperty(propertyName: String) = Callable<Any?> { providers.gradleProperty(propertyName).orNull }

    fun fromMandatoryProjectProperty(propertyName: String) = Callable {
        fromProjectProperty(propertyName).call()
            ?: throw BuildException("Mandatory project property '$propertyName' was not found", null)
    }
}
