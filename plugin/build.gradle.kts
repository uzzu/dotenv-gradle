import org.gradle.kotlin.dsl.registering
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    `java-gradle-plugin`
    `maven-publish`
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.gradle.plugin.publish)
}

dependencies {
    compileOnly(gradleApi())
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.junit.vintage.engine)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(gradleTestKit())
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter.api)
    testImplementation(libs.assertk)
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(libs.versions.java.toolchain.get().toInt()))
    }
}

sourceSets {
    getByName("main").java.srcDirs("src/main/kotlin")
    getByName("test").java.srcDirs("src/test/kotlin")
}

tasks {
    compileKotlin {
        compilerOptions.jvmTarget.set(
            JvmTarget.fromTarget(
                JavaVersion.toVersion(libs.versions.java.toolchain.get()).toString()
            )
        )
    }
    compileTestKotlin {
        compilerOptions.jvmTarget.set(
            JvmTarget.fromTarget(
                JavaVersion.toVersion(libs.versions.java.toolchain.get()).toString()
            )
        )
    }
    test {
        useJUnitPlatform()
    }
}

// region publishing

object Artifact {
    const val GroupId = "co.uzzu.dotenv"
    const val ArtifactId = "gradle"
    const val Version = "4.0.0"
}

group = Artifact.GroupId
version = Artifact.Version

publishing {
    publishing {
        repositories {
            mavenLocal()
        }

        publications.create("pluginMaven", MavenPublication::class) {
            artifactId = Artifact.ArtifactId
        }
    }
}

@Suppress("UnstableApiUsage")
gradlePlugin {
    website = "https://github.com/uzzu/dotenv-gradle"
    vcsUrl = "https://github.com/uzzu/dotenv-gradle.git"

    plugins {
        create("dotenv") {
            id = "co.uzzu.dotenv.gradle"
            implementationClass = "co.uzzu.dotenv.gradle.DotEnvPlugin"
            displayName = "Gradle dotenv plugin"
            description = "A converting plugin from dotenv(.env.template, .env) files to Gradle project extension"
            tags = listOf("dotenv")
        }
    }
}

if (env.PUBLISH_PRODUCTION.isPresent) {
    val setPublishingSecrets by tasks.registering {
        description = "Add secret for publishing"
        doLast {
            System.setProperty("gradle.publish.key", env.GRADLE_PUBLISH_KEY.value)
            System.setProperty("gradle.publish.secret", env.GRADLE_PUBLISH_SECRET.value)
        }
    }
    tasks.getByName("publishPlugins").dependsOn(setPublishingSecrets)
}

// endregion
