plugins {
    java
}

group = "com.hibernet.flfhmcl"
version = libs.versions.flfTest.get()

// ---------------------------------------------------------------------------
// 编译依赖：统一取自 testbed/libraries（与运行时完全一致的固定依赖集）。
//
// 覆盖方式（命令行 -P 参数）：
//   -PflfLibrariesDir=<目录>   指定依赖目录，默认 testbed/libraries
//   -PhmclVersion=<版本>      指定编译目标 HMCL，默认见 libs.versions.toml
//   -PhmclJar=<jar 路径>      直接指定 HMCL jar
// ---------------------------------------------------------------------------
val workspaceRoot: File = projectDir.parentFile.parentFile

val hmclVersion: String = providers.gradleProperty("hmclVersion")
    .getOrElse(libs.versions.hmcl.get())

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
    library("gson-${libs.versions.gson.get()}.jar"),

    hmclJar,
)

dependencies {
    compileOnly(compileLibraries)
    // 编译期依赖 FLF UI API（组合构建中由 flf-ui-api 工程输出提供）
    compileOnly("com.hibernet.flfhmcl:flf-ui-api:${libs.versions.flfUiApi.get()}")
    compileOnly("com.hibernet.flfhmcl:flf-api:${libs.versions.flfApi.get()}")
    compileOnly("com.hibernet.flfhmcl:flf-api-account:${libs.versions.flfApiAccount.get()}")
    compileOnly("com.hibernet.flfhmcl:flf-api-modpack:${libs.versions.flfApiModpack.get()}")
    compileOnly("com.hibernet.flfhmcl:flf-api-launch:${libs.versions.flfApiLaunch.get()}")
    compileOnly("com.hibernet.flfhmcl:flf-api-download:${libs.versions.flfApiDownload.get()}")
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
            "Implementation-Title" to "FLF-Test-Mod",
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