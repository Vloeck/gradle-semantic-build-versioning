package net.vivin.gradle.versioning

import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.DynamicTest.dynamicTest
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestFactory

class TagTaskTest {
    private data class MessageCase(val name: String, val expression: String?, val arguments: List<String>, val expected: String?)

    private val messages = listOf(
        MessageCase("default", null, emptyList(), ""),
        MessageCase("custom", "{ \"version: awesome\" }", emptyList(), "version: awesome"),
        MessageCase("dynamic", "{ \"version: ${'$'}{project.version}\" }", emptyList(), "version: 1.0.1"),
        MessageCase("no message", "null", emptyList(), null),
        MessageCase("null result", "{ null }", emptyList(), null),
        MessageCase("empty result", "{ \"\" }", emptyList(), ""),
        MessageCase("blank result", "{ \"    \" }", emptyList(), ""),
        MessageCase("absent environment", "fromEnvironmentVariable(\"noMessage\")", emptyList(), null),
        MessageCase("system", "fromSystemProperty(\"message\")", listOf("-Dmessage=test sys"), "test sys"),
        MessageCase("mandatory system", "fromMandatorySystemProperty(\"message\")", listOf("-Dmessage=test sys"), "test sys"),
        MessageCase("empty system", "fromSystemProperty(\"message\")", listOf("-Dmessage"), ""),
        MessageCase("empty mandatory system", "fromMandatorySystemProperty(\"message\")", listOf("-Dmessage"), ""),
        MessageCase("absent system", "fromSystemProperty(\"message\")", emptyList(), null),
        MessageCase("project", "fromProjectProperty(\"message\")", listOf("-Pmessage=test proj"), "test proj"),
        MessageCase("mandatory project", "fromMandatoryProjectProperty(\"message\")", listOf("-Pmessage=test proj"), "test proj"),
        MessageCase("empty project", "fromProjectProperty(\"message\")", listOf("-Pmessage"), ""),
        MessageCase("empty mandatory project", "fromMandatoryProjectProperty(\"message\")", listOf("-Pmessage"), ""),
        MessageCase("absent project", "fromProjectProperty(\"message\")", emptyList(), null),
        MessageCase("project before system", "{ fromProjectProperty(\"message\")() ?: fromSystemProperty(\"message\")() }", listOf("-Pmessage=test proj", "-Dmessage=test sys"), "test proj"),
        MessageCase("project before system reversed args", "{ fromProjectProperty(\"message\")() ?: fromSystemProperty(\"message\")() }", listOf("-Dmessage=test sys", "-Pmessage=test proj"), "test proj"),
        MessageCase("empty project before system", "{ fromProjectProperty(\"message\")() ?: fromSystemProperty(\"message\")() }", listOf("-Dmessage=test sys", "-Pmessage"), ""),
        MessageCase("fallback system", "{ fromProjectProperty(\"message\")() ?: fromSystemProperty(\"message\")() }", listOf("-Dmessage=test sys"), "test sys"),
        MessageCase("fallback project", "{ fromProjectProperty(\"message\")() ?: fromSystemProperty(\"message\")() }", listOf("-Pmessage=test proj"), "test proj"),
        MessageCase("fallback absent", "{ fromProjectProperty(\"message\")() ?: fromSystemProperty(\"message\")() }", emptyList(), null),
        MessageCase("fallback annotated", "{ fromProjectProperty(\"message\")() ?: fromSystemProperty(\"message\")() ?: \"\" }", emptyList(), "")
    )

    @TestFactory
    fun tagMessages() = listOf(false, true).flatMap { annotated -> messages.map { case -> dynamicTest("${case.name} annotated=$annotated") {
        GradleProject().use { project ->
            case.expression?.let { expression -> project.build("""
                tasks.named<net.vivin.gradle.versioning.tasks.TagTask>("tag") {
                    message = $expression
                }
            """.trimIndent()) }
            project.commit()
            project.repo.makeChanges().commitAndTag("1.0.0", annotated).makeChanges().commit()
            project.run("-Prelease", "tag", *case.arguments.toTypedArray())
            assertEquals("1.0.1", project.repo.headTag)
            assertEquals(case.expected != null, project.repo.headTagAnnotated)
            assertEquals(case.expected, project.repo.headTagMessage)
        }
    } } }

    @TestFactory
    fun mandatoryMessages() = listOf(false, true).flatMap { annotated -> listOf(
        "fromMandatoryEnvironmentVariable(\"noMessage\")" to "Mandatory environment variable 'noMessage' was not found",
        "fromMandatorySystemProperty(\"message\")" to "Mandatory system property 'message' was not found",
        "fromMandatoryProjectProperty(\"message\")" to "Mandatory project property 'message' was not found",
        "{ fromProjectProperty(\"message\")() ?: fromMandatorySystemProperty(\"message\")() }" to "Mandatory system property 'message' was not found"
    ).map { (expression, expected) -> dynamicTest("$expression annotated=$annotated") {
        GradleProject().use { project ->
            project.build("""
                tasks.named<net.vivin.gradle.versioning.tasks.TagTask>("tag") { message = $expression }
            """.trimIndent())
            project.commit()
            project.repo.makeChanges().commitAndTag("1.0.0", annotated).makeChanges().commit()
            assertTrue(project.run("-Prelease", "tag", fail = true).output.contains(expected))
        }
    } } }

    @TestFactory
    fun environmentMessages() = listOf(false, true).flatMap { annotated -> listOf(false, true).flatMap { mandatory ->
        listOf("message" to "test env", "emptyMessage" to "").map { (variable, expected) -> dynamicTest("environment $variable mandatory=$mandatory annotated=$annotated") {
            GradleProject().use { project ->
                project.build("""
                    tasks.named<net.vivin.gradle.versioning.tasks.TagTask>("tag") {
                        message(from${if(mandatory) "Mandatory" else ""}EnvironmentVariable("$variable"))
                    }
                """.trimIndent())
                project.commit()
                project.repo.makeChanges().commitAndTag("1.0.0", annotated).makeChanges().commit()
                project.run("-Prelease", "tag")
                assertEquals("1.0.1", project.repo.headTag)
                assertTrue(project.repo.headTagAnnotated)
                assertEquals(expected, project.repo.headTagMessage)
            }
        } }
    } }

    @TestFactory
    fun tagNames() = listOf(false, true).flatMap { annotated -> listOf("", "prefix-", "v").map { prefix -> dynamicTest("tag prefix=$prefix annotated=$annotated") {
        GradleProject().use { project ->
            project.config("tagPrefix = \"$prefix\"")
            project.commit()
            project.repo.makeChanges().commitAndTag("${prefix}0.0.1", annotated).makeChanges().commit()
            project.run("-Prelease", "tag")
            assertEquals("${prefix}0.0.2", project.repo.headTag)
        }
    } } }

    @TestFactory
    fun unsafeTaggingFails() = listOf(false, true).flatMap { annotated -> listOf(false, true).map { dirty -> dynamicTest("unsafe tagging dirty=$dirty annotated=$annotated") {
        GradleProject().use { project ->
            project.commit()
            project.repo.makeChanges().commitAndTag("0.0.1", annotated).makeChanges()
            if(!dirty) project.repo.commit()
            val expected = if(dirty) "Cannot create a tag when there are uncommitted changes" else "Cannot create a tag for a snapshot version"
            assertTrue(project.run("tag", fail = true).output.contains(expected))
        }
    } } }

    @TestFactory
    fun pushingTags() = listOf(false, true).flatMap { annotated -> listOf(false, true).map { push -> dynamicTest("push=$push annotated=$annotated") {
        TestRepository(bare = true).use { origin -> GradleProject().use { project ->
            project.repo.setOrigin(origin)
            project.commit()
            project.repo.makeChanges().commitAndTag("0.0.1", annotated).makeChanges().commit()
            project.run("-Prelease", "tag", *if(push) arrayOf("--push") else emptyArray())
            assertEquals(push, origin.repository.exactRef("refs/tags/0.0.2") != null)
        } }
    } } }

    @Test
    fun nonVersionTagsAreIgnored() = GradleProject().use { project ->
        project.config("tagPattern = Regex(\".*\")")
        project.commit()
        project.repo.makeChanges().commitAndTag("0.0.1").makeChanges().commitAndTag("non-version").makeChanges().commit()
        project.run("-Prelease", "tag")
        assertEquals("0.0.2", project.repo.headTag)
    }
}
