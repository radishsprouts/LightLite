// ルートプロジェクトのビルドスクリプト。stonecutter が settings.gradle.kts の `create(rootProject)` で
// このファイルをルートのビルドスクリプトに割り当てるため、`build.gradle.kts` は読まれない
// （各構成のビルドスクリプトは settings.gradle.kts の `buildscript(...)` で指定した build.*.gradle.kts）。
// 全構成に共通の設定は、ここの subprojects ブロックに書く。
plugins {
    id("dev.kikugie.stonecutter")
}

stonecutter active "26.1.2-fabric"

val modId = "lightlite"

subprojects {
    pluginManager.withPlugin("java") {
        // jar と sources jar に LICENSE を同梱する（`LICENSE_lightlite`）。
        // Fabric 難読化版の remapJar や旧 Forge の reobfJar は入力の jar の中身を引き継ぐので、
        // そこへ足すと同名のファイルが二重に入る。タスク名で絞る。
        val licenseSuffix = "_$modId"
        val licenseFile = rootProject.file("LICENSE")
        tasks.withType<Jar>().matching { it.name == "jar" || it.name == "sourcesJar" }.configureEach {
            inputs.property("mod_id", licenseSuffix)
            from(licenseFile) { rename { "$it$licenseSuffix" } }
        }

        // Forge 系の構成だけ、jar の直下に pack.mcmeta を生成する（無いと Forge が
        // MOD のリソースを読まない。MapScribble と同じ方式で、pack_mcmeta_fields のある構成だけ）
        val packFields = project.findProperty("pack_mcmeta_fields")?.toString()
        if (packFields != null) {
            val packMcmeta = """
                {
                  "pack": {
                    "description": "LightLite resources",
                    $packFields
                  }
                }
            """.trimIndent() + "\n"
            val packMcmetaFile = layout.buildDirectory.file("generated/pack-mcmeta/pack.mcmeta")
            val generatePackMcmeta = tasks.register("generatePackMcmeta") {
                inputs.property("pack_mcmeta", packMcmeta)
                outputs.file(packMcmetaFile)
                doLast {
                    val file = packMcmetaFile.get().asFile
                    file.parentFile.mkdirs()
                    file.writeText(packMcmeta, Charsets.UTF_8)
                }
            }
            tasks.named<ProcessResources>("processResources") {
                from(generatePackMcmeta)
            }
        }

        // 全構成の最終 jar を `build/libs/<MOD版>/` へ集める（CI のビルド・リリースが呼ぶ）。
        // jar 名は `lightlite-<MOD版>+<Minecraft版>-<ローダー>.jar`。
        // 最終 jar は assemble が出す（Fabric 難読化版は remapJar、旧 Forge は reobfJar、他は jar）
        tasks.register<Copy>("buildAndCollect") {
            group = "build"
            description = "Builds the mod jar and copies it to `build/libs/{mod version}/` in the root project"

            val archivesName = project.extensions.getByType<BasePluginExtension>().archivesName
            val jarName = archivesName.map { "$it-${project.version}.jar" }.get()
            val collectDir = rootProject.layout.buildDirectory.dir("libs/${rootProject.version}")

            dependsOn("assemble", tasks.matching { it.name == "reobfJar" || it.name == "remapJar" })
            inputs.property("jar_name", jarName)
            from(project.layout.buildDirectory.dir("libs")) { include(jarName) }
            into(collectDir)

            doLast {
                check(collectDir.get().file(jarName).asFile.isFile) {
                    "$jarName が ${collectDir.get().asFile} に集まっていません（assemble が build/libs に最終 jar を出していない可能性があります）"
                }
            }
        }
    }
}
