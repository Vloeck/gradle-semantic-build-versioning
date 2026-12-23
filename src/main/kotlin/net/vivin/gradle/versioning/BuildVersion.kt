package net.vivin.gradle.versioning

class BuildVersion internal constructor(
    private val value: String,
    val snapshot: Boolean,
    snapshotSuffix: String
) {
    private val components = (if(snapshot) value.removeSuffix("-$snapshotSuffix") else value).split(Regex("[.-]"), 4)

    val major = components[VersionComponent.MAJOR.index].toInt()
    val minor = components[VersionComponent.MINOR.index].toInt()
    val patch = components[VersionComponent.PATCH.index].toInt()
    val preRelease: String? = components.getOrNull(VersionComponent.PRE_RELEASE.index)

    override fun toString(): String = value
}
