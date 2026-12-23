package net.vivin.gradle.versioning

import net.vivin.gradle.versioning.VersionComponent.*
import org.gradle.tooling.BuildException
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.TestFactory

class NewPreReleaseAutobumpTest {
    private data class Case(val startingVersion: String, val tagNames: List<String>, val autobumpTag: String, val annotated: Boolean, val expectedVersion: String)

    @TestFactory
    fun cases0() = tests(listOf(
        Case("0.0.0", listOf(), "false", false, "0.0.1-pre.0"),
        Case("0.0.0", listOf(), "patch", false, "0.0.1-pre.0"),
        Case("0.0.0", listOf(), "minor", false, "0.1.0-pre.0"),
        Case("0.0.0", listOf(), "major", false, "1.0.0-pre.0"),
        Case("0.0.0", listOf("0.2.0"), "false", false, "0.2.1-pre.0"),
        Case("0.0.0", listOf("0.2.0"), "patch", false, "0.2.1-pre.0"),
        Case("0.0.0", listOf("0.2.0"), "minor", false, "0.3.0-pre.0"),
        Case("0.0.0", listOf("0.2.0"), "major", false, "1.0.0-pre.0"),
        Case("0.0.0", listOf(), "false", true, "0.0.1-pre.0"),
        Case("0.0.0", listOf(), "patch", true, "0.0.1-pre.0"),
        Case("0.0.0", listOf(), "minor", true, "0.1.0-pre.0"),
        Case("0.0.0", listOf(), "major", true, "1.0.0-pre.0"),
        Case("0.0.0", listOf("0.2.0"), "false", true, "0.2.1-pre.0"),
        Case("0.0.0", listOf("0.2.0"), "patch", true, "0.2.1-pre.0"),
        Case("0.0.0", listOf("0.2.0"), "minor", true, "0.3.0-pre.0"),
        Case("0.0.0", listOf("0.2.0"), "major", true, "1.0.0-pre.0"),
        Case("0.0.1", listOf(), "false", false, "0.0.1-pre.0"),
        Case("0.0.1", listOf(), "patch", false, "0.0.1-pre.0"),
        Case("0.0.1", listOf(), "minor", false, "0.1.0-pre.0"),
        Case("0.0.1", listOf(), "major", false, "1.0.0-pre.0"),
        Case("0.0.1", listOf("0.2.0"), "false", false, "0.2.1-pre.0"),
        Case("0.0.1", listOf("0.2.0"), "patch", false, "0.2.1-pre.0"),
        Case("0.0.1", listOf("0.2.0"), "minor", false, "0.3.0-pre.0"),
        Case("0.0.1", listOf("0.2.0"), "major", false, "1.0.0-pre.0"),
        Case("0.0.1", listOf(), "false", true, "0.0.1-pre.0"),
        Case("0.0.1", listOf(), "patch", true, "0.0.1-pre.0"),
        Case("0.0.1", listOf(), "minor", true, "0.1.0-pre.0"),
        Case("0.0.1", listOf(), "major", true, "1.0.0-pre.0"),
        Case("0.0.1", listOf("0.2.0"), "false", true, "0.2.1-pre.0"),
        Case("0.0.1", listOf("0.2.0"), "patch", true, "0.2.1-pre.0"),
        Case("0.0.1", listOf("0.2.0"), "minor", true, "0.3.0-pre.0"),
        Case("0.0.1", listOf("0.2.0"), "major", true, "1.0.0-pre.0"),
        Case("0.1.0", listOf(), "false", false, "0.1.0-pre.0"),
        Case("0.1.0", listOf(), "patch", false, "0.1.0-pre.0"),
        Case("0.1.0", listOf(), "minor", false, "0.1.0-pre.0"),
        Case("0.1.0", listOf(), "major", false, "1.0.0-pre.0"),
        Case("0.1.0", listOf(), "false", true, "0.1.0-pre.0"),
        Case("0.1.0", listOf(), "patch", true, "0.1.0-pre.0"),
        Case("0.1.0", listOf(), "minor", true, "0.1.0-pre.0"),
        Case("0.1.0", listOf(), "major", true, "1.0.0-pre.0"),
        Case("0.1.1", listOf(), "false", false, "0.1.1-pre.0"),
        Case("0.1.1", listOf(), "patch", false, "0.1.1-pre.0"),
        Case("0.1.1", listOf(), "minor", false, "0.2.0-pre.0"),
        Case("0.1.1", listOf(), "major", false, "1.0.0-pre.0"),
        Case("0.1.1", listOf(), "false", true, "0.1.1-pre.0"),
        Case("0.1.1", listOf(), "patch", true, "0.1.1-pre.0"),
        Case("0.1.1", listOf(), "minor", true, "0.2.0-pre.0"),
        Case("0.1.1", listOf(), "major", true, "1.0.0-pre.0"),
        Case("1.0.0", listOf(), "false", false, "1.0.0-pre.0"),
        Case("1.0.0", listOf(), "patch", false, "1.0.0-pre.0"),
        Case("1.0.0", listOf(), "minor", false, "1.0.0-pre.0"),
        Case("1.0.0", listOf(), "major", false, "1.0.0-pre.0"),
        Case("1.0.0", listOf(), "false", true, "1.0.0-pre.0"),
        Case("1.0.0", listOf(), "patch", true, "1.0.0-pre.0"),
        Case("1.0.0", listOf(), "minor", true, "1.0.0-pre.0"),
        Case("1.0.0", listOf(), "major", true, "1.0.0-pre.0"),
        Case("1.0.1", listOf(), "false", false, "1.0.1-pre.0"),
        Case("1.0.1", listOf(), "patch", false, "1.0.1-pre.0"),
        Case("1.0.1", listOf(), "minor", false, "1.1.0-pre.0"),
        Case("1.0.1", listOf(), "major", false, "2.0.0-pre.0"),
        Case("1.0.1", listOf(), "false", true, "1.0.1-pre.0"),
        Case("1.0.1", listOf(), "patch", true, "1.0.1-pre.0"),
        Case("1.0.1", listOf(), "minor", true, "1.1.0-pre.0"),
        Case("1.0.1", listOf(), "major", true, "2.0.0-pre.0"),
        Case("1.1.0", listOf(), "false", false, "1.1.0-pre.0"),
        Case("1.1.0", listOf(), "patch", false, "1.1.0-pre.0"),
        Case("1.1.0", listOf(), "minor", false, "1.1.0-pre.0"),
        Case("1.1.0", listOf(), "major", false, "2.0.0-pre.0"),
        Case("1.1.0", listOf(), "false", true, "1.1.0-pre.0"),
        Case("1.1.0", listOf(), "patch", true, "1.1.0-pre.0"),
    ))

    @TestFactory
    fun cases1() = tests(listOf(
        Case("1.1.0", listOf(), "minor", true, "1.1.0-pre.0"),
        Case("1.1.0", listOf(), "major", true, "2.0.0-pre.0"),
        Case("1.1.1", listOf(), "false", false, "1.1.1-pre.0"),
        Case("1.1.1", listOf(), "patch", false, "1.1.1-pre.0"),
        Case("1.1.1", listOf(), "minor", false, "1.2.0-pre.0"),
        Case("1.1.1", listOf(), "major", false, "2.0.0-pre.0"),
        Case("1.1.1", listOf(), "false", true, "1.1.1-pre.0"),
        Case("1.1.1", listOf(), "patch", true, "1.1.1-pre.0"),
        Case("1.1.1", listOf(), "minor", true, "1.2.0-pre.0"),
        Case("1.1.1", listOf(), "major", true, "2.0.0-pre.0"),
    ))

    private fun tests(cases: List<Case>) = cases.mapIndexed { index, c ->
        dynamicTest("NewPreReleaseAutobump $index: $c") {
            TestRepository().use { repo ->
                c.tagNames.forEach { repo.makeChanges().commitAndTag(it, c.annotated) }
                repo.makeChanges().commit("This is a message\n[new-pre-release]\n[${c.autobumpTag}]")
                val version = repo.version(false)
                version.config.startingVersion = c.startingVersion
                version.config.preRelease = preRelease("pre.0")
                assertEquals(c.expectedVersion, version.toString())
            }
        }
    }
}
