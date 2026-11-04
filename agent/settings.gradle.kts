// 模块级设置：仅指定工程名并导入工作区统一版本目录。
rootProject.name = "FLFHMCL"

// mclhr 以独立仓库作为子模块引入；组合构建让依赖直接指向源码工程。
includeBuild("../third_party/mclhr")

dependencyResolutionManagement {
    versionCatalogs {
        create("libs") {
            from(files("../gradle/libs.versions.toml"))
        }
    }
}
