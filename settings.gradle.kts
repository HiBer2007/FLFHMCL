// =============================================================================
// FLFHMCL 工作区 —— 组合构建（Composite Build）入口
//
// 每个模块都是一个独立可构建的 Gradle 工程：
//   ./gradlew -p agent build
//   ./gradlew -p mods/flf-title build
//
// 组合构建只负责“一条命令全量构建”，模块之间不共享配置，
// 唯一的共享物是工作区级别的 gradle/libs.versions.toml 版本目录。
// =============================================================================

rootProject.name = "flfhmcl-workspace"

// 根构建自动使用 gradle/libs.versions.toml 作为 libs 版本目录
// （installMods 依据当前版本过滤 build/libs 中的产物）。

includeBuild("agent")

includeBuild("mods/flf-title")
includeBuild("mods/flf-api")
includeBuild("mods/flf-api-account")
includeBuild("mods/flf-api-modpack")
includeBuild("mods/flf-api-launch")
includeBuild("mods/flf-api-download")
includeBuild("mods/flf-ui-api")
includeBuild("mods/flf-test")
includeBuild("mods/flf-test-two")
