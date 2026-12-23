package net.vivin.gradle.versioning

import net.vivin.gradle.versioning.VersionComponent.*
import org.gradle.tooling.BuildException
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.TestFactory

class StartingVersionTest {
    private data class Case(val startingVersion: String, val bump: VersionComponent?, val expectedVersion: String)

    @TestFactory
    fun cases0() = tests(listOf(
        Case("0.0.0", null, "0.0.1"),
        Case("0.0.0", PATCH, "0.0.1"),
        Case("0.0.0", MINOR, "0.1.0"),
        Case("0.0.0", MAJOR, "1.0.0"),
        Case("0.0.1", null, "0.0.1"),
        Case("0.0.1", PATCH, "0.0.1"),
        Case("0.0.1", MINOR, "0.1.0"),
        Case("0.0.1", MAJOR, "1.0.0"),
        Case("0.1.0", null, "0.1.0"),
        Case("0.1.0", PATCH, "0.1.0"),
        Case("0.1.0", MINOR, "0.1.0"),
        Case("0.1.0", MAJOR, "1.0.0"),
        Case("0.1.1", null, "0.1.1"),
        Case("0.1.1", PATCH, "0.1.1"),
        Case("0.1.1", MINOR, "0.2.0"),
        Case("0.1.1", MAJOR, "1.0.0"),
        Case("1.0.0", null, "1.0.0"),
        Case("1.0.0", PATCH, "1.0.0"),
        Case("1.0.0", MINOR, "1.0.0"),
        Case("1.0.0", MAJOR, "1.0.0"),
        Case("1.0.1", null, "1.0.1"),
        Case("1.0.1", PATCH, "1.0.1"),
        Case("1.0.1", MINOR, "1.1.0"),
        Case("1.0.1", MAJOR, "2.0.0"),
        Case("1.1.0", null, "1.1.0"),
        Case("1.1.0", PATCH, "1.1.0"),
        Case("1.1.0", MINOR, "1.1.0"),
        Case("1.1.0", MAJOR, "2.0.0"),
        Case("1.1.1", null, "1.1.1"),
        Case("1.1.1", PATCH, "1.1.1"),
        Case("1.1.1", MINOR, "1.2.0"),
        Case("1.1.1", MAJOR, "2.0.0"),
    ))

    private fun tests(cases: List<Case>) = cases.mapIndexed { index, c ->
        dynamicTest("StartingVersion $index: $c") {
            TestRepository().use { repo ->
                val version = repo.version(false)
                version.config.startingVersion = c.startingVersion
                version.bump = c.bump
                assertEquals(c.expectedVersion, version.toString())
            }
        }
    }
}
