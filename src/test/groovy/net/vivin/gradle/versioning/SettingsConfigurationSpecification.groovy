package net.vivin.gradle.versioning

import net.vivin.gradle.versioning.spock.extensions.gradle.ProjectDirProvider
import org.gradle.testkit.runner.GradleRunner
import spock.lang.Specification
import spock.lang.Title

@Title('Settings Configuration Specification')
class SettingsConfigurationSpecification extends Specification {
    private TestRepository testRepository
    @ProjectDirProvider({ testRepository })
    private GradleRunner gradleRunner

    def 'root project can be configured in settings.gradle.kts'() {
        given:
        new File(gradleRunner.projectDir, 'semantic-build-versioning.gradle').delete()
        new File(gradleRunner.projectDir, 'settings.gradle').delete()
        def pluginClasspath = getClass().getResource('/plugin-classpath.txt')
            .readLines()
            .collect { "\"${it.replace('\\', '/')}\"" }
            .join(', ')
        new File(gradleRunner.projectDir, 'settings.gradle.kts').text = """
            buildscript {
                dependencies {
                    classpath(files($pluginClasspath))
                }
            }

            apply(plugin = "io.alcide.gradle-semantic-build-versioning")

            configure<net.vivin.gradle.versioning.SemanticBuildVersionConfiguration> {
                startingVersion = "1.1.0"
                tagPrefix = "v"
                preRelease {
                    startingVersion = "alpha.0"
                    bump { "alpha." + (it.substringAfter('.').toInt() + 1) }
                }
            }
        """.stripIndent()

        and:
        testRepository
            .makeChanges()
            .commitAndTag('v1.1.0-alpha.0')
            .makeChanges()

        when:
        def buildResult = gradleRunner.withArguments('-q', 'printVersion').build()

        then:
        buildResult.output.trim() == '1.1.0-alpha.1-SNAPSHOT'
    }

    def 'root project can be configured in settings.gradle'() {
        given:
        new File(gradleRunner.projectDir, 'semantic-build-versioning.gradle').delete()
        new File(gradleRunner.projectDir, 'settings.gradle') << '''
            semanticBuildVersioning {
                startingVersion = '1.1.0'
                preRelease {
                    startingVersion = 'alpha.0'
                    bump = { 'alpha.' + (((it - 'alpha.') as int) + 1) }
                }
            }
        '''.stripIndent()

        and:
        testRepository
            .makeChanges()
            .commitAndTag('1.1.0-alpha.0')
            .makeChanges()

        when:
        def buildResult = gradleRunner.withArguments('-q', 'printVersion').build()

        then:
        buildResult.output.trim() == '1.1.0-alpha.1-SNAPSHOT'
    }

    def 'configuring the root project in settings and with a file causes build to fail'() {
        given:
        new File(gradleRunner.projectDir, 'settings.gradle') << '''
            semanticBuildVersioning {
                startingVersion = '1.1.0'
            }
        '''.stripIndent()

        when:
        def buildResult = gradleRunner.buildAndFail()

        then:
        buildResult.output.contains 'The root project is configured both by the semanticBuildVersioning block in the settings script'
    }
}
