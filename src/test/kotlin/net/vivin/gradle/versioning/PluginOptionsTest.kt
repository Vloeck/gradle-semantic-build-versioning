package net.vivin.gradle.versioning

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory

class PluginOptionsTest {
    @TestFactory
    fun incompatibleOptions() = listOf(
        listOf("newPreRelease", "bumpComponent=pre-release") to "Bumping pre-release component while also creating a new pre-release is not supported",
        listOf("newPreRelease", "promoteToRelease") to "Creating a new pre-release while also promoting a pre-release is not supported",
        listOf("promoteToRelease", "bumpComponent=major") to "Bumping any component while also promoting a pre-release is not supported",
        listOf("promoteToRelease", "bumpComponent=minor") to "Bumping any component while also promoting a pre-release is not supported",
        listOf("promoteToRelease", "bumpComponent=patch") to "Bumping any component while also promoting a pre-release is not supported",
        listOf("promoteToRelease", "bumpComponent=pre-release") to "Bumping any component while also promoting a pre-release is not supported"
    ).map { (properties, message) -> dynamicTest(properties.toString()) {
        GradleProject().use { project ->
            assertTrue(project.run("help", *properties.map { "-P$it" }.toTypedArray(), fail = true).output.contains(message))
        }
    } }

    @TestFactory
    fun manualOptionsWithAutobump() = listOf(false, true).flatMap { annotated ->
        listOf("release", "bumpComponent=pre-release", "bumpComponent=patch", "bumpComponent=minor", "bumpComponent=major", "autobump", "newPreRelease").map { property ->
            dynamicTest("$property with autobump annotated=$annotated") {
                GradleProject().use { project ->
                    project.config("""
                        preRelease { startingVersion = "pre.1"; bump { it } }
                    """.trimIndent())
                    project.commit()
                    project.repo.makeChanges().commitAndTag("0.1.0-pre.1", annotated).makeChanges().commit("[patch]")
                    val output = project.run("help", "-P$property", "-PforceBump", "-Pautobump").output
                    assertTrue(output.contains("The property \"autobump\" is deprecated and will be ignored"))
                }
            }
        }
    }

    @Test
    fun missingRepositoryFails() = GradleProject().use { project ->
        project.repo.repository.close()
        org.eclipse.jgit.util.FileUtils.delete(project.directory.resolve(".git"), org.eclipse.jgit.util.FileUtils.RECURSIVE or org.eclipse.jgit.util.FileUtils.RETRY)
        assertTrue(project.run("-Prelease", "tag", fail = true).output.contains("Unable to find Git repository"))
    }

    @TestFactory
    fun forceVersion() = listOf(false, true).map { annotated -> dynamicTest("forceVersion annotated=$annotated") {
        GradleProject().use { project ->
            project.commit()
            project.repo.makeChanges().commitAndTag("1.2.3", annotated)
            assertTrue(project.run("-q", "printVersion", "-PbumpComponent=minor", "-PforceVersion").output.contains("1.3.0"))
        }
    } }
}
