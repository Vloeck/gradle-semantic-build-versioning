// This build versions itself with the last release published under the old io.alcide ID;
// switch to de.vloeck.gradle-semantic-build-versioning once a release under the new ID exists.
buildscript {
    repositories {
        gradlePluginPortal()
    }
}
plugins {
    id("com.gradle.develocity") version "4.6.2"
    id("de.vloeck.gradle-semantic-build-versioning") version "5.0.0"
}

develocity {
    buildScan {
        termsOfUseUrl = "https://gradle.com/help/legal-terms-of-use"
        termsOfUseAgree = "yes"
    }
}

rootProject.name = "gradle-semantic-build-versioning"

semanticBuildVersioning {
    startingVersion = "6.0.0"
}
