plugins {
    java
}

group = "com.hibernet.flfhmcl"
version = libs.versions.flfSsoBridge.get()

// ---------------------------------------------------------------------------
// 编译依赖：统一取自 testbed/libraries（与运行时完全一致的固定依赖集）。
//
// 覆盖方式（命令行 -P 参数）：
//   -PflfLibrariesDir=<目录>   指定依赖目录，默认 testbed/libraries
//   -PhmclVersion=<版本>      指定编译目标 HMCL，默认见 libs.versions.toml
//   -PhmclJar=<jar 路径>      直接指定 HMCL jar
// ---------------------------------------------------------------------------
val workspaceRoot: File = projectDir.parentFile.parentFile

// 编译目标固定在 HMCL 3.15.3：本模块基于 3.15 的账户 / 设置页 API 编写，
// HMCL 3.16 重构了 OAuthAccount、AccountFactory 等类型，尚未适配。
val hmclVersion: String = providers.gradleProperty("hmclVersion")
    .getOrElse("3.15.3")

val librariesDir: File = providers.gradleProperty("flfLibrariesDir")
    .map { file(it) }
    .getOrElse(workspaceRoot.resolve("testbed/libraries"))

val hmclJar: File = providers.gradleProperty("hmclJar")
    .map { file(it) }
    .getOrElse(workspaceRoot.resolve("testbed/HMCL-$hmclVersion.jar"))

fun library(name: String): File = librariesDir.resolve(name)

val compileLibraries = files(
    library("fabric-loader-${libs.versions.fabricLoader.get()}.jar"),
    library("sponge-mixin-${libs.versions.spongeMixin.get()}.jar"),
    library("javafx-base-${libs.versions.javafx.get()}-win.jar"),
    library("javafx-graphics-${libs.versions.javafx.get()}-win.jar"),
    library("javafx-controls-${libs.versions.javafx.get()}-win.jar"),
    library("log4j-api-${libs.versions.log4j.get()}.jar"),
    library("gson-${libs.versions.gson.get()}.jar"),
    hmclJar,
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
            "Implementation-Title" to "FLF-HiBerNET-SSO-Bridge",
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