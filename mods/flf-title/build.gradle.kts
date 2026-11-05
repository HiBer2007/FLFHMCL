plugins {
    java
}

group = "com.hibernet.flfhmcl"
version = libs.versions.flfTitle.get()

// ---------------------------------------------------------------------------
// 编译依赖：仅 JavaFX + Fabric Loader。
// flf-title 不引用任何 HMCL 类，因此不需要按 HMCL 版本编译。
// ---------------------------------------------------------------------------
val workspaceRoot: File = projectDir.parentFile.parentFile

val librariesDir: File = providers.gradleProperty("flfLibrariesDir")
    .map { file(it) }
    .getOrElse(workspaceRoot.resolve("testbed/libraries"))

fun library(name: String): File = librariesDir.resolve(name)

val compileLibraries = files(
    library("fabric-loader-${libs.versions.fabricLoader.get()}.jar"),
    library("sponge-mixin-${libs.versions.spongeMixin.get()}.jar"),
    library("javafx-base-${libs.versions.javafx.get()}-win.jar"),
    library("javafx-graphics-${libs.versions.javafx.get()}-win.jar"),
    library("javafx-controls-${libs.versions.javafx.get()}-win.jar"),
)

dependencies {
    compileOnly(compileLibraries)

}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release = 17
}

tasks.jar {
    manifest {
        attributes(
            "Implementation-Title" to "FLF-Title-Mod",
            "Implementation-Version" to project.version,
        )
    }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    exclude("META-INF/*.RSA", "META-INF/*.SF", "META-INF/*.DSA")
}

tasks.processResources {
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    val modVersion = project.version.toString()
    inputs.property("modVersion", modVersion)
    filesMatching("fabric.mod.json") {
        expand("version" to modVersion)
    }
}

/** 编译前检查依赖是否齐备，缺失时给出可操作提示。 */
val checkCompileLibraries by tasks.registering {
    val required = compileLibraries
    doLast {
        val missing = required.files.filterNot(File::exists)
        if (missing.isNotEmpty()) {
            throw GradleException(
                buildString {
                    appendLine("缺少编译依赖：")
                    missing.forEach { appendLine("  - $it") }
                    appendLine("请确认 testbed/ 运行环境完整，或用 -PflfLibrariesDir=<目录> 指定依赖目录。")
                }
            )
        }
    }
}

tasks.compileJava { dependsOn(checkCompileLibraries) }