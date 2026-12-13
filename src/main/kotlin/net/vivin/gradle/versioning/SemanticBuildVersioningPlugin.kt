package net.vivin.gradle.versioning

import groovy.lang.GroovyObject
import groovy.util.ConfigSlurper
import net.vivin.gradle.versioning.tasks.TagTask
import org.codehaus.groovy.runtime.DefaultGroovyMethods
import org.codehaus.groovy.runtime.InvokerHelper
import org.codehaus.groovy.runtime.MethodClosure
import org.codehaus.groovy.runtime.typehandling.DefaultTypeTransformation
import org.gradle.api.Plugin
import org.gradle.api.initialization.Settings
import org.gradle.api.logging.Logging
import org.gradle.tooling.BuildException
import java.util.regex.Pattern

class SemanticBuildVersioningPlugin : Plugin<Settings> {
    private val logger = Logging.getLogger("semantic-build-versioning")

    override fun apply(settings: Settings) {
        // configures the root project from settings.gradle(.kts), as an alternative to its semantic-build-versioning.gradle
        val settingsConfig = settings.extensions.create("semanticBuildVersioning", SemanticBuildVersionConfiguration::class.java)

        settings.gradle.allprojects { project ->
            val configFile = project.file("semantic-build-versioning.gradle")
            val useSettingsConfig = project == project.rootProject && settingsConfig.configured

            if(useSettingsConfig && configFile.isFile) {
                throw BuildException("The root project is configured both by the semanticBuildVersioning block in the settings script and by '$configFile'; use only one of them", null)
            }

            // if no configuration is present, don't apply semantic versioning
            if(!useSettingsConfig && !configFile.isFile) {
                return@allprojects
            }

            val semanticBuildVersion = SemanticBuildVersion(project)

            semanticBuildVersion.snapshot = !project.hasProperty("release")
            semanticBuildVersion.newPreRelease = project.hasProperty("newPreRelease")
            semanticBuildVersion.promoteToRelease = project.hasProperty("promoteToRelease")
            semanticBuildVersion.forceBump = project.hasProperty("forceBump")
            semanticBuildVersion.forceVersion = project.hasProperty("forceVersion")

            if(project.hasProperty("bumpComponent")) {
                // Groovy property lookup, so an unknown component fails with "No such property: ..."
                val component = project.property("bumpComponent").toString().uppercase().replace('-', '_')
                semanticBuildVersion.bump = InvokerHelper.getProperty(VersionComponent::class.java, component) as VersionComponent
            }

            if(project.hasProperty("autobump")) {
                logger.warn("The property \"autobump\" is deprecated and will be ignored")
            }

            semanticBuildVersion.config = if(useSettingsConfig) {
                settingsConfig
            } else {
                // The config file is a Groovy script; its values are coerced onto the configuration bean the Groovy way
                val config = ConfigSlurper().parse(configFile.toURI().toURL())
                DefaultTypeTransformation.castToType(config, SemanticBuildVersionConfiguration::class.java) as SemanticBuildVersionConfiguration
            }
            semanticBuildVersion.config.validate()

            val version = semanticBuildVersion.toString()
            project.version = version

            // Attach properties to this version string instance, so build scripts can use e.g. project.version.snapshot
            val versionMetaClass = DefaultGroovyMethods.getMetaClass(version) as GroovyObject

            // Attach snapshot boolean-property to version - says whether version is snapshot or not
            versionMetaClass.setProperty("snapshot", semanticBuildVersion.snapshot)

            // Attach version components
            val versionComponents = version.split(Regex("[.-]"), 4)
            versionMetaClass.setProperty("major", versionComponents[VersionComponent.MAJOR.index].toInt())
            versionMetaClass.setProperty("minor", versionComponents[VersionComponent.MINOR.index].toInt())
            versionMetaClass.setProperty("patch", versionComponents[VersionComponent.PATCH.index].toInt())

            var preRelease = versionComponents.getOrNull(VersionComponent.PRE_RELEASE.index)

            // If this is a snapshot version, it means that the snapshot suffix will be attached to the pre-release
            // part and so will need to be removed. Otherwise, we can leave it as-is
            if(preRelease != null && semanticBuildVersion.snapshot) {
                preRelease = Pattern.compile("-${semanticBuildVersion.config.snapshotSuffix}$").matcher(preRelease).replaceFirst("")
            }
            versionMetaClass.setProperty("preRelease", preRelease)

            project.extensions.extraProperties.set("hasUncommittedChanges", MethodClosure(semanticBuildVersion.versionUtils, "hasUncommittedChanges"))

            project.tasks.register("tag", TagTask::class.java) {
                it.group = "versioning"
                it.description = "Create a tag for the version"
                it.tagPrefix = semanticBuildVersion.config.tagPrefix
            }

            project.tasks.register("printVersion") {
                it.doLast {
                    logger.quiet(project.version.toString())
                }
            }

            // filtering by name does not create tasks that are only registered
            project.tasks.named { it == "release" }.configureEach {
                it.doLast {
                    logger.lifecycle("Releasing '${project.name}' with version '${project.version}'")
                }
            }
        }
    }
}
