package net.vivin.gradle.versioning

import net.vivin.gradle.versioning.tasks.TagTask
import org.gradle.api.Plugin
import org.gradle.api.initialization.Settings
import org.gradle.api.logging.Logging
import org.gradle.tooling.BuildException

class SemanticBuildVersioningPlugin : Plugin<Settings> {
    private val logger = Logging.getLogger("semantic-build-versioning")

    override fun apply(settings: Settings) {
        // Versioning is configured before any project build scripts are evaluated.
        val settingsConfig = settings.extensions.create("semanticBuildVersioning", SemanticBuildVersioningExtension::class.java)

        settings.gradle.settingsEvaluated {
            settingsConfig.projectConfigurations.keys.forEach { path ->
                requireNotNull(settings.findProject(path)) { "Unknown versioned project '$path'" }
            }
        }

        settings.gradle.allprojects { project ->
            val legacyConfigFile = project.file("semantic-build-versioning.gradle")
            val kotlinConfigFile = project.file("semantic-build-versioning.gradle.kts")
            if(legacyConfigFile.isFile || kotlinConfigFile.isFile) {
                throw BuildException("Move semantic-build-versioning configuration to the semanticBuildVersioning block in settings.gradle.kts; use project(\":sub\") for subprojects", null)
            }
            val config = if(project == project.rootProject) settingsConfig.takeIf { it.configured }
                else settingsConfig.projectConfigurations[project.path]
            if(config == null) {
                return@allprojects
            }

            val semanticBuildVersion = SemanticBuildVersion(project)

            semanticBuildVersion.snapshot = !project.hasProperty("release")
            semanticBuildVersion.newPreRelease = project.hasProperty("newPreRelease")
            semanticBuildVersion.promoteToRelease = project.hasProperty("promoteToRelease")
            semanticBuildVersion.forceBump = project.hasProperty("forceBump")
            semanticBuildVersion.forceVersion = project.hasProperty("forceVersion")

            if(project.hasProperty("bumpComponent")) {
                val component = project.property("bumpComponent").toString().uppercase().replace('-', '_')
                semanticBuildVersion.bump = try {
                    VersionComponent.valueOf(component)
                } catch(e: IllegalArgumentException) {
                    throw BuildException("Unknown bump component '$component'; expected major, minor, patch, pre-release, or none", e)
                }
            }

            if(project.hasProperty("autobump")) {
                logger.warn("The property \"autobump\" is deprecated and will be ignored")
            }

            semanticBuildVersion.config = config
            semanticBuildVersion.config.validate()

            project.version = BuildVersion(
                semanticBuildVersion.toString(),
                semanticBuildVersion.snapshot,
                semanticBuildVersion.config.snapshotSuffix
            )

            project.extensions.extraProperties.set("hasUncommittedChanges", semanticBuildVersion.versionUtils::hasUncommittedChanges)

            project.tasks.register("tag", TagTask::class.java) {
                it.group = "versioning"
                it.description = "Create a tag for the version"
                it.tagPrefix = semanticBuildVersion.config.tagPrefix
                it.hasUncommittedChanges = semanticBuildVersion.versionUtils::hasUncommittedChanges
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
