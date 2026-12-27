# Changelog / 変更履歴

## 0.2.0 (未公開 / Unreleased)

### English

- Added support for many more Minecraft versions and loaders: Fabric (1.18.2, 1.19.2, 1.20.1, 1.20.6, 1.21.1, 1.21.4, 1.21.11, 26.1.2, 26.2, 26.3), NeoForge (1.20.6, 1.21.1, 1.21.4, 1.21.11, 26.1.2, 26.2, 26.3) and Forge (1.18.2, 1.19.2, 1.20.1, 1.20.6, 1.21.11, 26.1.2, 26.2, 26.3). Pick the jar matching your Minecraft version and loader.
- Meshes are kept in GPU buffers on every version before 1.21.11 as well, so no version re-emits vertices each frame. With a shader pack on those versions (Iris/Oculus replacing the stock shader), drawing falls back to immediate mode while the pack is active and returns automatically. Scanning, caching and marker rules are unchanged.
- The settings screen also opens from the mod list on Forge and NeoForge. On Fabric it still needs Mod Menu.

### 日本語

- 対応する Minecraft の版とローダーを大きく増やした: Fabric（1.18.2、1.19.2、1.20.1、1.20.6、1.21.1、1.21.4、1.21.11、26.1.2、26.2、26.3）、NeoForge（1.20.6、1.21.1、1.21.4、1.21.11、26.1.2、26.2、26.3）、Forge（1.18.2、1.19.2、1.20.1、1.20.6、1.21.11、26.1.2、26.2、26.3）。使っている Minecraft の版とローダーに合う jar を選ぶこと。
- 1.21.11 より前の版でもメッシュを GPU バッファに保持するようになり、どの版でも毎フレーム頂点を書き直さない。その版でシェーダーパック（Iris / Oculus）が標準シェーダーを差し替えている間だけ逐次描画に切り替わり、戻れば自動で復帰する。スキャン・キャッシュ・判定の規則は変わらない。
- 設定画面は Forge / NeoForge でも MOD 一覧から開ける。Fabric はこれまでどおり Mod Menu が要る。

## 0.1.2 (2026-09-26)

### English

- Fixed: red markers were shown on soul sand and mud even right next to a torch. Like vanilla, a spot now counts only if the mob's body does not collide with blocks, which also removes false markers on carpets, fences, farmland and similar blocks.

### 日本語

- 修正: 松明のすぐ隣でも、ソウルサンドと泥の上に赤いマーカーが出ていた。バニラと同じく、モブの体がブロックにぶつかる場所は湧く場所として扱わないようにした。カーペット・フェンス・耕地などに出ていた誤ったマーカーも出なくなる。

## 0.1.1 (2026-09-26)

### English

- Fixed: the overlay was not shown while an Iris shader pack was active. The markers now draw with LightLite's own pipeline, which is assigned to the shader pack's basic program through the Iris API.
- The `AUTO` renderer now uses the GPU-retained path with Iris installed too. It still falls back to the immediate path if the retained path fails.

### 日本語

- 修正: Iris のシェーダーパックを有効にしているとき、オーバーレイが表示されなかった。LightLite 専用のパイプラインで描くようにし、Iris の API でシェーダーパックの basic プログラムに割り当てるようにした。
- 描画方式の `AUTO` は、Iris が入っていても GPU 保持方式を使うようにした。GPU 保持方式が失敗したときは、これまでどおり逐次描画に切り替わる。

## 0.1.0 (2026-09-26)

### English

- First release for Minecraft 26.1.2, 26.2 and 26.3 (Fabric).
- Spawn overlay with red (spawns at any time) and yellow (spawns only at night) markers, shown as tiles or crosses.
- Scanning is cached per section, updated from vanilla's block and light change notifications, and limited in time per tick.
- Region meshes are kept on the GPU, and chunk columns outside the view are not drawn. Beyond `gridDistance`, neighbouring markers are merged into rectangles. With shader mods, an immediate fallback is used instead.
- Mod Menu settings screen, `config/lightlite.json`, and the `/lightlite stats`, `/lightlite resetstats` and `/lightlite reload` commands.

### 日本語

- Minecraft 26.1.2 / 26.2 / 26.3（Fabric）向けの最初のリリースです。
- 湧き潰しの表示: 赤（いつでも湧く）と黄（夜だけ湧く）のマーカーを、タイルか X 印で表示します。
- スキャン結果はセクション単位で保存し、バニラのブロックと明るさの変化の通知で更新します。1ティックあたりの処理時間に上限があります。
- 領域ごとのメッシュを GPU に保持し、画面外のチャンク列は描きません。`gridDistance` より遠くは、隣り合うマーカーを長方形にまとめます。シェーダーMODを使っているときは、代わりに immediate 方式で描きます。
- Mod Menu の設定画面、`config/lightlite.json`、コマンド `/lightlite stats`・`/lightlite resetstats`・`/lightlite reload`。
