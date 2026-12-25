# 圣诞奇袭 · Santa's Super Spell

当前版本：**0.1.6-fabric-1.21.1**。升级时先备份世界、移除旧版 JAR，客户端和服务器请安装同一版。协议仍为 4，握手还会核对完整模组版本，不能与 0.1.5 混用。Fabric 模组 ID 为 `santas_super_spell`；旧存档的物品、实体、资源和配置仍使用 `christmas_raid`，不需要迁移。

## 0.1.6 新内容

- 游戏中按 `K` 直接打开设置，无需安装 Mod Menu。在控制页可改键；打开其他界面或演出锁定操作时不会弹出设置。保存应用，Esc 取消。
- 可选 JEI 19.1.0 或更高的 1.21.1 Fabric 版。鼠标指向彩铃按 `R` 查合成，指向法术瓶按 `R` 查酿造和说明。转移按钮由 JEI 提供；若当前环境不能转移，请手动放入材料和燃料。
- 创造模式默认不扣法术瓶，仍须手持并等待冷却。单人可在「服务端玩法 → 规则」关闭。
- 背包保留平面图标；手持、掉落和展示框使用缓存的曲面模型。法术瓶有渐变液面、半透明外壳和雪花纹；彩铃有中空铃口、冬青和蝴蝶结。关闭演出也不会隐藏物品。
- 地面预警环从投放前 28 刻开始扩张，预计落地时达到散布半径，首次匹配爆炸时闪光并收尾。每刻最多 768 个预警粒子，先给所有可见环预留份额。贴地环带不占粒子预算。
- 雪车撬尖前方的双蓝轨用 12 刻长到 10 格，近处绕有白色螺旋，经过处留下约 2.5–3.25 秒的渐隐光点。多车共用每刻 64 个轨迹粒子的上限。极少粒子设置保留环带、蓝轨和零星尾迹，画质 `OFF` 关闭演出。查看[双轨与预警环分帧示意](previews/effects_016.png)（离线合成，非游戏截图）。

## 安装与玩法

1. 使用 Minecraft Java 版 1.21.1、Java 21 和 Fabric（给游戏加载模组的底座）。把对应版本的 Fabric API 和本模组 JAR 放进 `mods/`。专用服务器和每个客户端都要装这两个 JAR；Mod Menu 11.x 只提供额外的配置入口，JEI 只用于查配方，两者都不是必装项。
2. 合成圣诞彩铃：第一排「空／任意木板／空」，第二排「铁锭／铜锭／铁锭」，第三排「糖／火药／糖」。
3. 在酿造台放入粗制的药水、彩铃和烈焰粉，等待酿成「法术瓶-圣诞奇袭」。法术瓶可叠 16 瓶，不需要再加火药。
4. 手持法术瓶对着目标右键，瓶子碎裂后雪车到达。也可按 `M` 打开战术雷达，左键标记、右键撤销、`Enter` 释放、`Esc` 取消。云图部位不能点；两种玩法共享冷却。实时跟随时用鼠标绕雪车转动镜头，固定侧拍时用鼠标从固定位置转动镜头。两种镜头都不改变玩家本体的朝向；关闭「镜头接管时锁定操作」后，仍能以本体原来的朝向移动、攻击和使用物品。`J` 只退出镜头，雪车继续飞、旋律继续播，礼盒照常结算。`M`、`J` 可在原版按键设置重绑。
5. 先在备用世界试用。默认礼盒会伤到施法者、破坏部分方块，并在爆炸约 1.6 秒后于附近散落一层雪。要避免破坏和积雪，可执行 `/gamerule mobGriefing false`。只想关闭方块破坏，可把 `gift_block_limit_per_bomb` 改为 `0`。

## 设置

- `config/christmas_raid-client.json`：本机的镜头、画质、地图云层、音量和旋律。`camera_mode` 可选 `FOLLOW`（实时跟随）、`WORLD`（只画在世界里）、`SIDE`（固定侧拍）；`client_fidelity` 可选 `FULL`（立体雪车、完整雪迹）、`SIMPLE`（仍用立体雪车，减少粒子）、`OFF`（关闭演出画面）。
- `config/christmas_raid-server.json`：服务端的标记、冷却、航线、投放、伤害和方块规则。两份文件首次运行时写出。非法类型和超范围值回退默认值。专用服管理员保存后执行 `/christmas_raid reload`（权限等级 2），不用重启。没有 Mod Menu 也可以编辑这两个文件。
- 装有 Mod Menu 时，从「模组 → 圣诞奇袭 → 配置」打开原版风格的设置页。搜索支持名称、分组、配置键；行旁的 ↺ 恢复单项。单人进世界后可编辑玩法并立即应用；远程服务器玩法只读。
- 战术地图的「最多标记数」可设为 1–12，默认 8。`creative_no_consume` 是服务端规则，旧配置缺失时按 `true` 处理，使用已有配置同步。开启时创造模式一瓶可标满上限，右键投掷也不扣瓶。关闭后和生存一样，每个标记或每次投掷扣一瓶。若标记数乘以每点礼盒数超过单次 40 盒上限，礼盒会尽量均匀分到各标记点。

## 六块功能与源文件

| 功能 | 位置 | 说明 |
|---|---|---|
| 获取与施法 | `game/SpellBottle.java`、`game/SpellShot.java`、`mixin/BrewingMixin.java` | 彩铃酿造、右键抛物线、统一冷却 |
| 航线演出 | `game/Flight.java`、`client/Show.java`、`client/SleighModel.java` | 服务端算航线；客户端独立渲染和切镜头 |
| 礼盒结算 | `game/Strikes.java`、`game/GiftBomb.java`、`game/Blast.java` | 投放、按范围伤害、防连锁、分批破坏 |
| 雷达地图 | `client/RadarScreen.java`、`network/RaidNet.java` | 从游戏已加载的地形生成底图，服务端再验证标点 |
| 配置 | `config/RaidConfig.java`、`client/RaidSettings.java` | 38 项 JSON 设置（客户端 11 + 服务端 27）、页面和服务器同步 |
| 音效与资源 | `assets/christmas_raid/` | 铃声、旋律、粒子和可替换贴图 |

## 替换资源

以下路径都相对于 `src/main/resources/assets/christmas_raid/`：

- `textures/item/spell_bottle.png`：按上传参考图重绘的紫玻璃方瓶；`textures/item/christmas_bell.png`：彩铃；`textures/item/sleigh.png`：雪车物品图标，不用于飞行演出。
- `textures/block/gift_wrap.png`：礼盒包装，使用 `models/item/gift_icon.json`。`textures/entity/sleigh_material.png`：立体雪车材质，结构和四只驯鹿的腿部动画在 `SleighModel.java`。可查看[雪车四视图](previews/sleigh_preview.png)，也可用 Blockbench 打开[雪车预览模型](previews/sleigh.bbmodel)；游戏内实际用的是 Java 模型。
- 查看[法术瓶和彩铃的曲面网格预览](previews/holiday_016.png)（离线示意，不是游戏截图）。形状在 `ItemMeshBuilder`，`models/item/*_3d.json` 保留显示变换。`textures/item/frost_seal.png` 为雪花纹。旧方块造型的预览和脚本不用于本版构建。
- `textures/entity/target_ring.png`、`textures/entity/sleigh_trail.png` 分别用于地面环和双轨；`particles/sleigh_spark.json` 指向 `textures/particle/sleigh_spark.png`。粒子类型在两端注册，发射和渲染仅在本机进行。
- [`icon.png`](src/main/resources/assets/christmas_raid/icon.png)：模组列表中显示的图标。`textures/gui/clouds.png`：可平铺雷达云层。
- `sounds/map_mark_ding.ogg`、`sounds/throw_shatter_dingdang.ogg`、`sounds/sleigh_melody_christmas.ogg`、`sounds/gift_fall_whistle.ogg`：可直接换成同名 OGG。雪橇旋律使用《铃儿响叮当》副歌，加了低音、和弦和轻打击伴奏。

## 假设与当前限制

- **背包数量与校验冲突**：按详细玩法规则处理。标记坐标非法、重复、未加载或超过标记上限时整包拒绝；确认时才发现背包瓶子变少，则只结算最先标出的前 N 个合法标记，再由雪车按航线投放。地图打开后若创造免扣资格发生变化，请重新打开地图再施法。
- **投掷**使用原版物品交互传递朝向，由服务端模拟抛物线并确认碰撞。冷却从投出法术瓶或确认地图施法时开始，公式为「基础使用冷却 + 每个额外标记增加的冷却 ×（实际标记数 − 1）」。右键投掷算 1 个标记；瓶子飞行、撞击与雪车演出均不延长冷却。
- 航线只采样已加载的地表，不强制生成未知区块。雷达展示打开时服务端允许的区块与客户端实时加载状态的交集；服务端快照外新加载的区块需重开地图。普通地形下约 1.5–2 秒落地，悬崖下会更久。
- 礼盒结算不需要任何客户端留在线上。若施法者在爆炸前离线，仍结算伤害，但原版无法给不在线的玩家即时记击杀。服务器完整重启不会恢复未结算的航线或礼盒。
- 闪避会压低旋律期间新响起的环境音和爆炸声；不会回头调整每个已经响起的原版静态音源。彩纸用红、绿、金粒子表现；雪车使用缓存的曲面网格，不需要第三方动画库。预警环按地表采样，洞穴、树冠与陡坡可能使提示与实际落点高度不同。爆炸消息不含标记编号，在相近的落点间按距离与预计时间匹配。
- 以模组内的六个职责划分源码，不拆成六个独立安装包。

## 本地构建与手工验证

使用 Java 21。在有网络的本机，Linux/macOS 运行 `./gradlew build`，Windows 运行 `gradlew.bat build`；安装 `build/libs/` 中不带 `-sources` 的 JAR。

建议先用单人测试存档验证彩铃与三槽酿造；再发射一瓶、确认冷却、复按 `M`；最后在备份存档用木制方块、抗爆石材、带护甲生物和 `mobGriefing=false` 对照测试。联机时两人都装同版，分别按 `J`、离开世界或关闭画质，观察服务器是否照常投放。客户端画面、联机交互与这些逐项玩法验证不能由专用服务器启动结果代替。

建议分两次启动客户端：先不装 JEI 和 Mod Menu，用 `K` 比较单人保存与多人只读，再装 JEI 测试两种 `R` 配方、酿造台的 `+` / Shift 转移及燃料消耗。创造模式分别开启和关闭免扣规则，测试一瓶标八点及右键投掷。对比左右手、展示框、掉落物、雪地多环、按 `J` 跳过镜头、多人同时施法和不同画质。

## 许可与贡献者

[MIT License](LICENSE) · Copyright (c) 2026 nightmare9948

AutoMods — 贡献者
