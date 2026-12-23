package net.vivin.gradle.versioning

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class KotlinDslTest {
    @Test
    fun unknownSubprojectFails() = GradleProject().use { project ->
        project.settings("""
            configure<net.vivin.gradle.versioning.SemanticBuildVersioningExtension> { project(":missing") {} }
        """.trimIndent())
        assertTrue(project.run("help", fail = true).output.contains("Unknown versioned project ':missing'"))
    }

    @Test
    fun generatedSettingsAccessor() = GradleProject().use { project ->
        project.directory.resolve("settings.gradle.kts").writeText("""
            plugins { id("de.vloeck.gradle-semantic-build-versioning") }
            include(":sub")
            semanticBuildVersioning {
                startingVersion = "2.0.0"
                project(":sub") { startingVersion = "3.0.0" }
            }
        """.trimIndent())
        project.directory.resolve("sub").mkdirs()
        val output = project.run("-q", "printVersion").output
        assertTrue(output.contains("2.0.0-SNAPSHOT"))
        assertTrue(output.contains("3.0.0-SNAPSHOT"))
    }

    @Test
    fun settingsConfigureVersionBeforeBuildScript() = GradleProject().use { project ->
        project.config("""
            startingVersion = "1.1.0"
            tagPrefix = "v"
            tagPattern = Regex("^v")
            preRelease {
                startingVersion = "alpha.0"
                pattern = Regex("alpha.*")
                bump { "alpha." + (it.substringAfter('.').toInt() + 1) }
            }
        """.trimIndent())
        project.build("""
            val buildVersion = version as net.vivin.gradle.versioning.BuildVersion
            check(buildVersion.major == 1)
            check(buildVersion.minor == 1)
            check(buildVersion.patch == 0)
            check(buildVersion.snapshot)
            check(buildVersion.preRelease == "alpha.1")
            val hasUncommittedChanges: () -> Boolean by extra
            check(hasUncommittedChanges())
        """.trimIndent())
        project.commit()
        project.repo.makeChanges().commitAndTag("v1.1.0-alpha.0").makeChanges()
        assertTrue(project.run("-q", "printVersion").output.contains("1.1.0-alpha.1-SNAPSHOT"))
    }

    @Test
    fun rootSettingsConfiguration() = GradleProject().use { project ->
        project.config(null)
        project.settings("""
            configure<net.vivin.gradle.versioning.SemanticBuildVersionConfiguration> {
                startingVersion = "1.1.0"
                tagPrefix = "v"
                preRelease {
                    startingVersion = "alpha.0"
                    bump { "alpha." + (it.substringAfter('.').toInt() + 1) }
                }
                autobump { minorPattern = Regex("custom-minor") }
            }
        """.trimIndent())
        project.commit()
        project.repo.makeChanges().commitAndTag("v1.1.0-alpha.0").makeChanges()
        assertTrue(project.run("-q", "printVersion").output.contains("1.1.0-alpha.1-SNAPSHOT"))
    }

    @Test
    fun kotlinProjectScriptRequiresMigration() = GradleProject().use { project ->
        project.directory.resolve("semantic-build-versioning.gradle.kts").writeText("")
        assertTrue(project.run("help", fail = true).output.contains("Move semantic-build-versioning configuration"))
    }

    @Test
    fun legacyScriptRequiresMigration() = GradleProject().use { project ->
        project.directory.resolve("semantic-build-versioning.gradle").writeText("")
        assertTrue(project.run("help", fail = true).output.contains("Move semantic-build-versioning configuration"))
    }

    @Test
    fun invalidBumpComponentHasClearError() = GradleProject().use { project ->
        assertTrue(project.run("help", "-PbumpComponent=prerelease", fail = true).output.contains("Unknown bump component 'PRERELEASE'"))
    }

    @Test
    fun releaseTaskReportsVersion() = GradleProject().use { project ->
        project.settings("rootProject.name = \"root\"")
        project.build("tasks.register(\"release\")")
        assertTrue(project.run("release").output.contains("Releasing 'root' with version '0.1.0-SNAPSHOT'"))
    }

    @Test
    fun versionPropertiesAreTyped() {
        val version = BuildVersion("1.2.3-alpha.4-DEV", true, "DEV")
        assertEquals(1, version.major)
        assertEquals(2, version.minor)
        assertEquals(3, version.patch)
        assertEquals("alpha.4", version.preRelease)
        assertTrue(version.snapshot)
        assertEquals("1.2.3-alpha.4-DEV", version.toString())
        assertNull(BuildVersion("1.2.3", false, "SNAPSHOT").preRelease)
        assertNull(BuildVersion("1.2.3-SNAPSHOT", true, "SNAPSHOT").preRelease)
    }
}
