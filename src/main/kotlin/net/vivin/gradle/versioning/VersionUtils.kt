package net.vivin.gradle.versioning

import org.eclipse.jgit.api.Git
import org.eclipse.jgit.api.errors.GitAPIException
import org.eclipse.jgit.lib.Constants
import org.eclipse.jgit.lib.Repository
import org.eclipse.jgit.revwalk.RevCommit
import org.eclipse.jgit.revwalk.RevWalk
import org.eclipse.jgit.storage.file.FileRepositoryBuilder
import org.gradle.tooling.BuildException
import java.io.File
import java.io.IOException
import java.util.regex.Pattern

/**
 * Created on 1/11/17 at 2:43 PM
 * @author vivin
 */
// open, so that Spock can mock it
open class VersionUtils(private val version: SemanticBuildVersion, workingDirectory: File) {

    private val repository: Repository

    private var tags: Set<String>? = null
    private var versionByTag: Map<String, String>? = null
    private var messages: MutableList<String>? = null
    private var latest: String? = null

    init {
        try {
            val builder = FileRepositoryBuilder()
                .setWorkTree(workingDirectory)
                .findGitDir(workingDirectory)

            val gitDir = builder.gitDir ?: throw BuildException("Unable to find Git repository", null)

            if(gitDir.parentFile.absolutePath != workingDirectory.absolutePath) {
                builder.setWorkTree(gitDir.parentFile)
            }

            repository = builder.build()

        } catch(e: IOException) {
            throw BuildException("Unable to find Git repository: ${e.message}", e)
        }
    }

    open fun determineVersion(): String {
        prefillState()

        val config = version.config

        if(version.newPreRelease && version.promoteToRelease) {
            throw BuildException("Creating a new pre-release while also promoting a pre-release is not supported", null)
        }

        if(version.bump != null && version.promoteToRelease) {
            throw BuildException("Bumping any component while also promoting a pre-release is not supported", null)
        }

        if((version.bump == VersionComponent.PRE_RELEASE) && version.newPreRelease) {
            throw BuildException("Bumping pre-release component while also creating a new pre-release is not supported", null)
        }

        if(version.newPreRelease && config.preRelease == null) {
            throw BuildException("Cannot create a new pre-release version if a preRelease configuration is not specified", null)
        }

        if((version.bump == VersionComponent.PRE_RELEASE) && config.preRelease == null) {
            throw BuildException("Cannot bump pre-release identifier if a preRelease configuration is not specified", null)
        }

        if(!version.snapshot && hasUncommittedChanges()) {
            throw BuildException("Cannot create a release version when there are uncommitted changes", null)
        }

        var result: String

        val versionByTag = versionByTag!!
        if(versionByTag.isEmpty()) {
            // This means that we didn't find any tags (taking into account filtering as well) and so we have to use
            // the starting version.

            // We cannot always increment the starting version here. We have to make sure that doing so does not end
            // up skipping a version series or a point-release. The method we are calling here will ensure that we
            // bump only if it is necessary
            result = determineIncrementedVersionFromStartingVersion()

            if(version.newPreRelease) {
                result = "$result-${config.preRelease!!.startingVersion}"
            }
        } else {
            val headTag = getLatestTagOnReference(Constants.HEAD)
            if(hasUncommittedChanges() || headTag == null) {
                result = determineIncrementedVersionFromTags()
                if(version.newPreRelease) {
                    // We don't have to worry about the version already having a pre-release identifier because it is
                    // not possible to create a new pre-release version when also bumping the pre-release version.

                    result = "$result-${config.preRelease!!.startingVersion}"
                }
            } else {
                if(!version.forceVersion && (version.bump != null || version.newPreRelease || version.promoteToRelease)) {
                    throw BuildException("Cannot bump the version, create a new pre-release version, or promote a pre-release version because HEAD is currently pointing to a tag that identifies an existing version. To be able to create a new version, you must make changes, or use the forceVersion property", null)
                }

                version.snapshot = false
                val headVersion = TAG_PREFIX_PATTERN.matcher(headTag).replaceFirst("")
                return if(version.forceVersion) incrementVersion(headVersion) else headVersion
            }
        }

        if(version.snapshot) {
            result = "$result-${config.snapshotSuffix}"
        } else if(versionByTag.containsValue(result)) {
            throw BuildException("Determined version '$result' already exists on another commit in the repository at '${repository.directory}'.\nCheck your configuration to ensure that you haven't forgotten to filter out certain tags or versions. You may also be bumping the wrong component; if so, bump the component that will give you the intended version, or manually create a tag with the intended version on the commit to be released.", null)
        } else if(filterTags(listOf("${config.tagPrefix}$result")).isEmpty()) {
            throw BuildException("Determined tag '${config.tagPrefix}$result' is filtered out by your configuration; this is not supported.\nCheck your filtering and tag-prefix configuration. You may also be bumping the wrong component; if so, bump the component that will give you the intended version, or manually create a tag with the intended version on the commit to be released.", null)
        }

        return result
    }

    private fun determineIncrementedVersionFromStartingVersion(): String {
        if(version.bump == null) {
            version.bump = VersionComponent.PATCH
        }

        val latest = version.config.startingVersion
        val (major, minor, patch) = latest.split('.', limit = 3).map { it.toInt() }

        val increment = when(version.bump) {
            VersionComponent.MAJOR -> major == 0 || minor != 0 || patch != 0
            VersionComponent.MINOR -> (major == 0 && minor == 0) || patch != 0
            VersionComponent.PATCH -> major == 0 && minor == 0 && patch == 0
            // starting version never contains pre-release identifiers
            VersionComponent.PRE_RELEASE -> throw BuildException("Cannot bump pre-release because the latest version is not a pre-release version. To create a new pre-release version, use newPreRelease instead", null)
            else -> false
        }

        return if(increment) incrementVersion(latest) else latest
    }

    private fun determineIncrementedVersionFromTags(): String {
        val latestVersion = latest!!

        // If bump is not specified, we need to figure out what to bump
        if(version.bump == null) {
            version.bump = when {
                // We are promoting a pre-release to release, so nothing to bump
                version.promoteToRelease -> VersionComponent.NONE
                // If latest version is not a pre-release or if we are making a new pre-release, then bump patch
                !PRE_RELEASE_PATTERN.matcher(latestVersion).find() || version.newPreRelease -> VersionComponent.PATCH
                // Looks like the latest version is a pre-release version, but we can't bump it because we don't have
                // a config that tells us how to do it
                version.config.preRelease == null -> throw BuildException("Cannot bump version because the latest version is '$latestVersion', which contains pre-release identifiers. However, no preRelease configuration has been specified", null)
                else -> VersionComponent.PRE_RELEASE
            }
        }

        return incrementVersion(latestVersion)
    }

    open val latestVersion: String?
        get() {
            prefillState()
            return latest
        }

    open val autobumpMessages: List<String>
        get() {
            prefillState()
            return messages.orEmpty()
        }

    open fun hasUncommittedChanges(): Boolean {
        try {
            return Git(repository)
                .status().call()
                .hasUncommittedChanges()
        } catch(e: GitAPIException) {
            throw BuildException("Unexpected error while determining repository status: ${e.message}", e)
        }
    }

    /**
     * @return the latest sem-ver tag that is pointing to the given argument and not filtered
     */
    private fun getLatestTagOnReference(revstr: String): String? {
        try {
            val commit = repository.resolve(revstr)
            return tags!!.filter { repository.resolve("$it^{commit}") == commit }.maxWithOrNull(VERSION_COMPARATOR)
        } catch(e: IOException) {
            throw BuildException("Unexpected error while determining tag: ${e.message}", e)
        }
    }

    private fun incrementVersion(baseVersion: String): String {
        val components = baseVersion.split(Regex("[.-]"), 4)
        val latest = SemanticVersion(
            components[VersionComponent.MAJOR.index].toInt(),
            components[VersionComponent.MINOR.index].toInt(),
            components[VersionComponent.PATCH.index].toInt()
        )

        when(version.bump) {
            VersionComponent.MAJOR -> latest.bumpMajor()
            VersionComponent.MINOR -> latest.bumpMinor()
            VersionComponent.PATCH -> latest.bumpPatch()
            VersionComponent.PRE_RELEASE -> {
                if(!PRE_RELEASE_PATTERN.matcher(baseVersion).find()) {
                    throw BuildException("Cannot bump pre-release because the latest version is not a pre-release version. To create a new pre-release version, use newPreRelease instead", null)
                }

                val latestPreRelease = baseVersion.substringAfter('-')
                val nextPreRelease = version.config.preRelease!!.bump!!.dehydrate().call(latestPreRelease)?.toString()

                if(!isValidPreReleasePart(nextPreRelease)) {
                    throw BuildException("Bumped pre-release version '$nextPreRelease' is not a valid pre-release version. Identifiers must comprise only ASCII alphanumerics and hyphen, and numeric identifiers must not include leading zeroes", null)
                }

                return "$latest-$nextPreRelease"
            }
            else -> {}
        }

        return latest.toString()
    }

    private fun prefillState() {
        if(tags != null) {
            return
        }

        try {
            val tags = filterTags(repository.refDatabase.getRefsByPrefix(Constants.R_TAGS)
                .map { it.name.substring(Constants.R_TAGS.length) }).toCollection(LinkedHashSet())
            this.tags = tags
            val versionByTag = tags.associateWith { TAG_PREFIX_PATTERN.matcher(it).replaceFirst("") }
            this.versionByTag = versionByTag
            // While we are going through the commits, we will also collect the messages if autobump is enabled
            val messages = if(version.config.autobump.isEnabled) mutableListOf<String>() else null
            this.messages = messages

            val headCommit = repository.resolve(Constants.HEAD)
                ?: return // If there is no HEAD, we are done

            val revWalk = RevWalk(repository)

            val nearestAncestorTags = LinkedHashSet<String>()
            val investigatedReferences = HashSet<RevCommit>()

            // This is a depth-first traversal; references is the frontier set (stack)
            val references = mutableListOf(revWalk.parseCommit(headCommit))

            val latestTag = tags.maxWithOrNull(VERSION_COMPARATOR)

            while(references.isNotEmpty()) {
                val reference = references.removeAt(references.lastIndex)
                if(!investigatedReferences.add(reference)) {
                    // skip parents added multiple times before being investigated for the first time
                    continue
                }

                val tag = getLatestTagOnReference(reference.name)
                if(tag != null) {
                    nearestAncestorTags += tag
                    if(tag == latestTag && messages == null) {
                        // latest known tag found on a parent & no autobump - no need to search further
                        break
                    }
                } else {
                    val commit = revWalk.parseCommit(reference.id)
                    messages?.add(commit.fullMessage)

                    references += commit.parents.filter { it !in investigatedReferences }
                }
            }

            latest = nearestAncestorTags.map { versionByTag.getValue(it) }.maxWithOrNull(VERSION_COMPARATOR)

        } catch(e: IOException) {
            throw BuildException("Unexpected error while parsing HEAD commit: ${e.message}", e)
        }
    }

    private fun filterTags(tags: List<String>): List<String> {
        val config = version.config

        return tags
            .filter { config.tagPattern.matcher(it).find() }
            .filter { VERSION_PATTERN.matcher(it).matches() }
            .filter { config.matching == null || config.matching!!.toPattern().matcher(it).find() }
            .filter { config.preRelease == null || !PRE_RELEASE_PATTERN.matcher(it).find() || config.preRelease!!.getPattern().matcher(it).find() }
    }

    open fun cleanup() {
        tags = null
        versionByTag = null
        messages = null
        latest = null
    }

    companion object {
        private val PRE_RELEASE_PART_REGEX = Regex("(?!-)(?:(?:[1-9]\\d*+|\\p{Alpha}|[\\p{Alnum}-]*[\\p{Alpha}-][\\p{Alnum}-]*+)(?<!-)(?:\\.(?![$-])|$)?+)++")
        private val PRE_RELEASE_PATTERN = Pattern.compile("\\d++\\.\\d++\\.\\d++-[\\p{Alnum}.-]++")
        private val VERSION_PATTERN = Pattern.compile(".*\\d++\\.\\d++\\.\\d++.*")
        private val TAG_PREFIX_PATTERN = Pattern.compile("^(?!\\d++\\.\\d++\\.\\d)(?:.(?!\\d++\\.\\d++\\.\\d))*.")
        private val VERSION_COMPARATOR = VersionComparator()

        @JvmStatic
        fun isValidPreReleasePart(preReleasePart: String?) = preReleasePart != null && preReleasePart.matches(PRE_RELEASE_PART_REGEX)
    }
}
