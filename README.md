# MythicMobsExtra (v1.0.0)

Purpur 1.21.11 + MythicMobs Free (5.14.0) 環境向けの「実用的代用」拡張プラグインです。
MythicMobs Free では制限されている **数式・変数評価**、**`cure` 等の未対応メカニック**、**Purpur 1.21.11 互換の演出・移動**、**ボスギミック（予兆AoE・人数スケーリング・フェーズ管理）** を `mme:` プレフィックスの独自メカニック／条件として提供します。

---

## 1. 開発・ビルド・デプロイ手順（別エージェント／開発者向け）

### 前提と依存関係
`pom.xml` はサーバー上のプラグインJARを `system` スコープで参照しています（著作権・ファイルサイズ保護のため `libs/*.jar` は `.gitignore` で除外済み）。

新規クローン時は、先にサーバーから以下のJARを `libs/` へコピーしてください：
```bash
mkdir -p libs
# サーバー (/opt/minecraft/plugins/) から取得する例
scp root@192.168.3.152:/opt/minecraft/plugins/MythicMobs-5.14.0.jar libs/
scp root@192.168.3.152:/opt/minecraft/plugins/PlaceholderAPI-2.12.3.jar libs/
```

### ビルド
Java 21 + Maven が必要です。
```bash
mvn clean package
# 成果物: target/MythicMobsExtra-1.0.0.jar
```

### デプロイ＆動作確認
1. `target/MythicMobsExtra-1.0.0.jar` を `/opt/minecraft/plugins/MythicMobsExtra-1.0.0.jar` へ配置
2. サーバー再起動（または `/opt/minecraft/stop.sh && /opt/minecraft/start.sh`）
3. コンソール／ゲーム内で確認：
   - `/mme list` — 登録済みメカニック・条件一覧を表示
   - `/mme eval (100 + 50) * 0.5` — 数式パーサの動作確認
   - `/mme reload` — `config.yml` をリロード

---

## 2. コード構成・改変ガイド

```
src/main/java/com/sotsuluna/mythicmobsextra/
├── MythicMobsExtraPlugin.java       # メインクラス（NamespacedKey管理・コマンド/リスナー登録）
├── MythicMobsListener.java          # MythicMechanicLoadEvent / MythicConditionLoadEvent 登録入口
├── MmeCommand.java                  # /mme コマンド（list / eval / reload）
├── math/
│   ├── MathEvaluator.java           # 再帰下降型の数式パーサ（外部ライブラリ不要）
│   └── FormulaResolver.java         # MythicMobs変数・独自変数・PlaceholderAPI展開 → MathEvaluator実行
├── mechanics/                       # 各 mme:* メカニック実装
│   ├── FormulaDamageMechanic.java   # mme:damage
│   ├── FormulaHealMechanic.java     # mme:heal
│   ├── FormulaShieldMechanic.java   # mme:shield
│   ├── CureMechanic.java            # mme:cure / mme:removepotion
│   ├── FormulaPotionMechanic.java   # mme:potion
│   ├── FormulaVelocityMechanic.java # mme:velocity
│   ├── SafeWarpMechanic.java        # mme:warp
│   ├── TelegraphMechanic.java       # mme:telegraph
│   ├── BossScaleMechanic.java       # mme:scale
│   └── BossPhaseMechanic.java       # mme:phase
└── conditions/                      # 各 mme:* 条件実装
    ├── ConditionCompareHelper.java  # <50, >=2, 20..50 等の比較式パーサ
    ├── HpPercentCondition.java      # mme:hppercent
    ├── NearbyPlayersCondition.java  # mme:nearbyplayers
    ├── HasEffectCondition.java      # mme:haseffect
    ├── BossPhaseCondition.java      # mme:phase
    └── FormulaCondition.java        # mme:formula
```

### 新しいメカニック／条件を追加する手順
1. `mechanics/`（または `conditions/`）にクラスを作成し、以下のいずれかを実装する：
   - エンティティ対象メカニック: `ITargetedEntitySkill`
   - 座標対象メカニック: `ITargetedLocationSkill`
   - ターゲット不要メカニック: `INoTargetSkill`
   - 条件: `IEntityCondition` / `ILocationCondition`
2. パラメータに数式を使いたい場合は、`MythicLineConfig.getString(...)` で生文字列を受け取り、`FormulaResolver.eval(formula, data, target, defaultValue)` で評価する。
   - **重要**: MythicMobs Free の `PlaceholderString` に数式入り文字列を丸ごと渡すと失敗することがあるため、`FormulaResolver` では `<...>` トークンを正規表現で1つずつ抽出して `PlaceholderString.of(token).get(...)` で展開してから数式評価しています。
3. [MythicMobsListener.java](src/main/java/com/sotsuluna/mythicmobsextra/MythicMobsListener.java) の `onMechanicLoad` / `onConditionLoad` の `switch` に登録名（小文字、`mme:` プレフィックス）を追加する。
4. [MmeCommand.java](src/main/java/com/sotsuluna/mythicmobsextra/MmeCommand.java) の `MECHANICS` / `CONDITIONS` リストに名前を追加する（`/mme list` 用）。

### 実装上の設計メモ
- **永続状態（重複防止）**: `mme:scale` と `mme:phase` はエンティティの `PersistentDataContainer` にフラグ／フェーズ番号を保存しています（リログやチャンク再読込でも維持されます）。
- **Purpur 1.21.11 互換**: `mme:warp` や `mme:shield`、`mme:telegraph` は Paper 1.21 API のみを使用しており、MythicLib 一部スキルで発生する `spawnParticle` エラーを回避しています。
- **`mme:telegraph` の対象判定**: `targetPlayersOnly` 未指定時は、発動者がプレイヤーならMob対象、Mobならプレイヤー対象に自動切り替えします。

---

## 3. 数式・プレースホルダー仕様

すべての数式フィールドでは以下が使用可能です：
- **演算子**: `+`, `-`, `*`, `/`, `%`, `^`, `(...)`, 単項 `+/-`
- **関数**: `min(a,b)`, `max(a,b)`, `clamp(x,min,max)`, `floor(x)`, `ceil(x)`, `round(x)`, `abs(x)`, `sqrt(x)`, `rand(min,max)`
- **MythicMobs 変数**: `<modifier.damage>`, `<modifier.heal>`, `<caster.level>` 等
- **組み込み変数**:
  - `<caster.hp>`, `<caster.maxhp>`, `<caster.hp_percent>`
  - `<target.hp>`, `<target.maxhp>`, `<target.hp_percent>`
  - `<mme.nearby_players>`（半径32m以内の生存プレイヤー数、最低1）
- **PlaceholderAPI**: `%...%` 形式も自動展開

---

## 4. メカニック／条件リファレンス

### メカニック (`mme:*`)
| メカニック | オプション・説明 |
| :--- | :--- |
| `mme:damage` | `a` / `amount`（数式）, `pi` / `preventimmunity`（無敵時間無視）, `ia` / `ignorearmor`（防御無視）, `type`（`PHYSICAL` / `MAGIC` / `TRUE`）, `kb` / `knockback`（`true`/`false`）, `critchance`（数式）, `critmult`（数式、既定`1.5`） |
| `mme:heal` | `a` / `amount`（数式）, `percent`（`true`で最大HP割合回復）, `overheal`（超過分を衝撃吸収に変換）, `maxoverheal`（上限数式） |
| `mme:shield` | `a` / `amount`（数式）, `duration`（tick数式、既定`100`）, `stack`（`true`で加算、既定`false`） |
| `mme:cure` | `type`（`NEGATIVE` / `POSITIVE` / `ALL` / カンマ区切り効果名 例:`POISON,WITHER`）, `max`（最大解除数、`0`で無制限） |
| `mme:potion` | `type`（ポーション効果名）, `duration`（tick数式）, `amplifier`（数式、0始まり）, `ambient`, `particles`, `icon` |
| `mme:velocity` | `relative`（`true`で発動者→ターゲット基準）, `forward`（数式）, `up`（数式）, `x`/`y`/`z`（数式）, `mode`（`ADD` / `SET`） |
| `mme:warp` | `distance`（数式）, `mode`（`FORWARD`=視線方向ブリンク（壁手前の安全な足場へ着地）/ `BACKWARD` / `TO_TARGET` / `BEHIND_TARGET`）, `safe`（壁貫通防止、既定`true`）, `particle`, `sound` |
| `mme:telegraph` | `shape`（`CIRCLE` / `RING` / `CONE` / `LINE`）, `radius`, `innerRadius`, `angle`, `length`, `width`, `delay`（発動までのtick）, `interval`, `color`（例:`#FF2222`）, `hitColor`, `damage`（数式）, `ignoreArmor`, `targetPlayersOnly`, `skill`（命中時に実行するMythicMobsスキル名） |
| `mme:scale` | `radius`（既定`40`）, `multiplier`（`players`変数を含む数式 例:`1 + 0.5 * (players - 1)`）, `minPlayers`, `maxPlayers` |
| `mme:phase` | `phase`（整数）, `once`（既定`true`、同フェーズ以上の再発動防止）, `radius`, `message`, `title`, `subtitle`, `sound` |

### 条件 (`mme:*`)
| 条件 | オプション・説明 |
| :--- | :--- |
| `mme:hppercent` | `v`（例:`"<50"`, `"25..50"`）または `min` / `max` |
| `mme:nearbyplayers` | `radius`（既定`32`）, `v`（例:`">=2"`）または `min` / `max` |
| `mme:haseffect` | `type`（`NEGATIVE` / `ANY` / 効果名 例:`POISON`） |
| `mme:phase` | `v`（例:`"==2"`）または `min` |
| `mme:formula` | `a`（左辺数式）, `op`（`<`, `<=`, `>`, `>=`, `==`, `!=`）, `b`（右辺数式） |

---

## 5. YAML 記述例

### 例1: MMOCore スキルの多段ヒット＆デバフ解除
```yaml
MultiSlashSkill:
  Skills:
  - mme:damage{a="<modifier.damage> * 0.5";pi=true} @target
  - delay 5
  - mme:damage{a="<modifier.damage> * 0.5";pi=true} @target

PurifySkill:
  Skills:
  - mme:cure{type=NEGATIVE} @self
  - mme:heal{a="<modifier.heal> * 1.2";overheal=true;maxoverheal=10} @self
```

### 例2: ボスギミック（人数スケーリング・フェーズ移行・赤床AoE）
```yaml
RankABoss_Spawn:
  Skills:
  - mme:scale{radius=40;multiplier="1 + 0.6 * (players - 1)";minPlayers=1;maxPlayers=8} @self

RankABoss_Phase2:
  Conditions:
  - mme:hppercent{v="<=50"}
  Skills:
  - mme:phase{phase=2;once=true;message="&c&l[BOSS] 怒り状態に移行！";title="&cPHASE 2";sound=ENTITY_WITHER_SPAWN} @self

RankABoss_ConeAttack:
  Conditions:
  - mme:phase{min=2}
  Skills:
  - mme:telegraph{shape=CONE;radius=8;angle=90;delay=35;color=#FF2222;damage="300 + <mme.nearby_players> * 50"} @self
```
