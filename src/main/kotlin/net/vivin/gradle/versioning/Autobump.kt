package net.vivin.gradle.versioning

import java.util.regex.Pattern

class Autobump {
    var majorPattern: Pattern? = Pattern.compile("\\[major\\]")
    var minorPattern: Pattern? = Pattern.compile("\\[minor\\]")
    var patchPattern: Pattern? = Pattern.compile("\\[patch\\]")
    var newPreReleasePattern: Pattern? = Pattern.compile("\\[new-pre-release\\]")
    var promoteToReleasePattern: Pattern? = Pattern.compile("\\[promote\\]")

    val isEnabled: Boolean
        get() = listOf(majorPattern, minorPattern, patchPattern, newPreReleasePattern, promoteToReleasePattern).any { it != null }
}
