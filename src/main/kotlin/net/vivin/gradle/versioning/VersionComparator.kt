package net.vivin.gradle.versioning

import java.util.regex.Pattern

class VersionComparator : Comparator<String> {

    override fun compare(a: String, b: String): Int {
        val aVersionComponents = versionComponents(a)
        val bVersionComponents = versionComponents(b)

        // ponytail: NONE is the only component without a numeric index, so the first differing numeric component decides
        for(component in listOf(VersionComponent.MAJOR, VersionComponent.MINOR, VersionComponent.PATCH)) {
            val aComponent = aVersionComponents[component.index]
            val bComponent = bVersionComponents[component.index]
            if(aComponent != bComponent) {
                return aComponent.toInt() - bComponent.toInt()
            }
        }

        val aPreRelease = a.contains("-")
        val bPreRelease = b.contains("-")
        if(aPreRelease != bPreRelease) {
            // a release has higher precedence than a pre-release of the same version
            return if(aPreRelease) -1 else 1
        }
        if(!aPreRelease) {
            return 0
        }

        val aPreReleaseComponents = DOT.split(preReleasePart(a))
        val bPreReleaseComponents = DOT.split(preReleasePart(b))

        val i = aPreReleaseComponents.indices
            .firstOrNull { it < bPreReleaseComponents.size && aPreReleaseComponents[it] != bPreReleaseComponents[it] }
            ?: return aPreReleaseComponents.size - bPreReleaseComponents.size

        val aNonMatchingComponent = aPreReleaseComponents[i]
        val bNonMatchingComponent = bPreReleaseComponents[i]

        val aNumericComponent = NUMERIC_COMPONENT_PATTERN.matcher(aNonMatchingComponent).matches()
        val bNumericComponent = NUMERIC_COMPONENT_PATTERN.matcher(bNonMatchingComponent).matches()

        return when {
            aNumericComponent && bNumericComponent -> aNonMatchingComponent.toInt() - bNonMatchingComponent.toInt()
            !aNumericComponent && !bNumericComponent -> 2 * aNonMatchingComponent.compareTo(bNonMatchingComponent)
            // numeric identifiers have lower precedence than alphanumeric ones
            else -> if(aNumericComponent) -1 else 1
        }
    }

    private fun versionComponents(version: String): Array<String> {
        val matcher = VERSION_AT_START_PATTERN.matcher(version)
        matcher.find()
        return DOT.split(matcher.group())
    }

    private fun preReleasePart(version: String): String {
        val matcher = PRE_RELEASE_PART_PATTERN.matcher(version)
        matcher.find()
        return matcher.group("preReleasePart")
    }

    companion object {
        private val VERSION_AT_START_PATTERN = Pattern.compile("(\\d++\\.\\d++\\.\\d++)")
        private val PRE_RELEASE_PART_PATTERN = Pattern.compile("(?<=^\\d+\\.\\d+\\.\\d+)-(?<preReleasePart>.*)$")
        private val NUMERIC_COMPONENT_PATTERN = Pattern.compile("\\d++")
        private val DOT = Pattern.compile("\\.")
    }
}
