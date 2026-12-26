// NeoForge (1.20.6〜26.3) クライアント MOD
import java.util.Properties

plugins {
    `java`
    id("net.neoforged.moddev") version "2.0.148"
}

val localProps = file("gradle.properties")
if (localProps.exists()) {
    val props = Properties()
    localProps.reader(Charsets.UTF_8).use { props.load(it) }
    for (name in props.stringPropertyNames()) {
        project.extensions.extraProperties.set(name.trim('\uFEFF'), props.getProperty(name))
    }
}

sc.constants["fabric"] = false
sc.constants["neoforge"] = true
sc.constants["forge"] = false

val minecraftVersion: String = sc.current.version
val javaVer = if (sc.eval(minecraftVersion, ">=26.1")) 25 else 21

base.archivesName.set("lightlite")
version = "${rootProject.version}+$minecraftVersion-neoforge"

repositories {
    mavenCentral()
}

neoForge {
    version = project.property("neoforge_version").toString()
    runs {
        create("client") {
            client()
        }
    }
    mods {
        create("lightlite") {
            sourceSet(sourceSets.main.get())
        }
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
    exclude("META-INF/mods.toml", "fabric.mod.json")
    val props = mapOf(
        "version" to rootProject.version.toString(),
        "minecraft" to minecraftVersion,
        "mc_version_range" to project.property("mc_version_range").toString(),
        // NeoForge 自体の範囲は下限だけにする。上限を入れると、将来のローダー更新で読み込めなくなる
        "loader" to project.property("neoforge_version").toString()
    )
    props.forEach { (key, value) -> inputs.property(key, value) }
    filesMatching("META-INF/*.toml") {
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
    // NeoForge 26.x は SubmitCustomGeometryEvent があるので Mixin は 1.21.11 だけ
    if (sc.eval(minecraftVersion, ">=1.21.11") && sc.eval(minecraftVersion, "<26.1")) {
        mixinClients += "LevelRendererMixin"
    }
    inputs.property("mixin_clients", mixinClients)
    doLast {
        val file = File(destinationDir, "lightlite.mixins.json")
        val text = file.readText(Charsets.UTF_8)
        val list = mixinClients.joinToString(", ") { "\"$it\"" }
        file.writeText(text.replace(Regex("\"client\"\\s*:\\s*\\[[^]]*]"), "\"client\": [$list]"), Charsets.UTF_8)
    }
}
