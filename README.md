# 圣诞奇袭 · Santa's Super Spell

复刻《部落冲突》法术「圣诞奇袭」的 Minecraft Fabric 模组。玩家酿造法术瓶后，可通过右键投掷或战术地图标点呼叫圣诞老人驾驶驯鹿雪橇；雪橇沿航线飞过，在标记点投下爆炸礼盒，实施范围轰炸。

- **当前版本**：`0.1.4-fabric-1.21.1`
- **Minecraft**：Java 版 `1.21.1`
- **加载器**：Fabric Loader `≥ 0.16.0`
- **依赖**：Fabric API；[Mod Menu](https://modrinth.com/mod/modmenu) 11.x 为可选的设置菜单
- **Java**：21

## 功能特性

- **获取与酿造**：工作台合成「圣诞彩铃」，在酿造台与粗制的药水、烈焰粉一同酿成「法术瓶-圣诞奇袭」，可堆叠 16 瓶。
- **两种施法方式**：右键投掷法术瓶，或按 `M` 打开战术雷达地图，左键标记目标、右键撤销、`Enter` 确认释放、`Esc` 取消；地图云层覆盖的区域不能标记。
- **雪车航线与演出**：服务端根据标记群规划一条经过玩家附近的主轴直线或轻微弧线航线，雪车按实际路程等距飞行，不再逐个飞越标记点；客户端独立渲染圣诞老人与驯鹿雪橇、雪迹粒子和第三人称演出镜头。
- **礼盒投放与滑翔**：礼盒在投放刻从雪车下方脱离，带水平初速度朝各自的目标散布点滑翔，落地或撞到方块后点燃引信并爆炸。
- **范围轰炸**：每个礼盒独立结算伤害与方块破坏，带有防连锁、单盒/单次破坏上限和总伤害上限；爆炸后还在附近可放雪的地面留下一层薄雪。
- **战术雷达**：基于已加载区块生成俯视地图，标记数量默认 8（可配置 1–12），实时显示可用法术瓶数量。
- **配置**：客户端与服务端各一份 JSON 配置，支持 Mod Menu 设置页；单人世界可直接生效，专用服保存后执行 `/christmas_raid reload`。
- **音效与资源**：立体雪橇模型与腿部动画、圣诞彩铃和法术瓶的手持/掉落立体模型、礼盒呼啸声、法术瓶碎裂铃声、重编的《铃儿响叮当》旋律及和弦伴奏。

## 安装

1. 准备 Minecraft Java 版 `1.21.1` 与对应的 Fabric Loader。
2. 将对应版本的 **Fabric API** 与本模组 JAR 放入 `mods/` 文件夹。
3. 如需修改设置，可在客户端额外安装 Mod Menu 11.x；不安装也可直接编辑配置文件。
4. 专用服务器和所有客户端必须使用同一版本的模组 JAR，Fabric API 也要两端都安装。

模组 ID 为 `santas_super_spell`（同时向 Fabric 提供旧 ID `christmas_raid`），旧存档中的物品与配置无需迁移。

## 玩法

### 合成圣诞彩铃

在工作台中按以下九宫格摆放：

| 空 | 任意木板（`#minecraft:planks`） | 空 |
|---|---|---|
| 铁锭 | 铜锭 | 铁锭 |
| 糖 | 火药 | 糖 |

### 酿造法术瓶

在酿造台中放入 **粗制的药水**、**圣诞彩铃** 和 **烈焰粉**，等待酿成「法术瓶-圣诞奇袭」。

### 施法

- **右键投掷**：手持法术瓶对着目标右键，法术瓶沿抛物线飞出，碎裂后雪车到达；投掷按 1 个标记计算冷却。
- **战术地图**：按 `M` 打开地图，左键添加标记，右键撤销，`Enter` 释放，`Esc` 取消。每个标记消耗一瓶法术瓶；标记数达到上限后会提示「圣诞老人的礼物不够用！」。
- **冷却**：从施法时开始计算，公式为「基础使用冷却 + 每个额外标记增加的冷却 ×（实际标记数 − 1）」。默认基础 10 秒、每个额外标记 2 秒，因此投掷或单标记为 10 秒，三个标记为 14 秒。
- **演出镜头**：实时跟随时用鼠标绕雪车转动视角；固定侧拍时从侧面跟随。两种镜头都不会改变玩家本体的朝向。按 `J` 只退出演出镜头并停止音乐，雪车继续飞行、礼盒照常结算。`M` 与 `J` 可在原版按键设置中重新绑定。
- **注意**：默认礼盒会伤到施法者、破坏部分方块并在爆炸后留下薄雪。可在备用世界或测试存档中试用；执行 `/gamerule mobGriefing false` 可同时关闭方块破坏与积雪，或通过配置调整破坏规则。

### 默认数值（部分）

| 配置项 | 默认值 |
|---|---|
| 最多标记数 `max_marks` | 8（范围 1–12） |
| 可标记半径 `map_range_blocks` | 96 格 |
| 每个标记礼盒数 `gifts_per_mark` | 5 |
| 单次施法礼盒上限 | 40 盒（超出时尽量均分到各标记） |
| 礼盒散布半径 `gift_spawn_radius` | 10 格 |
| 落地引信 `gift_fuse_ticks` | 20 刻（1 秒） |
| 单盒最大伤害 `gift_damage_max` | 10 |
| 单盒破坏方块上限 `gift_block_limit_per_bomb` | 24 |

完整数值见生成的 `config/christmas_raid-server.json` 与设置页。

## 配置

- `config/christmas_raid-client.json`：本机的演出画质（`FULL` / `SIMPLE` / `OFF`）、镜头模式（`FOLLOW` 实时跟随 / `WORLD` 仅世界叠加 / `SIDE` 固定侧拍）、是否在镜头接管时锁定操作、是否允许跳过演出、地图云层与漂移、各个音量与圣诞旋律开关。
- `config/christmas_raid-server.json`：最大标记数、标记半径、冷却公式、雪车速度/高度/演出时长、礼盒数量/散布/引信、爆炸伤害与方块破坏规则、施法者自伤倍率等。
- 配置文件首次运行时自动生成；非法类型或超范围值会回退默认值。
- 专用服务器管理员修改服务端配置后执行 `/christmas_raid reload`（权限等级 2）即可热重载，无需重启。
- 安装 Mod Menu 后可从「模组 → 圣诞奇袭 → 配置」进入设置页；单人世界可编辑并立即应用玩法设置，远程服务器上的玩法设置只读。

## 从源码构建

需要 **Java 21**。

```bash
# Linux / macOS
./gradlew build

# Windows
gradlew.bat build
```

构建产物位于 `build/libs/Santa's Super Spell-0.1.4-fabric-1.21.1.jar`（`-sources.jar` 为源码包，安装模组时使用不带 `-sources` 的 JAR）。

## 项目结构

```text
src/main/java/com/christmasraid/
├── Raid.java                  模组入口、物品/实体/声音注册
├── config/
│   └── RaidConfig.java        客户端/服务端配置读写与校验
├── game/
│   ├── SpellBottle.java       法术瓶物品
│   ├── SpellShot.java         投掷物实体与碰撞
│   ├── Flight.java            航线规划与投放时刻
│   ├── Strikes.java           一次施法的状态与礼盒投放
│   ├── GiftBomb.java          礼盒实体、滑翔与引信
│   └── Blast.java             爆炸伤害、破块与薄雪
├── client/
│   ├── RaidClient.java        客户端入口与事件
│   ├── Show.java              雪车演出、镜头、雪迹与旋律
│   ├── SleighModel.java       雪橇与驯鹿模型及动画
│   ├── HolidayItemModels.java 彩铃与法术瓶立体模型
│   ├── HolidayParticles.java  节日粒子
│   ├── RadarScreen.java       战术雷达界面
│   ├── RaidSettings.java      Mod Menu 之外的设置界面
│   └── RaidModMenu.java       Mod Menu 集成
├── mixin/                     酿造台、镜头、输入、音效等 Mixin
└── network/
    └── RaidNet.java           客户端/服务端网络包
src/main/resources/
├── fabric.mod.json
└── assets/christmas_raid/     贴图、模型、语言、音效与图标
previews/                      雪橇与物品的预览图、Blockbench 模型
```

## 预览与素材

- 雪橇四视图：[previews/sleigh_preview.png](previews/sleigh_preview.png)
- 圣诞彩铃预览：[previews/holiday_items/christmas_bell_preview.png](previews/holiday_items/christmas_bell_preview.png)
- 法术瓶预览：[previews/holiday_items/spell_bottle_preview.png](previews/holiday_items/spell_bottle_preview.png)
- Blockbench 工程文件位于 `previews/` 与 `previews/holiday_items/`。
- 贴图与音效均可直接替换为同名文件后重新构建；主要资源集中在 `src/main/resources/assets/christmas_raid/`。

## 兼容性与已知限制

- 仅支持 Minecraft `1.21.1` 与 Java 21。
- 航线只采样已加载区块的地表，不会强制生成未知区块；战术地图展示打开时已加载的区域，之后新加载的区块需要重新打开地图。
- 若礼盒滑翔途中撞到方块，或目标地面高于标记处、横向距离超出滑翔范围，礼盒会提前落地；落点散布在配置的半径内。
- 服务端重启不会恢复尚未结算完成的航线与礼盒。
- 玩家的离线结算、跨维度切换、`mobGriefing=false` 等规则按原版与模组配置处理。
- 尚未针对 Sodium / Iris 等渲染优化模组进行实测；遇到渲染异常时可先关闭演出画质或移除相关模组排查。
- 联机时客户端与服务端必须安装同一版本，否则连接会因网络协议版本不一致而断开。

## 作者与许可

- 作者：**nightmare9948**
- 许可：[MIT License](LICENSE)

Minecraft 及相关商标归 Mojang Studios 所有，本项目与 Mojang 无关。
