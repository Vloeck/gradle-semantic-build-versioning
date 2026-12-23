package net.vivin.gradle.versioning

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.TestFactory

class MultiProjectTest {
    @TestFactory
    fun projectOptIn() = listOf(false, true).flatMap { rootEnabled -> listOf(false, true).map { subEnabled ->
        dynamicTest("root enabled=$rootEnabled sub enabled=$subEnabled") {
            GradleProject().use { project ->
                val sub = project.directory.resolve("sub").apply { mkdirs() }
                project.settings("rootProject.name = \"root\"\ninclude(\":sub\")")
                if(!rootEnabled) project.config(null)
                if(subEnabled) project.settings("rootProject.name = \"root\"\ninclude(\":sub\")\nconfigure<net.vivin.gradle.versioning.SemanticBuildVersioningExtension> { project(\":sub\") {} }")
                project.build("""
                    allprojects { println("${'$'}name version: ${'$'}version") }
                """.trimIndent())
                val output = project.run("help").output
                assertTrue(output.contains("root version: " + if(rootEnabled) "0.1.0-SNAPSHOT" else "unspecified"))
                assertTrue(output.contains("sub version: " + if(subEnabled) "0.1.0-SNAPSHOT" else "unspecified"))
            }
        }
    } }

    @TestFactory
    fun independentRepositories() = listOf(false, true).map { annotated -> dynamicTest("independent versions annotated=$annotated") {
        GradleProject().use { project -> TestRepository().use { sub ->
            project.settings("""
                rootProject.name = "root"
                include(":sub")
                project(":sub").projectDir = file("${sub.directory.invariantSeparatorsPath}")
                configure<net.vivin.gradle.versioning.SemanticBuildVersioningExtension> { project(":sub") {} }
            """.trimIndent())
            project.build("""
                allprojects { println("${'$'}name version: ${'$'}version") }
            """.trimIndent())
            project.commit()
            project.repo.makeChanges().commitAndTag("0.0.1", annotated).makeChanges().commit()
            sub.add(".").commit()
            val output = project.run("-Prelease", "printVersion").output
            assertTrue(output.contains("root version: 0.0.2"))
            assertTrue(output.contains("sub version: 0.1.0"))
            project.build("")
            val rootOutput = project.run(":printVersion").output
            assertTrue(rootOutput.contains("0.0.2-SNAPSHOT"))
            assertFalse(rootOutput.contains(":sub:printVersion"))
            val subOutput = project.run(":sub:printVersion").output
            assertTrue(subOutput.contains("0.1.0-SNAPSHOT"))
            assertFalse(subOutput.contains("0.0.2-SNAPSHOT"))
        } }
    } }
}
