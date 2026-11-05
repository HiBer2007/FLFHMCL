plugins {
    java
}

group = "com.hibernet.flfhmcl"
version = libs.versions.flfhmcl.get()

base {
    archivesName = "FLFHMCL"
}

// ---------------------------------------------------------------------------
// 编译依赖：统一取自 testbed/libraries（与运行时完全一致的固定依赖集）。
//
// 覆盖方式（命令行 -P 参数）：
//   -PflfLibrariesDir=<目录>   指定依赖目录，默认 testbed/libraries
// ---------------------------------------------------------------------------
val workspaceRoot: File = projectDir.parentFile

val librariesDir: File = providers.gradleProperty("flfLibrariesDir")
    .map { file(it) }
    .getOrElse(workspaceRoot.resolve("testbed/libraries"))

fun library(name: String): File = librariesDir.resolve(name)

val compileLibraries = files(
    library("fabric-loader-${libs.versions.fabricLoader.get()}.jar"),
    library("sponge-mixin-${libs.versions.spongeMixin.get()}.jar"),
    library("tiny-remapper-${libs.versions.tinyRemapper.get()}.jar"),
    library("mapping-io-${libs.versions.mappingIo.get()}.jar"),
    library("class-tweaker-${libs.versions.fabricTweaker.get()}.jar"),
    library("asm-${libs.versions.asm.get()}.jar"),
    library("asm-tree-${libs.versions.asm.get()}.jar"),
    library("asm-commons-${libs.versions.asm.get()}.jar"),
    library("asm-util-${libs.versions.asm.get()}.jar"),
    library("asm-analysis-${libs.versions.asm.get()}.jar"),
    library("guava-${libs.versions.guava.get()}.jar"),
    library("gson-${libs.versions.gson.get()}.jar"),
    library("javafx-base-${libs.versions.javafx.get()}-win.jar"),
    library("javafx-graphics-${libs.versions.javafx.get()}-win.jar"),
    library("javafx-controls-${libs.versions.javafx.get()}-win.jar"),
    library("lwjgl-${libs.versions.lwjgl.get()}.jar"),
    library("lwjgl-${libs.versions.lwjgl.get()}-natives-windows.jar"),
    library("lwjgl-glfw-${libs.versions.lwjgl.get()}.jar"),
    library("lwjgl-glfw-${libs.versions.lwjgl.get()}-natives-windows.jar"),
    library("lwjgl-opengl-${libs.versions.lwjgl.get()}.jar"),
    library("lwjgl-opengl-${libs.versions.lwjgl.get()}-natives-windows.jar"),
    library("log4j-api-${libs.versions.log4j.get()}.jar"),
    library("log4j-core-${libs.versions.log4j.get()}.jar"),
    library("log4j-slf4j2-impl-${libs.versions.log4j.get()}.jar"),
)

dependencies {
    implementation("com.hibernet:mclhr:0.2.0")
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
    // 把 mclhr 打进 Agent jar，保证 premain 阶段即可直接使用（无需额外 classpath）
    from({
        configurations.runtimeClasspath.get()
            .filter { it.name.startsWith("mclhr-") }
            .map { zipTree(it) }
    })
    manifest {
        attributes(
            "Premain-Class" to "com.hibernet.flfhmcl.agent.FLFAgent",
            "Agent-Class" to "com.hibernet.flfhmcl.agent.FLFAgent",
            "Can-Redefine-Classes" to "true",
            "Can-Retransform-Classes" to "true",
            "Implementation-Title" to "FLFHMCL",
            "Implementation-Version" to project.version,
        )
    }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    exclude("META-INF/*.RSA", "META-INF/*.SF", "META-INF/*.DSA")
    // 旧方案：运行时注入/ASM 拦截，不再随 jar 发布
    exclude("org/jackhuang/hmcl/util/CrashReporter.class")
    exclude("com/hibernet/flfhmcl/crash/CrashInjector.class")
    exclude("com/hibernet/flfhmcl/agent/CrashTransformer.class")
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
