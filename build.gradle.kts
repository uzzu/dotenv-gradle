import io.gitlab.arturbosch.detekt.Detekt
import io.gitlab.arturbosch.detekt.report.ReportMergeTask
import kotlin.streams.asSequence
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.Path

plugins {
    base
    alias(libs.plugins.dotenv.gradle)
    alias(libs.plugins.detekt)
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.gradle.plugin.publish) apply false
}

val reportMerge = tasks.register<ReportMergeTask>("reportMerge") {
    output.set(rootProject.layout.buildDirectory.file("reports/detekt/detekt-merged-report.sarif"))
}

detektConfigurationRoot(reportMerge)

subprojects {
    apply(plugin = "io.gitlab.arturbosch.detekt")
    detektConfigurationShared(reportMergeTask = reportMerge)
}

// region detekt configuration

fun Project.detektConfigurationRoot(
    reportMergeTask: TaskProvider<ReportMergeTask>,
) {
    val allKtsFiles = allKtsFiles()
    detektConfigurationShared(
        reportMergeTask = reportMergeTask,
        source = buildList {
            addAll(allKtsFiles)
            addAll(this@detektConfigurationRoot.allBuildSrcKtFiles())
            addAll(this@detektConfigurationRoot.files("src"))
        },
    )
}

fun Project.detektConfigurationShared(
    reportMergeTask: TaskProvider<ReportMergeTask>,
    source: List<Any> = listOf(files("src")),
    detektConfig: File = rootProject.file("./gradle/detekt.yml"),
) {
    detekt {
        buildUponDefaultConfig = true
        config.setFrom(detektConfig)
        this.source.setFrom(source)
        ignoreFailures = false
        debug = false
        parallel = true
    }

    tasks.withType<Detekt>().configureEach {
        finalizedBy(reportMerge)
        reports.sarif.required = true
    }

    reportMergeTask {
        input.from(tasks.withType<Detekt>().map { it.sarifReportFile })
    }
}

fun Path.isInIgnoredDir(root: Path, ignoredDirs: Set<String>): Boolean =
    root.relativize(this).any { it.toString() in ignoredDirs }

fun Project.allBuildSrcKtFiles(): List<Path> {
    val root = rootProject.projectDir.toPath().resolve("buildSrc")
    if (!Files.exists(root)) {
        return emptyList()
    }

    val ignoredDirs = setOf(".git", "build", ".gradle")
    val ktMatcher = FileSystems.getDefault().getPathMatcher("glob:**/*.kt")
    val ktsMatcher = FileSystems.getDefault().getPathMatcher("glob:**/*.kts")
    return Files.walk(root).use { stream ->
        stream
        .asSequence()
        .filter { path ->
            !path.isInIgnoredDir(root, ignoredDirs) &&
            (ktMatcher.matches(path) || ktsMatcher.matches(path))
        }
        .toList()
    }
}

fun Project.allKtsFiles(): List<Path> {
    val ignoredDirs = setOf(".git", "build", ".gradle", "src")
    val root = projectDir.toPath()
    val matcher = FileSystems.getDefault().getPathMatcher("glob:**/*.kts")
    return Files.walk(root).use { stream ->
        stream
        .asSequence()
        .filter { !it.isInIgnoredDir(root, ignoredDirs) && matcher.matches(it) }
        .toList()
    }
}

// endregion
