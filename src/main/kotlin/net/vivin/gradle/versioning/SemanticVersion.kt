package net.vivin.gradle.versioning

class SemanticVersion(var major: Int, var minor: Int, var patch: Int) {

    fun bumpMajor(): SemanticVersion {
        major++
        minor = 0
        patch = 0

        return this
    }

    fun bumpMinor(): SemanticVersion {
        minor++
        patch = 0

        return this
    }

    fun bumpPatch(): SemanticVersion {
        patch++

        return this
    }

    override fun toString() = "$major.$minor.$patch"
}
