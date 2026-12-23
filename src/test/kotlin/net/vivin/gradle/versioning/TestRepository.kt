package net.vivin.gradle.versioning

import org.eclipse.jgit.api.Git
import org.eclipse.jgit.lib.Constants
import org.eclipse.jgit.lib.Repository
import org.eclipse.jgit.revwalk.RevTag
import org.eclipse.jgit.revwalk.RevWalk
import org.eclipse.jgit.transport.URIish
import org.eclipse.jgit.util.FileUtils
import org.gradle.testfixtures.ProjectBuilder
import java.io.File
import java.nio.file.Files
import java.util.UUID

class TestRepository(val directory: File = Files.createTempDirectory("versioning-test-").toFile(), bare: Boolean = false) : AutoCloseable {
    private val git = Git.init().setDirectory(directory).setBare(bare).setInitialBranch("master").call()
    val repository: Repository = git.repository

    init {
        repository.config.apply {
            setString("user", null, "name", "Batman")
            setString("user", null, "email", "batman@waynemanor.com")
            save()
        }
    }

    fun makeChanges() = apply {
        val name = "file-${UUID.randomUUID()}"
        directory.resolve(name).writeText(UUID.randomUUID().toString())
        add(name)
    }

    fun add(pattern: String) = apply { git.add().addFilepattern(pattern).call() }
    fun commit(message: String = "blah") = apply { git.commit().setAllowEmpty(true).setMessage(message).call() }
    fun tag(name: String, annotated: Boolean = false) = apply { git.tag().setName(name).setAnnotated(annotated).call() }
    fun commitAndTag(name: String, annotated: Boolean = false) = commit().tag(name, annotated)
    fun branch(name: String) = apply { git.branchCreate().setName(name).call() }
    fun checkoutBranch(name: String) = apply { git.checkout().setName(name).call() }
    fun checkout(revision: String) = apply { git.checkout().setName(repository.resolve(revision).name).call() }
    fun merge(target: String) = apply { git.merge().include(repository.resolve(target)).call() }
    fun setOrigin(origin: TestRepository) = apply {
        git.remoteAdd().setName("origin").setUri(URIish(origin.repository.directory.toURI().toURL())).call()
    }

    val headTag: String get() = git.describe().setTarget(repository.resolve(Constants.HEAD)).setTags(true).call()
    val headTagAnnotated: Boolean get() = RevWalk(repository).use { it.parseAny(repository.resolve(headTag)) is RevTag }
    val headTagMessage: String? get() = RevWalk(repository).use { (it.parseAny(repository.resolve(headTag)) as? RevTag)?.fullMessage }

    fun version(snapshot: Boolean = true) = SemanticBuildVersion(ProjectBuilder.builder().withProjectDir(directory).build()).apply {
        config = SemanticBuildVersionConfiguration()
        this.snapshot = snapshot
    }

    override fun close() {
        git.close()
        FileUtils.delete(directory, FileUtils.RECURSIVE or FileUtils.RETRY or FileUtils.SKIP_MISSING)
    }
}
