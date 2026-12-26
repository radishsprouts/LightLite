// Fabric (26.1+ 非難読化) クライアント MOD
import java.util.Properties

plugins {
    `java`
    id("net.fabricmc.fabric-loom") version "1.18.2"
}

val localProps = file("gradle.properties")
if (localProps.exists()) {
    val props = Properties()
    localProps.reader(Charsets.UTF_8).use { props.load(it) }
    for (name in props.stringPropertyNames()) {
        project.extensions.extraProperties.set(name.trim('\uFEFF'), props.getProperty(name))
    }
}

sc.constants["fabric"] = true
sc.constants["neoforge"] = false
sc.constants["forge"] = false

val minecraftVersion: String = sc.current.version
val javaVer = 25

base.archivesName.set("lightlite")
version = "${rootProject.version}+$minecraftVersion-fabric"

repositories {
    mavenCentral()
    maven("https://maven.terraformersmc.com/releases") {
        name = "Terraformers"
        content { includeGroup("com.terraformersmc") }
    }
}

// src/gametest: 実際のクライアントを起動する client gametest（`:<構成>:runClientGameTest` で動かす）。
// Fabric API の client gametest API を使うため、Fabric 版の 26.1+ だけで有効にする
fabricApi {
    configureTests {
        createSourceSet = true
        modId = "lightlite-test"
        enableGameTests = false
        enableClientGameTests = true
        eula = true
    }
}

dependencies {
    fun fapi(vararg modules: String) {
        for (it in modules) implementation(fabricApi.module(it, project.property("fabric_api_version").toString()))
    }

    minecraft("com.mojang:minecraft:$minecraftVersion")
    implementation("net.fabricmc:fabric-loader:${providers.gradleProperty("loader_version").get()}")
    fapi(
        "fabric-api-base",
        "fabric-lifecycle-events-v1",
        "fabric-rendering-v1",
        "fabric-key-mapping-api-v1",
        "fabric-command-api-v2",
    )

    // Other overlay mods for benchmarks: bench-mods/<mc version>/<target>/*.jar (not committed)
    providers.gradleProperty("lightliteBench").orNull?.let { target ->
        "gametestRuntimeOnly"(fileTree(rootProject.file("bench-mods/$minecraftVersion/$target")) { include("*.jar") })
    }

    // Shader compatibility test: Iris and Sodium from bench-mods/<mc version>/iris/ (not committed)
    if (providers.gradleProperty("lightliteIris").isPresent) {
        "gametestRuntimeOnly"(fileTree(rootProject.file("bench-mods/$minecraftVersion/iris")) { include("*.jar") })
    }

    // Client gametests run with the full Fabric API
    "gametestImplementation"("net.fabricmc.fabric-api:fabric-api:${project.property("fabric_api_version")}")

    // Optional integration; not bundled
    compileOnly("com.terraformersmc:modmenu:${project.property("modmenu_version")}") { isTransitive = false }
}

loom {
    mods {
        register("lightlite") { sourceSet(sourceSets.main.get()) }
    }
    runConfigs.all {
        preferGradleTask = true
        generateRunConfig = true
        runDirectory = rootProject.file("run")
    }
}

java {
    withSourcesJar()
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(javaVer))
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(javaVer)
    options.encoding = "UTF-8"
}

tasks.withType<JavaExec>().matching { it.name == "runClient" }.configureEach {
    javaLauncher.set(javaToolchains.launcherFor {
        languageVersion.set(JavaLanguageVersion.of(javaVer))
    })
}

// ./gradlew :<構成>:runClientGameTest -PlightliteIris  (overlay with a shader pack; needs bench-mods/<mc>/iris/)
// ./gradlew :<構成>:runClientGameTest -PlightliteBench=<target> [-PlightliteBenchRange=64] [-PlightliteBenchMode=cross] [-PlightliteBenchScenario=static|move|edit]
tasks.named<JavaExec>("runClientGameTest") {
    val bench = providers.gradleProperty("lightliteBench")
    val range = providers.gradleProperty("lightliteBenchRange")
    val jfr = providers.gradleProperty("lightliteBenchJfr")
    val mode = providers.gradleProperty("lightliteBenchMode")
    val scenario = providers.gradleProperty("lightliteBenchScenario")
    val iris = providers.gradleProperty("lightliteIris")
    inputs.property("lightliteBench", bench.orElse(""))
    inputs.property("lightliteIris", iris.orElse(""))
    val out = rootProject.layout.buildDirectory.file("bench/results.jsonl").get().asFile.absolutePath
    doFirst {
        systemProperty("lightlite.bench.out", out)
        if (bench.isPresent) systemProperty("lightlite.bench", bench.get())
        if (range.isPresent) systemProperty("lightlite.bench.range", range.get())
        if (mode.isPresent) systemProperty("lightlite.bench.mode", mode.get())
        if (scenario.isPresent) systemProperty("lightlite.bench.scenario", scenario.get())
        if (iris.isPresent) systemProperty("lightlite.iris", "true")
        if (jfr.isPresent) jvmArgs("-XX:StartFlightRecording=filename=${jfr.get()},settings=profile")
    }
}

tasks.processResources {
    filteringCharset = "UTF-8"
    exclude("META-INF/mods.toml", "META-INF/neoforge.mods.toml")
    val props = mapOf(
        "version" to rootProject.version.toString(),
        // Fabric の `~x.y.z` は「>=x.y.z かつ次のマイナー未満」
        "minecraft" to "~$minecraftVersion",
        "loader" to providers.gradleProperty("loader_version").get(),
        "java" to javaVer.toString()
    )
    props.forEach { (key, value) -> inputs.property(key, value) }
    filesMatching("fabric.mod.json") {
        expand(props)
    }
    val mixinJava = "JAVA_$javaVer"
    filesMatching("*.mixins.json") {
        expand("java" to mixinJava)
    }

    // Mixin のクラス一覧は版で変わる（RenderTypeInvoker と LevelRendererMixin は 1.21.11 以降だけ）。
    // 存在しないクラスを並べると起動時に落ちるので、展開後の JSON を書き換える
    val mixinClients = mutableListOf("ClientChunkCacheMixin", "ClientLevelMixin")
    if (sc.eval(minecraftVersion, ">=1.21.11")) {
        mixinClients += "RenderTypeInvoker"
    }
    inputs.property("mixin_clients", mixinClients)
    doLast {
        val file = File(destinationDir, "lightlite.mixins.json")
        val text = file.readText(Charsets.UTF_8)
        val list = mixinClients.joinToString(", ") { "\"$it\"" }
        file.writeText(text.replace(Regex("\"client\"\\s*:\\s*\\[[^]]*]"), "\"client\": [$list]"), Charsets.UTF_8)
    }
}
