// 模块级设置：仅指定工程名并导入工作区统一版本目录。
rootProject.name = "flf-hibernet-sso"

dependencyResolutionManagement {
    versionCatalogs {
        create("libs") {
            from(files("../../gradle/libs.versions.toml"))
        }
    }
}
