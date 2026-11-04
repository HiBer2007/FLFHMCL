plugins {
    java
}

group = "com.hibernet.flfhmcl"
version = libs.versions.flfTestTwo.get()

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
    library("log4j-api-${libs.versions.log4j.get()}.jar"),
    library("gson-${libs.versions.gson.get()}.jar"),

    hmclJar,
)

dependencies {
    compileOnly(compileLibraries)
    compileOnly("com.hibernet.flfhmcl:flf-api:${libs.versions.flfApi.get()}")
    compileOnly("com.hibernet.flfhmcl:flf-api-account:${libs.versions.flfApiAccount.get()}")
    compileOnly("com.hibernet.flfhmcl:flf-api-modpack:${libs.versions.flfApiModpack.get()}")
    compileOnly("com.hibernet.flfhmcl:flf-api-launch:${libs.versions.flfApiLaunch.get()}")
    compileOnly("com.hibernet.flfhmcl:flf-api-download:${libs.versions.flfApiDownload.get()}")
    compileOnly("com.hibernet.flfhmcl:flf-ui-api:${libs.versions.flfUiApi.get()}")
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
            "Implementation-Title" to "FLF-Test-Two",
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

val checkCompileLibraries by tasks.registering {
    val required = compileLibraries
    doLast {
        val missing = required.files.filterNot(File::exists)
        if (missing.isNotEmpty()) {
            throw GradleException("缺少编译依赖：\n" + missing.joinToString("\n") { "  - $it" })
        }
    }
}

tasks.compileJava { dependsOn(checkCompileLibraries) }
