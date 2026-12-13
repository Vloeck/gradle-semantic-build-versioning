package net.vivin.gradle.versioning

enum class VersionComponent(val index: Int) {
    NONE(-1), PRE_RELEASE(3), PATCH(2), MINOR(1), MAJOR(0)
}
