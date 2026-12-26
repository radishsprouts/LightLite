// Minecraft Forge (1.20.6 以降) クライアント MOD。ForgeGradle 7 を使う。
import java.util.Properties

plugins {
    `java`
    id("net.minecraftforge.gradle") version "7.0.40"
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
// 26.1 以降の Minecraft は非難読化なので、マッピングの指定が要らない
val obfuscated = !sc.eval(minecraftVersion, ">=26.1")
val javaVer = if (sc.eval(minecraftVersion, ">=26.1")) 25 else 21

val forgeVersion: String = project.property("forge_version").toString()
val fmlMajor: String = forgeVersion.substringAfterLast('-').substringBefore('.')

base.archivesName.set("lightlite")
version = "${rootProject.version}+$minecraftVersion-forge"

val mc = minecraft

repositories {
    mc.mavenizer(this)
    maven(fg.forgeMaven)
    maven(fg.minecraftLibsMaven)
    mavenCentral()
}

minecraft {
    if (obfuscated) {
        mappings("official", minecraftVersion)
    }
    runs {
        create("client") {
            workingDir.set(layout.projectDirectory.dir("run"))
        }
    }
}

dependencies {
    implementation(minecraft.dependency("net.minecraftforge:forge:$forgeVersion"))
}

java {
    withSourcesJar()
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(javaVer))
    }
}

tasks.jar {
    // Forge の Mixin は jar の manifest の MixinConfigs を読む（公式名のまま動くので refmap は要らない）
    manifest.attributes(mapOf("MixinConfigs" to "lightlite.mixins.json"))
}

tasks.withType<JavaCompile>().configureEach {
    options.encoding = "UTF-8"
    options.release.set(javaVer)
}

tasks.processResources {
    filteringCharset = "UTF-8"
    exclude("META-INF/neoforge.mods.toml", "fabric.mod.json")
    val props = mapOf(
        "version" to rootProject.version.toString(),
        "minecraft" to minecraftVersion,
        "loader" to forgeVersion,
        "fml" to fmlMajor,
        "mc_range" to project.property("mc_version_range").toString()
    )
    props.forEach { (key, value) -> inputs.property(key, value) }
    filesMatching("META-INF/mods.toml") {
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
