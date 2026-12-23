package net.vivin.gradle.versioning

import org.gradle.tooling.BuildException
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.TestFactory

class AncestryTest {
    @TestFactory
    fun nearestAncestorVersions() = listOf(false, true).flatMap { annotated ->
        listOf("ancestor", "merged", "nearest", "duplicate-release", "duplicate-snapshot", "autobump-merge").map { scenario -> dynamicTest("$scenario annotated=$annotated") {
            TestRepository().use { repo ->
                val version = repo.version(scenario == "duplicate-snapshot")
                val expected = when(scenario) {
                    "ancestor" -> {
                        repo.makeChanges().commitAndTag("1.0.0", annotated).makeChanges().commit()
                            .makeChanges().commitAndTag("2.0.0", annotated).checkout("HEAD~")
                        "1.0.1"
                    }
                    "merged", "nearest" -> {
                        if(scenario == "nearest") repo.makeChanges().commitAndTag("3.0.0", annotated)
                        repo.makeChanges().commitAndTag("1.0.0", annotated).branch("2.x").checkoutBranch("2.x")
                            .makeChanges().commit().makeChanges().commitAndTag("2.0.0", annotated)
                            .makeChanges().commit().makeChanges().commit().checkoutBranch("master")
                            .makeChanges().commit().makeChanges().commitAndTag("1.1.0", annotated).merge("2.x")
                            .makeChanges().commit().makeChanges().commitAndTag(if(scenario == "nearest") "4.0.0" else "3.0.0", annotated)
                            .checkout("master~")
                        "2.0.1"
                    }
                    "autobump-merge" -> {
                        repo.makeChanges().commit().branch("foo").checkoutBranch("foo").makeChanges().commit("[major]")
                            .tag("1.2.3-pre.4", annotated).makeChanges().commit("[patch]").checkoutBranch("master")
                            .makeChanges().commitAndTag("1.0.0", annotated).makeChanges().commit("bump the [minor] version").merge("foo")
                        "1.3.0"
                    }
                    else -> {
                        repo.makeChanges().commitAndTag("1.0.0", annotated).commit()
                            .makeChanges().commitAndTag("1.0.1", annotated).checkout("HEAD~")
                        "1.0.1-SNAPSHOT"
                    }
                }
                if(scenario == "duplicate-release") {
                    assertTrue(assertThrows(BuildException::class.java) { version.toString() }.message!!.startsWith("Determined version '1.0.1' already exists on another commit"))
                } else assertEquals(expected, version.toString())
            }
        } }
    }

    @TestFactory
    fun taggedHeadCannotBeBumped() = (0 until 32).mapNotNull { mask ->
        val newPreRelease = mask and 1 != 0
        val promote = mask and 2 != 0
        val snapshot = mask and 4 != 0
        val bump = if(mask and 8 != 0) VersionComponent.PATCH else null
        val annotated = mask and 16 != 0
        if((!newPreRelease && !promote && bump == null) || (newPreRelease && promote) || (promote && bump != null)) null
        else dynamicTest("cannot bump tagged HEAD mask=$mask") {
            TestRepository().use { repo ->
                repo.makeChanges().commitAndTag("0.2.0", annotated)
                val version = repo.version(snapshot)
                version.config.preRelease = preRelease()
                version.bump = bump
                version.newPreRelease = newPreRelease
                version.promoteToRelease = promote
                assertTrue(assertThrows(BuildException::class.java) { version.toString() }.message!!.startsWith("Cannot bump the version, create a new pre-release version, or promote a pre-release version because HEAD is currently pointing to a tag"))
            }
        }
    }
}
