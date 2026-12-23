package net.vivin.gradle.versioning

import net.vivin.gradle.versioning.VersionComponent.*
import org.gradle.tooling.BuildException
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory
import java.io.File

class VersionBehaviorTest {
    @TestFactory
    fun noPriorTags() = listOf(false, true).map { snapshot -> dynamicTest("no tags snapshot=$snapshot") {
        TestRepository().use { repo ->
            assertEquals("0.1.0" + if(snapshot) "-SNAPSHOT" else "", repo.version(snapshot).toString())
        }
    } }

    @TestFactory
    fun newPreReleaseWithFilteredTags() = listOf(false, true).flatMap { annotated -> listOf(false, true).map { snapshot ->
        dynamicTest("new pre-release without matching tags snapshot=$snapshot annotated=$annotated") {
            TestRepository().use { repo ->
                repo.makeChanges().commitAndTag("foo-0.1.0", annotated)
                val version = repo.version(snapshot)
                version.config.tagPattern = Regex("^bar-")
                version.config.tagPrefix = "bar-"
                version.config.preRelease = preRelease("pre.0")
                version.newPreRelease = true
                assertEquals("0.1.0-pre.0" + if(snapshot) "-SNAPSHOT" else "", version.toString())
            }
        }
    } }

    @TestFactory
    fun numericBumps() = listOf(false, true).flatMap { annotated ->
        listOf(false, true).flatMap { snapshot ->
            listOf(PATCH to "0.1.3", MINOR to "0.2.0", MAJOR to "1.0.0").flatMap { (component, next) ->
                (0..3).map { filter -> dynamicTest("$component snapshot=$snapshot annotated=$annotated filter=$filter") {
                    TestRepository().use { repo ->
                        val prefix = if(filter and 1 != 0) "bar-" else ""
                        listOf("0.1.1", "0.1.2").forEach { repo.makeChanges().commitAndTag(prefix + it, annotated) }
                        repo.makeChanges()
                        if(!snapshot) repo.commit()
                        val version = repo.version(snapshot)
                        version.bump = component
                        if(filter and 1 != 0) {
                            version.config.tagPattern = Regex("^bar-")
                            version.config.tagPrefix = prefix
                        }
                        if(filter and 2 != 0) version.config.matching = VersionsMatching().apply { major = 0 }
                        if(component == MAJOR && !snapshot && filter and 2 != 0) {
                            assertTrue(assertThrows(BuildException::class.java) { version.toString() }.message!!.startsWith("Determined tag '${prefix}1.0.0' is filtered out"))
                        } else assertEquals(next + if(snapshot) "-SNAPSHOT" else "", version.toString())
                    }
                } }
            }
        }
    }

    @TestFactory
    fun preReleaseBumps() = listOf(false, true).flatMap { annotated ->
        listOf(false, true).flatMap { snapshot ->
            listOf(false, true).flatMap { explicit ->
                listOf(false, true).map { filter -> dynamicTest("pre-release annotated=$annotated snapshot=$snapshot explicit=$explicit filter=$filter") {
                    TestRepository().use { repo ->
                        repo.makeChanges().commitAndTag("0.2.0", annotated).makeChanges().commitAndTag("0.2.1-alpha.0", annotated)
                        if(filter) repo.makeChanges().commitAndTag("0.2.1-beta.0", annotated)
                        repo.makeChanges()
                        if(!snapshot) repo.commit()
                        val version = repo.version(snapshot)
                        if(explicit) version.bump = PRE_RELEASE
                        val name = if(filter) "beta" else "alpha"
                        version.config.preRelease = preRelease("$name.0", if(filter) Regex("beta") else Regex(".*+$"))
                        assertEquals("0.2.1-$name.1" + if(snapshot) "-SNAPSHOT" else "", version.toString())
                    }
                } }
            }
        }
    }

    @TestFactory
    fun invalidPreReleaseBumps() = listOf(false, true).flatMap { snapshot ->
        listOf(false, true).flatMap { annotated ->
            listOf(null, "0.2.0", "0.2.1-alpha.0").map { prior -> dynamicTest("cannot bump pre-release $prior snapshot=$snapshot annotated=$annotated") {
                TestRepository().use { repo ->
                    prior?.let { repo.makeChanges().commitAndTag(it, annotated).makeChanges() }
                    if(!snapshot && prior != null) repo.commit()
                    val version = repo.version(snapshot)
                    version.bump = PRE_RELEASE
                    version.config.preRelease = preRelease("beta.0", Regex("beta"))
                    assertEquals("Cannot bump pre-release because the latest version is not a pre-release version. To create a new pre-release version, use newPreRelease instead",
                        assertThrows(BuildException::class.java) { version.toString() }.message)
                }
            } }
        }
    }

    @TestFactory
    fun missingAndInvalidPreReleaseConfiguration() = listOf(false, true).flatMap { annotated ->
        listOf("missing-explicit", "missing-implicit", "missing-new", "invalid-result", "null-result").map { scenario -> dynamicTest("$scenario annotated=$annotated") {
            TestRepository().use { repo ->
                val version = repo.version(false)
                when(scenario) {
                    "missing-explicit" -> version.bump = PRE_RELEASE
                    "missing-new" -> version.newPreRelease = true
                    else -> repo.makeChanges().commitAndTag("0.2.1-alpha.0", annotated).makeChanges().commit()
                }
                if(scenario.endsWith("result")) {
                    version.config.preRelease = preRelease().apply { bump { if(scenario == "null-result") null else "alpha.1.00^1" } }
                    version.bump = PRE_RELEASE
                }
                val message = assertThrows(BuildException::class.java) { version.toString() }.message!!
                when(scenario) {
                    "missing-explicit" -> assertEquals("Cannot bump pre-release identifier if a preRelease configuration is not specified", message)
                    "missing-new" -> assertEquals("Cannot create a new pre-release version if a preRelease configuration is not specified", message)
                    "missing-implicit" -> assertTrue(message.startsWith("Cannot bump version because the latest version is '0.2.1-alpha.0'"))
                    else -> assertTrue(message.contains("is not a valid pre-release version"))
                }
            }
        } }
    }

    @TestFactory
    fun promotion() = listOf(false, true).flatMap { annotated -> listOf(false, true).flatMap { snapshot ->
        listOf(false, true).map { autobump -> dynamicTest("promote annotated=$annotated snapshot=$snapshot autobump=$autobump") {
            TestRepository().use { repo ->
                repo.makeChanges().commitAndTag("0.2.0", annotated).makeChanges().commitAndTag("0.2.1-alpha.0", annotated)
                    .makeChanges().commitAndTag("0.2.1-beta.0", annotated).makeChanges().commit(if(autobump) "[promote]" else "blah")
                val version = repo.version(snapshot)
                version.config.preRelease = preRelease("beta.0", Regex("beta"))
                version.promoteToRelease = !autobump
                assertEquals("0.2.1" + if(snapshot) "-SNAPSHOT" else "", version.toString())
            }
        } }
    } }

    @TestFactory
    fun disabledAutobumpPatterns() = (0 until 64).map { mask -> dynamicTest("disabled patterns mask=$mask") {
        TestRepository().use { repo ->
            repo.makeChanges().commitAndTag("2.0.0-pre.1", mask and 32 != 0).makeChanges()
            val tags = listOf("major", "minor", "patch", "new-pre-release", "promote")
            repo.commit(tags.filterIndexed { index, _ -> mask and (1 shl index) != 0 }.joinToString("\n") { "[$it]" })
            val version = repo.version(false)
            version.config.preRelease = preRelease("pre.0")
            version.config.autobump.apply {
                if(mask and 1 != 0) majorPattern = null
                if(mask and 2 != 0) minorPattern = null
                if(mask and 4 != 0) patchPattern = null
                if(mask and 8 != 0) newPreReleasePattern = null
                if(mask and 16 != 0) promoteToReleasePattern = null
            }
            assertEquals("2.0.0-pre.2", version.toString())
        }
    } }

    @TestFactory
    fun autobumpMessages() = listOf(false, true).flatMap { annotated -> listOf("plain", "multiline", "missing-major", "all-disabled").map { scenario ->
        dynamicTest("autobump $scenario annotated=$annotated") {
            TestRepository().use { repo ->
                repo.makeChanges().commitAndTag("1.2.2", annotated).makeChanges().commit()
                val version = repo.version(false)
                val message = when(scenario) {
                    "multiline" -> "This tests multi-line autobump pattern\n|||||||||||||||||||\n||   bump the    ||\n|| minor version ||\n|||||||||||||||||||"
                    "missing-major" -> "bump [patch] now"
                    "all-disabled" -> "[major] [minor] [patch]"
                    else -> "patch"
                }
                if(scenario == "multiline") version.config.autobump.minorPattern = Regex("""(?mx)
                    ^\|++\n
                    \|{2}\s++(?-x:bump the)\s++\|{2}\n
                    \|{2}\s++(?-x:minor version)\s++\|{2}\n
                    \|++$
                """)
                if(scenario == "missing-major") version.config.autobump.majorPattern = null
                if(scenario == "all-disabled") version.config.autobump.apply {
                    majorPattern = null; minorPattern = null; patchPattern = null; newPreReleasePattern = null; promoteToReleasePattern = null
                }
                repo.makeChanges().commit(message).makeChanges().commit()
                assertEquals(if(scenario == "multiline") "1.3.0" else "1.2.3", version.toString())
            }
        }
    } }

    @TestFactory
    fun matchingBoundaries() = listOf(false, true).flatMap { annotated ->
        listOf("6.5.3", "15.14.12", "5.4.32").map { other -> dynamicTest("matching boundaries $other annotated=$annotated") {
            TestRepository().use { repo ->
                val patchMatch = other == "5.4.32"
                repo.commitAndTag(if(patchMatch) "5.4.3-pre.1" else "5.4.2", annotated).commitAndTag(other, annotated).makeChanges()
                val version = repo.version()
                version.config.matching = VersionsMatching().apply { major = 5; if(patchMatch) { minor = 4; patch = 3 } }
                version.config.preRelease = preRelease("pre.1")
                assertEquals(if(patchMatch) "5.4.3-pre.2-SNAPSHOT" else "5.4.3-SNAPSHOT", version.toString())
            }
        } }
    }

    @TestFactory
    fun tagAndSnapshotBehavior() = listOf(false, true).flatMap { annotated ->
        listOf("head", "checkout", "custom-suffix", "non-semver", "no-match", "dirty-release").map { scenario -> dynamicTest("$scenario annotated=$annotated") {
            TestRepository().use { repo ->
                repo.makeChanges().commitAndTag("0.0.1", annotated)
                val version = repo.version()
                when(scenario) {
                    "head" -> { assertEquals("0.0.1", version.toString()); assertFalse(version.snapshot) }
                    "checkout" -> {
                        repo.makeChanges().commitAndTag("0.0.2", annotated).checkout("0.0.1")
                        assertEquals("0.0.1", version.toString())
                    }
                    "custom-suffix" -> {
                        repo.makeChanges(); version.config.snapshotSuffix = "DEV"
                        assertEquals("0.0.2-DEV", version.toString())
                    }
                    "non-semver" -> {
                        repo.makeChanges().commitAndTag("0.1", annotated)
                        version.config.tagPattern = Regex(".*")
                        assertEquals("0.0.2-SNAPSHOT", version.toString())
                    }
                    "no-match" -> {
                        version.config.tagPattern = Regex("^bar-"); version.config.tagPrefix = "bar-"
                        assertNull(version.versionUtils.latestVersion)
                        assertEquals("0.1.0-SNAPSHOT", version.toString())
                    }
                    else -> {
                        repo.makeChanges(); version.snapshot = false
                        assertEquals("Cannot create a release version when there are uncommitted changes", assertThrows(BuildException::class.java) { version.toString() }.message)
                    }
                }
            }
        } }
    }

    @Test
    fun versionIsCalculatedOnlyOnce() = TestRepository().use { repo ->
        val version = repo.version()
        var calls = 0
        version.versionUtils = object : VersionUtils(version, repo.directory) {
            override val autobumpMessages = emptyList<String>()
            override fun determineVersion(): String { calls++; return "1.2.3" }
        }
        repeat(10) { assertEquals("1.2.3", version.toString()) }
        assertEquals(1, calls)
    }

    @TestFactory
    fun corruptRepository() = listOf("HEAD", "objects", "config", "packed-refs").map { target -> dynamicTest("corrupt $target") {
        TestRepository().use { repo ->
            repo.makeChanges().commitAndTag("1.0.0")
            val version = repo.version()
            when(target) {
                "HEAD" -> File(repo.repository.directory, "HEAD").writeText("0000000000000000000000000000000000000000")
                "objects" -> File(repo.repository.directory, "objects").walkBottomUp().filter { it.isFile }.forEach { it.setWritable(true); assertTrue(it.delete()) }
                "config" -> File(repo.repository.directory, "config").writeText("[")
                else -> File(repo.repository.directory, "packed-refs").writeText("^")
            }
            val error = assertThrows(BuildException::class.java) {
                if(target == "config") VersionUtils(version, repo.directory) else version.toString()
            }
            assertTrue(error.message!!.startsWith(if(target == "config") "Unable to find Git repository" else "Unexpected error while"))
        }
    } }
}
