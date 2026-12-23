package net.vivin.gradle.versioning

import net.vivin.gradle.versioning.VersionComponent.*
import org.gradle.tooling.BuildException
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.TestFactory

class LatestVersionTest {
    private data class Case(val testNamePart: String, val tagNames: List<String>, val annotated: Boolean, val expectedVersion: String?)

    @TestFactory
    fun cases0() = tests(listOf(
        Case("correct", listOf("0.0.1", "0.0.2", "0.1.0", "0.1.1", "1.0.0", "2.0.0", "3.0.0"), false, "3.0.0"),
        Case("non pre-release version", listOf("0.0.1-alpha", "0.0.1"), false, "0.0.1"),
        Case("numerically higher pre-release version", listOf("0.0.1-2", "0.0.1-3"), false, "0.0.1-3"),
        Case("numerically higher pre-release version even with multiple identifiers", listOf("0.0.1-alpha.2", "0.0.1-alpha.3"), false, "0.0.1-alpha.3"),
        Case("lexically higher pre-release version", listOf("0.0.1-x", "0.0.1-y"), false, "0.0.1-y"),
        Case("lexically higher pre-release version even with multiple identifiers", listOf("0.0.1-alpha.x", "0.0.1-alpha.y"), false, "0.0.1-alpha.y"),
        Case("non numeric pre-release version", listOf("0.0.1-999", "0.0.1-alpha"), false, "0.0.1-alpha"),
        Case("non numeric pre-release version even with multiple identifiers", listOf("0.0.1-alpha.999", "0.0.1-alpha.beta"), false, "0.0.1-alpha.beta"),
        Case("version with largest set of pre-release fields", listOf("0.0.1", "0.0.2", "0.1.0", "0.1.1", "1.0.0", "2.0.0", "3.0.0", "3.0.1-alpha", "3.0.1-alpha.0", "3.0.1-alpha.1", "3.0.1-alpha.beta.gamma", "3.0.1-alpha.beta.gamma.delta"), false, "3.0.1-alpha.beta.gamma.delta"),
        Case("not version with largest set of pre-release fields", listOf("0.0.1", "0.0.2", "0.1.0", "0.1.1", "1.0.0", "2.0.0", "3.0.0", "3.0.1-alpha", "3.0.1-alpha.0", "3.0.1-alpha.1", "3.0.1-alpha.beta.gamma", "3.0.1-alpha.beta.gamma.delta", "3.0.1-beta"), false, "3.0.1-beta"),
        Case("null when there are no tags", listOf(), false, null),
        Case("correct", listOf("0.0.1", "0.0.2", "0.1.0", "0.1.1", "1.0.0", "2.0.0", "3.0.0"), true, "3.0.0"),
        Case("non pre-release version", listOf("0.0.1-alpha", "0.0.1"), true, "0.0.1"),
        Case("numerically higher pre-release version", listOf("0.0.1-2", "0.0.1-3"), true, "0.0.1-3"),
        Case("numerically higher pre-release version even with multiple identifiers", listOf("0.0.1-alpha.2", "0.0.1-alpha.3"), true, "0.0.1-alpha.3"),
        Case("lexically higher pre-release version", listOf("0.0.1-x", "0.0.1-y"), true, "0.0.1-y"),
        Case("lexically higher pre-release version even with multiple identifiers", listOf("0.0.1-alpha.x", "0.0.1-alpha.y"), true, "0.0.1-alpha.y"),
        Case("non numeric pre-release version", listOf("0.0.1-999", "0.0.1-alpha"), true, "0.0.1-alpha"),
        Case("non numeric pre-release version even with multiple identifiers", listOf("0.0.1-alpha.999", "0.0.1-alpha.beta"), true, "0.0.1-alpha.beta"),
        Case("version with largest set of pre-release fields", listOf("0.0.1", "0.0.2", "0.1.0", "0.1.1", "1.0.0", "2.0.0", "3.0.0", "3.0.1-alpha", "3.0.1-alpha.0", "3.0.1-alpha.1", "3.0.1-alpha.beta.gamma", "3.0.1-alpha.beta.gamma.delta"), true, "3.0.1-alpha.beta.gamma.delta"),
        Case("not version with largest set of pre-release fields", listOf("0.0.1", "0.0.2", "0.1.0", "0.1.1", "1.0.0", "2.0.0", "3.0.0", "3.0.1-alpha", "3.0.1-alpha.0", "3.0.1-alpha.1", "3.0.1-alpha.beta.gamma", "3.0.1-alpha.beta.gamma.delta", "3.0.1-beta"), true, "3.0.1-beta"),
        Case("null when there are no tags", listOf(), true, null),
    ))

    private fun tests(cases: List<Case>) = cases.mapIndexed { index, c ->
        dynamicTest("LatestVersion $index: $c") {
            TestRepository().use { repo ->
                c.tagNames.forEach { repo.makeChanges().commitAndTag(it, c.annotated) }
                assertEquals(c.expectedVersion, repo.version().versionUtils.latestVersion)
            }
        }
    }
}
