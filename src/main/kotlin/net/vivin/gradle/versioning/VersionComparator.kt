package net.vivin.gradle.versioning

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

        val aPreReleaseComponents = preReleasePart(a).split('.')
        val bPreReleaseComponents = preReleasePart(b).split('.')

        val i = aPreReleaseComponents.indices
            .firstOrNull { it < bPreReleaseComponents.size && aPreReleaseComponents[it] != bPreReleaseComponents[it] }
            ?: return aPreReleaseComponents.size - bPreReleaseComponents.size

        val aNonMatchingComponent = aPreReleaseComponents[i]
        val bNonMatchingComponent = bPreReleaseComponents[i]

        val aNumericComponent = NUMERIC_COMPONENT_PATTERN.matches(aNonMatchingComponent)
        val bNumericComponent = NUMERIC_COMPONENT_PATTERN.matches(bNonMatchingComponent)

        return when {
            aNumericComponent && bNumericComponent -> aNonMatchingComponent.toInt() - bNonMatchingComponent.toInt()
            !aNumericComponent && !bNumericComponent -> 2 * aNonMatchingComponent.compareTo(bNonMatchingComponent)
            // numeric identifiers have lower precedence than alphanumeric ones
            else -> if(aNumericComponent) -1 else 1
        }
    }

    private fun versionComponents(version: String): List<String> =
        VERSION_AT_START_PATTERN.find(version)!!.value.split('.')

    private fun preReleasePart(version: String): String =
        PRE_RELEASE_PART_PATTERN.find(version)!!.groups["preReleasePart"]!!.value

    companion object {
        private val VERSION_AT_START_PATTERN = Regex("(\\d++\\.\\d++\\.\\d++)")
        private val PRE_RELEASE_PART_PATTERN = Regex("^\\d+\\.\\d+\\.\\d+-(?<preReleasePart>[^+]*)")
        private val NUMERIC_COMPONENT_PATTERN = Regex("\\d++")
    }
}
