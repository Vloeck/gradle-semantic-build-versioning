package net.vivin.gradle.versioning

import org.gradle.api.Action
import org.gradle.tooling.BuildException
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

// Open so Gradle can decorate the settings extension.
open class SemanticBuildVersionConfiguration {

    /**
     * Whether any option was read or written. As the `semanticBuildVersioning` settings extension this marks that the
     * settings script uses it, which opts the root project into versioning.
     */
    internal var configured = false

    var startingVersion by tracked("0.1.0")
    var tagPrefix by tracked("")
    var snapshotSuffix by tracked("SNAPSHOT")

    var tagPattern by tracked(Regex("\\d++\\.\\d++\\.\\d++"))

    var matching by tracked<VersionsMatching?>(null)
    var preRelease by tracked<PreRelease?>(null)
    var autobump by tracked(Autobump())

    fun matching(action: Action<VersionsMatching>) {
        action.execute(matching ?: VersionsMatching().also { matching = it })
    }

    fun preRelease(action: Action<PreRelease>) {
        action.execute(preRelease ?: PreRelease().also { preRelease = it })
    }

    fun autobump(action: Action<Autobump>) {
        action.execute(autobump)
    }

    fun validate() {
        if(!startingVersion.matches(Regex("\\d++\\.\\d++\\.\\d++"))) {
            throw BuildException("Starting version must be a valid semantic version without identifiers", null)
        }

        tagPrefix = tagPrefix.trim()
        matching?.validate()
        preRelease?.validate()
    }

    private fun <T> tracked(initial: T) = object : ReadWriteProperty<Any?, T> {
        private var value = initial

        override fun getValue(thisRef: Any?, property: KProperty<*>): T {
            configured = true
            return value
        }

        override fun setValue(thisRef: Any?, property: KProperty<*>, value: T) {
            configured = true
            this.value = value
        }
    }
}
