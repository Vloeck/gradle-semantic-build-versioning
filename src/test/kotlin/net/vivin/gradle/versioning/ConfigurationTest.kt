package net.vivin.gradle.versioning

import org.gradle.tooling.BuildException
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory

fun preRelease(start: String = "alpha.0", pattern: Regex = Regex(".*+$")) = PreRelease().apply {
    startingVersion = start
    this.pattern = pattern
    bump { "${it.substringBeforeLast('.')}.${it.substringAfterLast('.').toInt() + 1}" }
}

class ConfigurationTest {
    @TestFactory
    fun invalidStartingVersions() = listOf("bad", "0.0.1-pre.0").map { start -> dynamicTest(start) {
        val config = SemanticBuildVersionConfiguration().apply { startingVersion = start }
        assertEquals("Starting version must be a valid semantic version without identifiers",
            assertThrows(BuildException::class.java) { config.validate() }.message)
    } }

    @TestFactory
    fun invalidMatching() = listOf(
        Triple(-1, -1, 2), Triple(-1, 2, -1), Triple(-1, 2, 2), Triple(2, -1, 2), Triple(-1, -1, -1)
    ).map { (major, minor, patch) -> dynamicTest("$major.$minor.$patch") {
        val config = VersionsMatching().apply { this.major = major; this.minor = minor; this.patch = patch }
        val message = if(major == -1 && minor == -1 && patch == -1) "Matching versions must be specified"
        else "When specifying a matching versioning-component, all preceding components (if any) must also be specified"
        assertEquals(message, assertThrows(BuildException::class.java) { config.validate() }.message)
    } }

    @TestFactory
    fun matchingPatterns() = listOf(
        Triple(Triple(1, -1, -1), "(?<!\\d)1\\.\\d+\\.", "1.2.3"),
        Triple(Triple(1, 2, -1), "(?<!\\d)1\\.2\\.", "1.2.3"),
        Triple(Triple(1, 2, 3), "(?<!\\d)1\\.2\\.3(?:$|-)", "1.2.3")
    ).map { (parts, pattern, version) -> dynamicTest(pattern) {
        val config = VersionsMatching().apply { major = parts.first; minor = parts.second; patch = parts.third }
        assertEquals(pattern, config.toRegex().pattern)
        assertTrue(config.toRegex().containsMatchIn(version))
    } }

    @TestFactory
    fun invalidPreReleases() = listOf(
        PreRelease() to "A startingVersion must be specified in preRelease",
        PreRelease().apply { startingVersion = "alpha.0"; pattern = null } to "A valid pattern must be specified in preRelease",
        PreRelease().apply { startingVersion = "alpha.0" } to "Bumping scheme for preRelease versions must be specified",
        preRelease("!bad!") to "Identifiers must comprise only ASCII alphanumerics and hyphen",
        preRelease("alpha.012") to "Numeric identifiers must not include leading zeroes"
    ).map { (config, message) -> dynamicTest(message) {
        assertEquals(message, assertThrows(BuildException::class.java) { config.validate() }.message)
    } }

    @Test
    fun validPreRelease() {
        val config = preRelease(pattern = Regex("alpha.*"))
        config.validate()
        assertEquals("\\d++\\.\\d++\\.\\d++-alpha.*", config.toRegex().pattern)
        assertEquals("alpha.1", config.bump!!("alpha.0"))
    }

    @Test
    fun regexOptionsArePreserved() {
        val config = preRelease(pattern = Regex("alpha.*", RegexOption.IGNORE_CASE))
        assertTrue(config.toRegex().containsMatchIn("1.2.3-ALPHA.0"))
        config.pattern = Regex("alpha.0", RegexOption.LITERAL)
        assertTrue(config.toRegex().containsMatchIn("1.2.3-alpha.0"))
        assertFalse(config.toRegex().containsMatchIn("1.2.3-alphaX0"))
    }

    @Test
    fun settingsConfigurationTracksNestedDsl() {
        val config = SemanticBuildVersionConfiguration()
        assertFalse(config.configured)
        config.autobump { it.majorPattern = null }
        assertTrue(config.configured)
        config.preRelease { it.startingVersion = "alpha.0"; it.bump { latest -> latest } }
        config.matching { it.major = 1 }
        config.validate()
    }

    @TestFactory
    fun invalidSubprojectPaths() = listOf(":", "sub", "").map { path -> dynamicTest("invalid path '$path'") {
        assertThrows(IllegalArgumentException::class.java) { SemanticBuildVersioningExtension().project(path) {} }
    } }
}
