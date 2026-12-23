package net.vivin.gradle.versioning

class Autobump {
    var majorPattern: Regex? = Regex("\\[major]")
    var minorPattern: Regex? = Regex("\\[minor]")
    var patchPattern: Regex? = Regex("\\[patch]")
    var newPreReleasePattern: Regex? = Regex("\\[new-pre-release]")
    var promoteToReleasePattern: Regex? = Regex("\\[promote]")

    val isEnabled: Boolean
        get() = listOf(majorPattern, minorPattern, patchPattern, newPreReleasePattern, promoteToReleasePattern).any { it != null }
}
