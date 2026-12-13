package net.vivin.gradle.versioning

import groovy.lang.Closure
import org.gradle.tooling.BuildException
import java.util.regex.Pattern

class PreRelease {

    var startingVersion: String? = null
    private var patternSuffix: String? = ".*+$"
    var bump: Closure<*>? = null

    fun validate() {
        val startingVersion = startingVersion
        if(startingVersion.isNullOrEmpty()) {
            throw BuildException("A startingVersion must be specified in preRelease", null)
        }

        if(patternSuffix.isNullOrEmpty()) {
            throw BuildException("A valid pattern must be specified in preRelease", null)
        }

        if(bump == null) {
            throw BuildException("Bumping scheme for preRelease versions must be specified", null)
        }

        if(VersionUtils.isValidPreReleasePart(startingVersion)) {
            return
        }

        Pattern.compile("\\.").split(startingVersion).forEach { component ->
            if(!component.matches(Regex("[\\p{Alnum}-]++"))) {
                throw BuildException("Identifiers must comprise only ASCII alphanumerics and hyphen", null)
            }

            if(component.matches(Regex("0\\d++"))) {
                throw BuildException("Numeric identifiers must not include leading zeroes", null)
            }
        }
    }

    /**
     * Kotlin-friendly way to set the bumping scheme, e.g. `bump { "alpha.${it.substringAfter('.').toInt() + 1}" }`.
     * The latest pre-release identifiers are passed in, the next ones are returned.
     */
    fun bump(scheme: (String) -> Any?) {
        bump = object : Closure<Any?>(null) {
            @Suppress("unused") // called reflectively by Closure.call
            fun doCall(latestPreRelease: String) = scheme(latestPreRelease)
        }
    }

    // the configured value is the pre-release suffix pattern, but it is read back as the full version pattern
    fun setPattern(pattern: String?) {
        patternSuffix = pattern
    }

    fun getPattern(): Pattern = Pattern.compile("\\d++\\.\\d++\\.\\d++-$patternSuffix")
}
