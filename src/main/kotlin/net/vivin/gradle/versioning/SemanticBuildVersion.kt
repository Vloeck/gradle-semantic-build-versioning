package net.vivin.gradle.versioning

import net.vivin.gradle.versioning.VersionComponent.MAJOR
import net.vivin.gradle.versioning.VersionComponent.MINOR
import net.vivin.gradle.versioning.VersionComponent.PATCH
import org.gradle.api.Project
import org.gradle.tooling.BuildException

class SemanticBuildVersion(val project: Project) {

    lateinit var config: SemanticBuildVersionConfiguration

    var bump: VersionComponent? = null

    var forceBump = false

    var forceVersion = false

    var promoteToRelease = false

    var snapshot = true

    var newPreRelease = false

    var versionUtils = VersionUtils(this, project.projectDir)

    var version: String? = null

    private fun setVersionComponentUsingAutobumpConfiguration() {
        val autobump = config.autobump

        // if no autobump pattern is defined, no commit message matching is necessary
        if(!autobump.isEnabled) {
            return
        }

        // Autobump patterns ordered by precedence; any of them can be null
        val patterns = listOf(MAJOR to autobump.majorPattern, MINOR to autobump.minorPattern, PATCH to autobump.patchPattern)
            .mapNotNull { (component, pattern) -> pattern?.let { component to it } }

        // The highest-precedence component that has a pattern; once we autobump it, no more matching is necessary
        val highestAutobumpPatternComponent = patterns.firstOrNull()?.first

        var componentToAutobump: VersionComponent? = null

        // Spock mocks of VersionUtils return null here
        for(message in versionUtils.autobumpMessages.orEmpty()) {
            if(!newPreRelease && autobump.newPreReleasePattern != null) {
                newPreRelease = autobump.newPreReleasePattern!!.matcher(message).find()
            }

            if(!promoteToRelease && autobump.promoteToReleasePattern != null) {
                promoteToRelease = autobump.promoteToReleasePattern!!.matcher(message).find()
            }

            // If manual bump is forced anyway, no commit message matching for bump components is necessary
            if(forceBump && bump != null) {
                continue
            }

            // If autobump is already set to the highest value for which a pattern exists, do not do any more matching.
            if(componentToAutobump == highestAutobumpPatternComponent) {
                continue
            }

            // Checking commit messages against regexes is costly, so only components with a higher precedence than
            // the one we are already autobumping are checked.
            val current = componentToAutobump
            componentToAutobump = patterns.firstOrNull { (component, pattern) ->
                (current == null || component > current) && pattern.matcher(message).find()
            }?.first ?: current
        }

        if(componentToAutobump != null) {
            val manualBump = bump
            if(manualBump == null) {
                // If autobump is set and manual bump not, use autobump
                bump = componentToAutobump
            } else if(manualBump < componentToAutobump) {
                // If autobump and manual bump are set, but manual bump is less than autobump without force bump, throw exception
                throw BuildException("You are trying to manually bump a version component with lower precedence than the one specified by the commit message. If you are sure you want to do this, use \"forceBump\".", null)
            }
            // Manual bump is at least autobump, use manual bump
        }
    }

    override fun toString(): String {
        if(version.isNullOrEmpty()) {
            setVersionComponentUsingAutobumpConfiguration()
            version = versionUtils.determineVersion()
            versionUtils.cleanup()
        }

        return version!!
    }
}
