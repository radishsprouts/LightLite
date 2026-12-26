// 旧 Minecraft Forge (1.18.2〜1.20.1) クライアント MOD
import java.util.Properties

plugins {
    `java`
    id("net.neoforged.moddev.legacyforge") version "2.0.148"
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
sc.constants["neoforge"] = false
sc.constants["forge"] = true

val minecraftVersion: String = sc.current.version
// mods.toml の loaderVersion / forge の versionRange に差し込むメジャー版（1.20.1-47.4.28 → 47）
val fmlMajor: String = project.property("forge_version").toString().substringAfterLast('-').substringBefore('.')

base.archivesName.set("lightlite")
version = "${rootProject.version}+$minecraftVersion-forge"

repositories {
    mavenCentral()
    maven("https://repo.spongepowered.org/repository/maven-public/") {
        name = "Sponge"
        content { includeGroup("org.spongepowered") }
    }
}

legacyForge {
    version = project.property("forge_version").toString()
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

dependencies {
    // 旧 Forge は SRG 名で動くので、Mixin の注釈処理器で refmap を作る
    annotationProcessor("org.spongepowered:mixin:0.8.5:processor")
}

mixin {
    add(sourceSets.main.get(), "lightlite.refmap.json")
    config("lightlite.mixins.json")
}

tasks.jar {
    // 注釈処理器の refmap が classes 側にも出て重なることがある
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    manifest.attributes(mapOf("MixinConfigs" to "lightlite.mixins.json"))
    // refmap は注釈処理器が build/mixin に出す。jar へ足す
    dependsOn(tasks.compileJava)
    from(layout.buildDirectory.dir("mixin")) { include("*.refmap.json") }
}

java {
    withSourcesJar()
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(17))
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(17)
    options.encoding = "UTF-8"
}

tasks.withType<JavaExec>().matching { it.name == "runClient" }.configureEach {
    javaLauncher.set(javaToolchains.launcherFor {
        languageVersion.set(JavaLanguageVersion.of(17))
    })
}

tasks.processResources {
    filteringCharset = "UTF-8"
    exclude("META-INF/neoforge.mods.toml", "fabric.mod.json")
    val props = mapOf(
        "version" to rootProject.version.toString(),
        "minecraft" to minecraftVersion,
        "mc_range" to project.property("mc_version_range").toString(),
        "fml" to fmlMajor,
        "loader" to project.property("forge_version").toString()
    )
    props.forEach { (key, value) -> inputs.property(key, value) }
    filesMatching("META-INF/*.toml") {
        expand(props)
    }
    filesMatching("*.mixins.json") {
        expand("java" to "JAVA_17")
    }

    // 旧 Forge は SRG 名で動くので refmap を指す。クラス一覧は基本の2つだけ
    doLast {
        val file = File(destinationDir, "lightlite.mixins.json")
        var text = file.readText(Charsets.UTF_8)
        text = text.replace(Regex("\"client\"\\s*:\\s*\\[[^]]*]"),
            "\"client\": [\"ClientChunkCacheMixin\", \"ClientLevelMixin\"]")
        text = text.replace("\"package\"", "\"refmap\": \"lightlite.refmap.json\",\n  \"package\"")
        file.writeText(text, Charsets.UTF_8)
    }
}
