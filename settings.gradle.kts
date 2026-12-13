buildscript {
    repositories {
        mavenLocal()
        maven("https://plugins.gradle.org/m2/")
    }
    dependencies {
        classpath("io.alcide:gradle-semantic-build-versioning:4.2.1")
    }
}
plugins {
    id("com.gradle.develocity") version "4.6.2"
}

apply(plugin = "io.alcide.gradle-semantic-build-versioning")

develocity {
    buildScan {
        termsOfUseUrl = "https://gradle.com/help/legal-terms-of-use"
        termsOfUseAgree = "yes"
    }
}

rootProject.name = "gradle-semantic-build-versioning"
