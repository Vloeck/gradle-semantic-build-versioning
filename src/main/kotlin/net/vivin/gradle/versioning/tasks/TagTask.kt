package net.vivin.gradle.versioning.tasks

import groovy.lang.Closure
import org.codehaus.groovy.runtime.InvokerHelper
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.storage.file.FileRepositoryBuilder
import org.gradle.api.DefaultTask
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.options.Option
import org.gradle.tooling.BuildException
import java.util.concurrent.Callable

/**
 * Created on 6/23/16 at 10:26 AM
 * @author vivin
 */
open class TagTask : DefaultTask() {
    @get:Internal
    var message: Callable<*>? = Callable { "" }

    @get:Internal
    var tagPrefix: Any? = null

    @get:Internal
    @set:Option(option = "push", description = "Automatically push the created tag")
    var push = false

    @TaskAction
    fun tag() {
        // both are attached by the plugin: hasUncommittedChanges as extra property, snapshot to the version's meta class
        if((project.extensions.extraProperties.get("hasUncommittedChanges") as Closure<*>).call() as Boolean) {
            throw BuildException("Cannot create a tag when there are uncommitted changes", null)
        } else if(InvokerHelper.getProperty(project.version, "snapshot") as Boolean) {
            throw BuildException("Cannot create a tag for a snapshot version", null)
        }

        val repository = FileRepositoryBuilder()
            .setWorkTree(project.projectDir)
            .findGitDir(project.projectDir)
            .build()

        val tag = "$tagPrefix${project.version}"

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

    fun fromProjectProperty(propertyName: String) = Callable<Any?> { if(project.hasProperty(propertyName)) project.property(propertyName) else null }

    fun fromMandatoryProjectProperty(propertyName: String) = Callable {
        fromProjectProperty(propertyName).call()
            ?: throw BuildException("Mandatory project property '$propertyName' was not found", null)
    }
}
