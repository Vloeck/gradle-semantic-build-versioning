package net.vivin.gradle.versioning

import net.vivin.gradle.versioning.VersionComponent.*
import org.gradle.tooling.BuildException
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.TestFactory

class AutobumpTest {
    private data class Case(val tagPattern: Regex?, val tagPrefix: String?, val matching: VersionsMatching?, val tagNames: List<String>, val autobumpTag: String, val annotated: Boolean, val expectedVersion: String)

    @TestFactory
    fun cases0() = tests(listOf(
        Case(null, null, null, listOf(), "patch", false, "0.1.0"),
        Case(null, null, null, listOf("0.0.1"), "patch", false, "0.0.2"),
        Case(null, null, null, listOf("0.1.3"), "minor", false, "0.2.0"),
        Case(null, null, null, listOf("0.2.3"), "major", false, "1.0.0"),
        Case(Regex("^bar-"), "bar-", null, listOf("foo-0.1.1", "foo-0.1.2", "bar-0.0.1", "bar-0.0.2"), "patch", false, "0.0.3"),
        Case(Regex("^bar-"), "bar-", null, listOf("foo-0.2.1", "foo-0.2.2", "bar-0.1.1", "bar-0.1.2"), "minor", false, "0.2.0"),
        Case(Regex("^bar-"), "bar-", null, listOf("foo-0.1.1", "foo-0.1.2", "bar-0.0.1", "bar-0.0.2"), "major", false, "1.0.0"),
        Case(null, null, VersionsMatching().apply { major = 0 }, listOf("1.1.1", "1.1.2", "0.0.1", "0.0.2"), "patch", false, "0.0.3"),
        Case(null, null, VersionsMatching().apply { major = 1 }, listOf("1.1.1", "1.1.2", "0.0.1", "0.0.2"), "patch", false, "1.1.3"),
        Case(null, null, VersionsMatching().apply { major = 0 }, listOf("1.1.1", "1.1.2", "2.1.1", "2.1.2"), "patch", false, "0.1.0"),
        Case(null, null, VersionsMatching().apply { major = 0; minor = 1 }, listOf("1.2.1", "1.2.2", "1.1.1", "1.1.2"), "minor", false, "0.1.0"),
        Case(null, null, VersionsMatching().apply { major = 1; minor = 1 }, listOf("1.2.1", "1.2.2", "1.1.1", "1.1.2"), "patch", false, "1.1.3"),
        Case(null, null, VersionsMatching().apply { major = 1; minor = 2 }, listOf("1.2.1", "1.2.2", "1.1.1", "1.1.2"), "patch", false, "1.2.3"),
        Case(null, null, VersionsMatching().apply { major = 1 }, listOf("0.1.1", "0.1.2", "0.0.1", "0.0.2"), "major", false, "1.0.0"),
        Case(Regex("^foo-"), "foo-", VersionsMatching().apply { major = 0 }, listOf("foo-1.1.1", "foo-1.1.2", "foo-0.0.1", "bar-0.0.1", "bar-0.0.2"), "patch", false, "0.0.2"),
        Case(Regex("^foo-"), "foo-", VersionsMatching().apply { major = 1 }, listOf("foo-1.1.1", "foo-1.1.2", "foo-0.0.1", "bar-0.0.1", "bar-0.0.2"), "patch", false, "1.1.3"),
        Case(Regex("^foo-"), "foo-", VersionsMatching().apply { major = 1; minor = 2 }, listOf("foo-1.2.1", "bar-1.2.2", "bar-1.1.1", "bar-1.1.2"), "patch", false, "1.2.2"),
        Case(Regex("^bar-"), "bar-", VersionsMatching().apply { major = 1 }, listOf("foo-0.1.1", "bar-0.1.2", "bar-0.0.1", "bar-0.0.2"), "major", false, "1.0.0"),
        Case(null, null, null, listOf(), "patch", true, "0.1.0"),
        Case(null, null, null, listOf("0.0.1"), "patch", true, "0.0.2"),
        Case(null, null, null, listOf("0.1.3"), "minor", true, "0.2.0"),
        Case(null, null, null, listOf("0.2.3"), "major", true, "1.0.0"),
        Case(Regex("^bar-"), "bar-", null, listOf("foo-0.1.1", "foo-0.1.2", "bar-0.0.1", "bar-0.0.2"), "patch", true, "0.0.3"),
        Case(Regex("^bar-"), "bar-", null, listOf("foo-0.2.1", "foo-0.2.2", "bar-0.1.1", "bar-0.1.2"), "minor", true, "0.2.0"),
        Case(Regex("^bar-"), "bar-", null, listOf("foo-0.1.1", "foo-0.1.2", "bar-0.0.1", "bar-0.0.2"), "major", true, "1.0.0"),
        Case(null, null, VersionsMatching().apply { major = 0 }, listOf("1.1.1", "1.1.2", "0.0.1", "0.0.2"), "patch", true, "0.0.3"),
        Case(null, null, VersionsMatching().apply { major = 1 }, listOf("1.1.1", "1.1.2", "0.0.1", "0.0.2"), "patch", true, "1.1.3"),
        Case(null, null, VersionsMatching().apply { major = 0 }, listOf("1.1.1", "1.1.2", "2.1.1", "2.1.2"), "patch", true, "0.1.0"),
        Case(null, null, VersionsMatching().apply { major = 0; minor = 1 }, listOf("1.2.1", "1.2.2", "1.1.1", "1.1.2"), "minor", true, "0.1.0"),
        Case(null, null, VersionsMatching().apply { major = 1; minor = 1 }, listOf("1.2.1", "1.2.2", "1.1.1", "1.1.2"), "patch", true, "1.1.3"),
        Case(null, null, VersionsMatching().apply { major = 1; minor = 2 }, listOf("1.2.1", "1.2.2", "1.1.1", "1.1.2"), "patch", true, "1.2.3"),
        Case(null, null, VersionsMatching().apply { major = 1 }, listOf("0.1.1", "0.1.2", "0.0.1", "0.0.2"), "major", true, "1.0.0"),
        Case(Regex("^foo-"), "foo-", VersionsMatching().apply { major = 0 }, listOf("foo-1.1.1", "foo-1.1.2", "foo-0.0.1", "bar-0.0.1", "bar-0.0.2"), "patch", true, "0.0.2"),
        Case(Regex("^foo-"), "foo-", VersionsMatching().apply { major = 1 }, listOf("foo-1.1.1", "foo-1.1.2", "foo-0.0.1", "bar-0.0.1", "bar-0.0.2"), "patch", true, "1.1.3"),
        Case(Regex("^foo-"), "foo-", VersionsMatching().apply { major = 1; minor = 2 }, listOf("foo-1.2.1", "bar-1.2.2", "bar-1.1.1", "bar-1.1.2"), "patch", true, "1.2.2"),
        Case(Regex("^bar-"), "bar-", VersionsMatching().apply { major = 1 }, listOf("foo-0.1.1", "bar-0.1.2", "bar-0.0.1", "bar-0.0.2"), "major", true, "1.0.0"),
    ))

    private fun tests(cases: List<Case>) = cases.mapIndexed { index, c ->
        dynamicTest("Autobump $index: $c") {
            TestRepository().use { repo ->
                c.tagNames.forEach { repo.makeChanges().commitAndTag(it, c.annotated) }
                repo.makeChanges().commit("This is a message\n[${c.autobumpTag}]")
                val version = repo.version(false)
                c.tagPattern?.let { version.config.tagPattern = it; version.config.tagPrefix = c.tagPrefix!! }
                version.config.matching = c.matching
                assertEquals(c.expectedVersion, version.toString())
            }
        }
    }
}
