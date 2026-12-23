package net.vivin.gradle.versioning

import org.gradle.tooling.BuildException

class PreRelease {

    var startingVersion: String? = null
    var pattern: Regex? = Regex(".*+$")
    var bump: ((String) -> String?)? = null

    fun validate() {
        val startingVersion = startingVersion
        if(startingVersion.isNullOrEmpty()) {
            throw BuildException("A startingVersion must be specified in preRelease", null)
        }

        if(pattern?.pattern.isNullOrEmpty()) {
            throw BuildException("A valid pattern must be specified in preRelease", null)
        }

        if(bump == null) {
            throw BuildException("Bumping scheme for preRelease versions must be specified", null)
        }

        if(VersionUtils.isValidPreReleasePart(startingVersion)) {
            return
        }

        startingVersion.split('.').forEach { component ->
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
    fun bump(scheme: (String) -> String?) {
        bump = scheme
    }

    fun toRegex(): Regex {
        val pattern = pattern!!
        val suffix = if(RegexOption.LITERAL in pattern.options) Regex.escape(pattern.pattern) else pattern.pattern
        return Regex("\\d++\\.\\d++\\.\\d++-$suffix", pattern.options - RegexOption.LITERAL)
    }
}
