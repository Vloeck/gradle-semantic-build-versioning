package net.vivin.gradle.versioning

import org.gradle.tooling.BuildException

class VersionsMatching {
    var major = -1
    var minor = -1
    var patch = -1

    fun validate() {
        if(major < 0 && minor < 0 && patch < 0) {
            throw BuildException("Matching versions must be specified", null)
        }

        if((major < 0 && minor >= 0) || (minor < 0 && patch >= 0)) {
            throw BuildException("When specifying a matching versioning-component, all preceding components (if any) must also be specified", null)
        }
    }

    fun toRegex(): Regex {
        validate()

        var pattern = "(?<!\\d)$major\\."

        if(minor >= 0) {
            pattern += "$minor\\."

            if(patch >= 0) {
                pattern += "$patch(?:$|-)"
            }
        } else {
            pattern += "\\d+\\."
        }

        return Regex(pattern)
    }
}
