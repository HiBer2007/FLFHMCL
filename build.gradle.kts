import org.gradle.api.artifacts.VersionCatalogsExtension

// =============================================================================
// FLFHMCL 工作区根构建（Composite Build）
//
// 本构建不做具体编译，只负责编排：
//   各模块（agent / mods/*）都是独立的 Gradle 构建，本文件只把它们组合起来，
//   提供一条命令全量构建、产物同步到测试环境的入口。
//
// 常用命令：
//   ./gradlew buildAll      构建 agent + 全部 mods
//   ./gradlew buildAgent    只构建 agent
//   ./gradlew buildMods     只构建 mods
//   ./gradlew installMods   构建 mods 并同步到 testbed/mods
//   ./gradlew installAgent  构建 agent 并同步到 testbed/
//   ./gradlew cleanAll      清理全部模块
// =============================================================================

plugins {
    base
}

/** 工作区内所有纳入组合构建的模块（名称 = includeBuild 的目录名）。 */
val agentBuild = "agent"
val apiCoreBuild = "flf-api"
val domainApiBuilds = listOf("flf-api-account", "flf-api-modpack", "flf-api-launch", "flf-api-download")
val uiApiBuild = "flf-ui-api"

val modBuilds = listOf(
    "flf-title",
    apiCoreBuild,
    *domainApiBuilds.toTypedArray(),
    uiApiBuild,
    "flf-test",
    "flf-test-two",
)

fun includedTask(build: String, task: String) = gradle.includedBuild(build).task(":$task")

/** 模块目录名 → 版本目录中的版本键 */
val modVersionKeys = mapOf(
    "flf-title" to "flfTitle",
    "flf-api" to "flfApi",
    "flf-api-account" to "flfApiAccount",
    "flf-api-modpack" to "flfApiModpack",
    "flf-api-launch" to "flfApiLaunch",
    "flf-api-download" to "flfApiDownload",
    "flf-ui-api" to "flfUiApi",
    "flf-test" to "flfTest",
    "flf-test-two" to "flfTestTwo",
)

val versionCatalog = extensions.getByType<VersionCatalogsExtension>().named("libs")

fun modVersion(mod: String): String = versionCatalog
    .findVersion(modVersionKeys.getValue(mod))
    .orElseThrow { IllegalStateException("版本目录中缺少 $mod 的版本键") }
    .requiredVersion

tasks.register("buildAgent") {
    group = "build"
    description = "构建 FLFHMCL Agent"
    dependsOn(includedTask(agentBuild, "build"))
}

tasks.register("buildMods") {
    group = "build"
    description = "构建全部 Fabric mods"
    dependsOn("buildModsAfterUiApi")
}

// flf-api 是所有 API 模块的编译依赖，必须先构建。
tasks.register("buildApiCore") {
    group = "build"
    description = "构建 flf-api 核心（事件总线 + 注册表）"
    dependsOn(includedTask(apiCoreBuild, "build"))
}

tasks.register("buildDomainApis") {
    group = "build"
    description = "构建各领域 API jar"
    dependsOn("buildApiCore")
    dependsOn(domainApiBuilds.map { includedTask(it, "build") })
}

// flf-ui-api 依赖 flf-api，且是 flf-test 的编译依赖。
tasks.register("buildUiApi") {
    group = "build"
    description = "构建 FLF UI API（其它 mod 的编译依赖）"
    dependsOn("buildApiCore")
    dependsOn(includedTask(uiApiBuild, "build"))
}

tasks.register("buildModsAfterUiApi") {
    group = "build"
    description = "按依赖顺序构建全部 mods"
    dependsOn("buildDomainApis")
    dependsOn("buildUiApi")
    dependsOn(listOf("flf-title", "flf-test", "flf-test-two").map { includedTask(it, "build") })
}

tasks.register("buildAll") {
    group = "build"
    description = "构建工作区全部模块（agent + 全部 mods）"
    dependsOn("buildAgent")
    dependsOn("buildModsAfterUiApi")
}

tasks.register("cleanAll") {
    group = "build"
    description = "清理工作区全部模块"
    dependsOn(
        includedTask(agentBuild, "clean"),
        *modBuilds.map { includedTask(it, "clean") }.toTypedArray(),
    )
}

// ---------------------------------------------------------------------------
// 测试环境同步
// ---------------------------------------------------------------------------

tasks.register<Copy>("installAgent") {
    group = "flfhmcl"
    description = "构建 agent 并复制 FLFHMCL-*.jar 到 testbed/runtime/agents"
    dependsOn("buildAgent")
    from(layout.projectDirectory.dir("agent/build/libs")) {
        include("FLFHMCL-*.jar")
    }
    into(layout.projectDirectory.dir("testbed/runtime/agents"))
}

tasks.register<Copy>("installMods") {
    group = "flfhmcl"
    description = "构建全部 mods 并同步到 testbed/mods（同步前清空旧 jar，避免重复 mod id）"
    dependsOn("buildModsAfterUiApi")

    val target = layout.projectDirectory.dir("testbed/mods")
    into(target)

    doFirst {
        // 只清理本仓库负责的模块产物；extensions/ 下的独立业务模组 jar 由各自的仓库自行部署，
        // 这里不能一把梭删掉，否则每次 installMods 都会把别人部署的 mod 清空。
        modBuilds.forEach { mod ->
            delete(fileTree(target) { include("$mod-*.jar") })
        }
    }

    // 只同步当前版本产物：build/libs 里可能残留旧版本 jar，混进 testbed/mods 会导致重复 mod id。
    modBuilds.forEach { mod ->
        val archive = "$mod-${modVersion(mod)}.jar"
        val libsDir = layout.projectDirectory.dir("mods/$mod/build/libs")

        doFirst {
            delete(fileTree(libsDir) {
                include("$mod-*.jar")
                exclude(archive)
                exclude("*-sources.jar", "*-javadoc.jar")
            })
        }

        from(libsDir) {
            include(archive)
        }
    }
}

tasks.register("installAll") {
    group = "flfhmcl"
    description = "构建并按顺序把 agent + mods 同步进 testbed"
    dependsOn("installAgent")
    dependsOn("installMods")
}
