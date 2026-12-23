package net.vivin.gradle.versioning

import org.gradle.api.Action

open class SemanticBuildVersioningExtension : SemanticBuildVersionConfiguration() {
    internal val projectConfigurations = mutableMapOf<String, SemanticBuildVersionConfiguration>()

    fun project(path: String, action: Action<SemanticBuildVersionConfiguration>) {
        require(path.startsWith(":") && path != ":") { "Use an absolute subproject path such as :sub; configure the root directly" }
        action.execute(projectConfigurations.getOrPut(path) { SemanticBuildVersionConfiguration() })
    }
}
