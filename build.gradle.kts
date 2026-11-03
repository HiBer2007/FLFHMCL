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
val modBuilds = listOf(
    "flf-title",
    "flf-ui-api",
    "flf-test",
    "flf-hibernet-sso",
    "flf-sso-bridge",
    "flf-modern-syn",
)

fun includedTask(build: String, task: String) = gradle.includedBuild(build).task(":$task")

/** 模块目录名 → 版本目录中的版本键 */
val modVersionKeys = mapOf(
    "flf-title" to "flfTitle",
    "flf-ui-api" to "flfUiApi",
    "flf-test" to "flfTest",
    "flf-hibernet-sso" to "flfHibernetSso",
    "flf-sso-bridge" to "flfSsoBridge",
    "flf-modern-syn" to "flfModernSyn",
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
    dependsOn(modBuilds.map { includedTask(it, "build") })
}

// ui-api 是 flf-test 的编译依赖，先单独构建，避免组合构建中的顺序问题。
tasks.register("buildUiApi") {
    group = "build"
    description = "构建 FLF UI API（其它 mod 的编译依赖）"
    dependsOn(includedTask("flf-ui-api", "build"))
}

tasks.register("buildModsAfterUiApi") {
    group = "build"
    description = "先构建 flf-ui-api，再构建其余 mods"
    dependsOn("buildUiApi")
    dependsOn(modBuilds.filter { it != "flf-ui-api" }.map { includedTask(it, "build") })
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
    description = "构建 agent 并复制 FLFHMCL-*.jar 到 testbed/"
    dependsOn("buildAgent")
    from(layout.projectDirectory.dir("agent/build/libs")) {
        include("FLFHMCL-*.jar")
    }
    into(layout.projectDirectory.dir("testbed"))
}

tasks.register<Copy>("installMods") {
    group = "flfhmcl"
    description = "构建全部 mods 并同步到 testbed/mods（同步前清空旧 jar，避免重复 mod id）"
    dependsOn("buildModsAfterUiApi")

    val target = layout.projectDirectory.dir("testbed/mods")
    into(target)

    doFirst {
        // Fabric 会同时加载 mods/ 下所有 jar；旧版本残留会造成重复 mod id。
        delete(fileTree(target) { include("*.jar") })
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
