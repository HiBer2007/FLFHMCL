plugins { java }

group = "com.hibernet"
version = "0.1.1-alpha"

repositories {
    mavenCentral()
    maven { url = uri("https://maven.fabricmc.net/") }
    maven { url = uri("https://repo.spongepowered.org/maven/") }
}

val flVersion = "0.19.3"

dependencies {
    // 仅编译时需要
    compileOnly("net.fabricmc:fabric-loader:${flVersion}")
    compileOnly("net.fabricmc:sponge-mixin:0.17.3+mixin.0.8.7")
    compileOnly("net.fabricmc:tiny-remapper:0.14.0")
    compileOnly("net.fabricmc:mapping-io:0.7.1")
    compileOnly("org.ow2.asm:asm:9.10.1")
    compileOnly("org.ow2.asm:asm-tree:9.10.1")

    // runtimeOnly —— collectLibraries 会复制这些到 libraries/
    runtimeOnly("net.fabricmc:fabric-loader:${flVersion}")
    runtimeOnly("net.fabricmc:sponge-mixin:0.17.3+mixin.0.8.7")
    runtimeOnly("net.fabricmc:tiny-remapper:0.14.0")
    runtimeOnly("net.fabricmc:class-tweaker:0.3.0-beta.2")
    runtimeOnly("net.fabricmc:mapping-io:0.7.1")
    runtimeOnly("org.ow2.asm:asm:9.10.1")
    runtimeOnly("org.ow2.asm:asm-commons:9.10.1")
    runtimeOnly("org.ow2.asm:asm-tree:9.10.1")
    runtimeOnly("org.ow2.asm:asm-util:9.10.1")
    runtimeOnly("org.ow2.asm:asm-analysis:9.10.1")
    runtimeOnly("org.ow2.sat4j:org.ow2.sat4j.core:2.3.6")
    runtimeOnly("org.ow2.sat4j:org.ow2.sat4j.pb:2.3.6")
    runtimeOnly("com.google.guava:guava:33.0.0-jre")
    runtimeOnly("com.google.code.gson:gson:2.10.1")
}

tasks.jar {
    manifest {
        attributes(
            "Premain-Class" to "com.hibernet.flfhmcl.agent.FLFAgent",
            "Agent-Class" to "com.hibernet.flfhmcl.agent.FLFAgent",
            "Can-Redefine-Classes" to "true",
            "Can-Retransform-Classes" to "true",
            "Implementation-Title" to "FLFHMCL",
            "Implementation-Version" to project.version
        )
    }
    // 只打包本项目代码，不含任何依赖
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

tasks.register<Copy>("collectLibraries") {
    description = "Copy all runtime dependencies to libraries/"
    group = "build"
    from(configurations.runtimeClasspath)
    into(layout.buildDirectory.dir("libraries"))
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
}

tasks.build { dependsOn("collectLibraries") }

tasks.processResources { duplicatesStrategy = DuplicatesStrategy.EXCLUDE }

tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}
