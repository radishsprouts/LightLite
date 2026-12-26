// Fabric (1.18.2〜1.21.11 難読化・Mojang公式マッピング) クライアント MOD
import java.util.Properties

plugins {
    `java`
    id("net.fabricmc.fabric-loom-remap") version "1.18.2"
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
// Mojang は Minecraft 1.20.5 以降で Java 21 を配るので、それに合わせる（1.20.1 以前は 17）
val javaVer = if (sc.eval(minecraftVersion, ">=1.20.5")) 21 else 17

base.archivesName.set("lightlite")
version = "${rootProject.version}+$minecraftVersion-fabric"

repositories {
    mavenCentral()
    maven("https://maven.terraformersmc.com/releases") {
        name = "Terraformers"
        content { includeGroup("com.terraformersmc") }
    }
}

dependencies {
    minecraft("com.mojang:minecraft:$minecraftVersion")
    mappings(loom.officialMojangMappings())

    modImplementation("net.fabricmc:fabric-loader:${providers.gradleProperty("loader_version").get()}")
    // Fabric API はモジュール単位で入れる（1.18.2 の command は v1、他は v2/v1 の現行モジュール）
    val fapiVersion = project.property("fabric_api_version").toString()
    val modules = mutableListOf(
        "fabric-api-base",
        "fabric-lifecycle-events-v1",
        "fabric-rendering-v1",
        "fabric-key-binding-api-v1",
    )
    modules += if (sc.eval(minecraftVersion, "<1.19")) "fabric-command-api-v1" else "fabric-command-api-v2"
    for (module in modules) {
        modImplementation(fabricApi.module(module, fapiVersion))
    }

    // Optional integration; not bundled
    modCompileOnly("com.terraformersmc:modmenu:${project.property("modmenu_version")}") { isTransitive = false }
}

loom {
    mods {
        register("lightlite") { sourceSet(sourceSets.main.get()) }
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

tasks.processResources {
    filteringCharset = "UTF-8"
    exclude("META-INF/mods.toml", "META-INF/neoforge.mods.toml")
    val props = mapOf(
        "version" to rootProject.version.toString(),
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
