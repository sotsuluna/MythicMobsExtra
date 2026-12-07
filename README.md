# MythicMobsExtra (v1.0.0)

MythicMobs Free (5.14.0) + Purpur 1.21.11 環境向けの「実用的代用」拡張プラグインです。
すべての独自メカニック・条件は `mme:` プレフィックス（または `mme_`）で呼び出せます。

## 1. 数式・プレースホルダーエンジン
数値パラメータ内に四則演算（`+`, `-`, `*`, `/`, `%`, `^`, `()`）と関数（`min`, `max`, `clamp`, `floor`, `ceil`, `round`, `abs`, `sqrt`, `rand`）を使用できます。
- MythicMobs 変数: `<modifier.damage>`, `<caster.level>` 等
- 組み込み変数: `<caster.hp>`, `<caster.maxhp>`, `<caster.hp_percent>`, `<target.hp>`, `<target.maxhp>`, `<target.hp_percent>`, `<mme.nearby_players>`
- PlaceholderAPI (`%...%`) も自動展開

## 2. 登録メカニック (`mme:*`)
| メカニック | 主な用途・オプション例 |
| :--- | :--- |
| `mme:damage` | 数式対応ダメージ: `mme:damage{a="<modifier.damage> * 0.5";pi=true;type=PHYSICAL\|MAGIC\|TRUE;kb=true;critchance=0.2;critmult=1.5}` |
| `mme:heal` | 数式対応回復: `mme:heal{a="<modifier.heal> * 1.2";percent=false;overheal=true;maxoverheal=20}` |
| `mme:shield` | 1.21.11互換シールド: `mme:shield{a="10 + <caster.level> * 2";duration=100;stack=false}` |
| `mme:cure` | デバフ解除（Free版の `cure` 代替）: `mme:cure{type=NEGATIVE\|POSITIVE\|ALL\|POISON,WITHER;max=0}` |
| `mme:potion` | 数式対応ポーション付与: `mme:potion{type=SPEED;duration="100 + <caster.level> * 2";amplifier="floor(<caster.level>/10)"}` |
| `mme:velocity` | 数式対応ノックバック/移動: `mme:velocity{relative=true;forward=1.2;up=0.4;mode=ADD}` |
| `mme:warp` | 1.21.11互換ワープ: `mme:warp{distance=6;mode=FORWARD\|BACKWARD\|TO_TARGET\|BEHIND_TARGET;safe=true}` |
| `mme:telegraph` | ボス予兆AoE: `mme:telegraph{shape=CIRCLE\|RING\|CONE\|LINE;radius=5;delay=30;color=#FF2222;damage="300";skill="BossHitSkill"}` |
| `mme:scale` | 周囲人数スケーリング: `mme:scale{radius=40;multiplier="1 + 0.5 * (players - 1)";minPlayers=1;maxPlayers=10}` |
| `mme:phase` | ボスフェーズ移行・告知: `mme:phase{phase=2;once=true;message="&c&l第2フェーズ！";title="&cPHASE 2";sound=ENTITY_WITHER_SPAWN}` |

## 3. 登録条件 (`mme:*`)
| 条件 | オプション例 |
| :--- | :--- |
| `mme:hppercent` | `mme:hppercent{v="<50"}` / `mme:hppercent{min=25;max=75}` |
| `mme:nearbyplayers` | `mme:nearbyplayers{radius=32;v=">=2"}` |
| `mme:haseffect` | `mme:haseffect{type=NEGATIVE\|ANY\|POISON}` |
| `mme:phase` | `mme:phase{v="==2"}` / `mme:phase{min=2}` |
| `mme:formula` | `mme:formula{a="<target.hp>";op="<";b="<target.maxhp> * 0.5"}` |

## 4. 管理コマンド
- `/mme list` — 登録済みメカニック・条件一覧
- `/mme eval <formula>` — 数式評価テスト
- `/mme reload` — `config.yml` リロード
