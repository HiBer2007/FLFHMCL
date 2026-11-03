// 模块级设置：仅指定工程名并导入工作区统一版本目录。
rootProject.name = "flf-test"

dependencyResolutionManagement {
    versionCatalogs {
        create("libs") {
            from(files("../../gradle/libs.versions.toml"))
        }
    }
}
includeBuild("../flf-ui-api") {
    dependencySubstitution {
        substitute(module("com.hibernet.flfhmcl:flf-ui-api")).using(project(":"))
    }
}