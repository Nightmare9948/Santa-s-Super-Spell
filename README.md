# 圣诞奇袭 · Santa's Super Spell

当前版本：**Santa's Super Spell-0.1.5-fabric-1.21.1**。升级时先移除旧版 JAR；客户端和服务器必须安装同一版（0.1.5 的联机协议已升级，与旧版不兼容）。Fabric 模组 ID 为 `santas_super_spell`；旧存档的物品和配置仍使用 `christmas_raid`，不需要迁移。

## 0.1.5 更新

- **立体雪车**：圣诞老人、雪橇和四只驯鹿改为圆润的程序化曲面模型，带分层动作——驯鹿摆腿、点头与鹿角轻晃，雪橇随气流俯仰，圣诞老人挥手，帽球与胡子摆动，缰绳跟随车体起伏，礼物袋呼吸并在投放时回弹。
- **演出特效**：新增双螺旋星尘、滑橇雪雾、柔光光晕、投放金粉和礼盒彩色尾迹；粒子数量仍受画质、原版粒子设置和距离分级控制。
- **落点提示**：礼盒来袭前，标记区域出现由中心向外扩散的白色粒子圈；礼盒落地后引信闪烁，爆炸改为亮闪加红、绿、金、白纸屑粒子。
- **悬浮小地图板**：按 `M` 打开选点雷达时，同世界的其他玩家能看到你眼前约半格的悬浮小地图板。它是固定样式的静态板，不随实际地形或玩家标记更新，也不可交互；本机玩家仍使用全屏雷达。
- **新音效**：投放礼盒时的圣诞铃响、重做的立体声下落呼啸，以及三组清脆的“摔炮”爆炸加纸屑声，替代原来厚重的爆炸音。

## 安装与玩法

1. 使用 Minecraft Java 版 1.21.1、Java 21 和 Fabric（给游戏加载模组的底座）。把对应版本的 Fabric API 和本模组 JAR 放进 `mods/`。专用服务器和每个客户端都要装这两个 JAR；Mod Menu 11.x 只在需要设置菜单的客户端安装。
2. 合成圣诞彩铃：第一排「空／任意木板／空」，第二排「铁锭／铜锭／铁锭」，第三排「糖／火药／糖」。
3. 在酿造台放入粗制的药水、彩铃和烈焰粉，等待酿成「法术瓶-圣诞奇袭」。法术瓶可叠 16 瓶，不需要再加火药。
4. 手持法术瓶对着目标右键，瓶子碎裂后雪车到达。也可按 `M` 打开战术雷达，左键标记、右键撤销、`Enter` 释放、`Esc` 取消。云图部位不能点；两种玩法共享冷却。打开雷达期间，其他玩家能看到你眼前的悬浮地图板（静态图案，不交互）。实时跟随时用鼠标绕雪车转动镜头，固定侧拍时用鼠标从固定位置转动镜头。两种镜头都不改变玩家本体的朝向；关闭「镜头接管时锁定操作」后，仍能以本体原来的朝向移动、攻击和使用物品。`J` 只退出镜头，雪车继续飞、旋律继续播，礼盒照常结算。`M`、`J` 可在原版按键设置重绑。
5. 礼盒接近落点时会在地面显示扩散白圈，引信闪烁后爆炸并散出闪光和纸屑。先在备用世界试用。默认礼盒会伤到施法者、破坏部分方块，并在爆炸约 1.6 秒后于附近散落一层雪。要避免破坏和积雪，可执行 `/gamerule mobGriefing false`。只想关闭方块破坏，可把 `gift_block_limit_per_bomb` 改为 `0`。

## 设置

- `config/christmas_raid-client.json`：本机的镜头、画质、悬浮地图板、地图云层、音量和旋律。`camera_mode` 可选 `FOLLOW`（实时跟随）、`WORLD`（只画在世界里）、`SIDE`（固定侧拍）；`client_fidelity` 可选 `FULL`（完整雪车与特效）、`SIMPLE`（仍用完整模型，减少粒子）、`OFF`（关闭演出画面）；`void_map_board` 控制是否显示其他玩家的悬浮地图板。
- `config/christmas_raid-server.json`：服务端的标记、冷却、航线、投放、伤害和方块规则。两份文件首次运行时写出。非法类型和超范围值回退默认值。专用服管理员保存后执行 `/christmas_raid reload`（权限等级 2），不用重启。没有 Mod Menu 也可以编辑这两个文件。
- 装有 Mod Menu 时，从「模组 → 圣诞奇袭 → 配置」打开原版风格的设置页。搜索支持名称、分组、配置键；行旁的 ↺ 恢复单项。单人进世界后可编辑玩法并立即应用；远程服务器玩法只读。
- 战术地图的「最多标记数」可设为 1–12，默认 8；每个标记仍需一瓶法术瓶。若标记数乘以每点礼盒数超过单次 40 盒上限，礼盒会尽量均匀分到各标记点。
- 客户端 11 项、服务端 26 项，共 37 项设置；写法与默认值可在 `RaidConfig.java` 中查到。

## 六块功能与源文件

| 功能 | 位置 | 说明 |
|---|---|---|
| 获取与施法 | `game/SpellBottle.java`、`game/SpellShot.java`、`mixin/BrewingMixin.java` | 彩铃酿造、右键抛物线、统一冷却 |
| 航线与雪车演出 | `game/Flight.java`、`client/Show.java`、`client/SleighModel.java`、`client/SmoothMesh.java` | 服务端算航线；客户端渲染圆润雪车、分层动作、尾迹、星尘和镜头 |
| 礼盒与落点提示 | `game/Strikes.java`、`game/GiftBomb.java`、`game/Blast.java`、`client/TargetRing.java` | 滑翔投放、白色扩散落点圈、范围伤害与分批破坏 |
| 雷达与悬浮地图板 | `client/RadarScreen.java`、`client/VoidMapRenderer.java`、`network/RaidNet.java` | 实时雷达、其他玩家可见的静态地图板、协议同步 |
| 配置 | `config/RaidConfig.java`、`client/RaidSettings.java` | 37 项 JSON 设置、页面和服务器同步 |
| 音效与粒子资源 | `client/GiftWhistles.java`、`client/HolidayParticles.java`、`assets/christmas_raid/` | 下落呼啸、投放铃、爆炸与纸屑、旋律和可替换贴图 |

## 替换资源

以下路径都相对于 `src/main/resources/assets/christmas_raid/`：

- `textures/item/spell_bottle.png`：紫玻璃方瓶；`textures/item/christmas_bell.png`：彩铃；`textures/item/sleigh.png`：雪车物品图标，不用于飞行演出。
- `textures/block/gift_wrap.png`：礼盒包装，使用 `models/item/gift_icon.json`。`textures/entity/sleigh_material.png`：雪车网格的渲染层贴图；`textures/entity/sleigh_glow.png`：雪车柔光光晕。雪车造型和动作由 `SleighModel.java` 与 `SmoothMesh.java` 程序化生成（顶点着色）。`previews/` 下的雪车四视图、奔跑图和 .bbmodel 是 0.1.4 方块版造型的参考预览，不是当前游戏内模型。
- 手持和掉落时使用立体模型，背包里仍使用原有图标。查看[圣诞彩铃预览](previews/holiday_items/christmas_bell_preview.png)和[法术瓶预览](previews/holiday_items/spell_bottle_preview.png)。
- [`icon.png`](src/main/resources/assets/christmas_raid/icon.png)：模组列表中显示的图标。`textures/gui/clouds.png`：可平铺雷达云层。`textures/entity/void_tactical_map.png`：悬浮地图板的 512×512 静态贴图，可整体替换以更改外观。
- `sounds/map_mark_ding.ogg`、`sounds/throw_shatter_dingdang.ogg`、`sounds/sleigh_melody_christmas.ogg`、`sounds/gift_fall_whistle.ogg`、`sounds/gift_spawn_chime.ogg`、`sounds/gift_explode_1.ogg`～`gift_explode_3.ogg`：可直接换成同名 OGG。铃声用于投放礼盒，爆炸会随机选三组中的一组。雪橇旋律使用《铃儿响叮当》副歌，加了低音、和弦和轻打击伴奏。

## 假设与当前限制

- **背包数量与校验冲突**：按详细玩法规则处理。标记坐标非法、重复、未加载或超过标记上限时整包拒绝；确认时才发现背包瓶子变少，则只结算最先标出的前 N 个合法标记，再由雪车按最近邻顺序飞过。创造模式持瓶也照常扣瓶和计算冷却。
- **投掷**使用原版物品交互传递朝向，由服务端模拟抛物线并确认碰撞。冷却从投出法术瓶或确认地图施法时开始，公式为「基础使用冷却 + 每个额外标记增加的冷却 ×（实际标记数 − 1）」。右键投掷算 1 个标记；瓶子飞行、撞击与雪车演出均不延长冷却。
- 航线只采样已加载的地表，不强制生成未知区块。雷达展示打开时服务端允许的区块与客户端实时加载状态的交集；服务端快照外新加载的区块需重开地图。普通地形下约 1.5–2 秒落地，悬崖下会更久。
- **悬浮地图板**只是静态图案，不包含实际地图数据，也不参与碰撞或交互。它由服务端在打开雷达时广播给同世界的其他玩家，关闭雷达、施法、死亡、换维度、离线或 60 秒超时后清除；超过 64 格不再渲染。本机玩家只看到全屏雷达，不渲染自己的地图板。
- 礼盒结算不需要任何客户端留在线上。若施法者在爆炸前离线，仍结算伤害，但原版无法给不在线的玩家即时记击杀。服务器完整重启不会恢复未结算的航线或礼盒。
- 旋律期间会压低氛围音和礼盒爆炸声；不会回头调整已经响起的其他原版音源。彩纸用纸屑物品粒子和红、绿、金、白尘粒子表现；雪车使用程序化网格与顶点着色，不需要第三方动画库。
- 0.1.5 联机协议版本为 4；客户端与服务端版本不一致时会断开并提示版本不匹配。以模组内的六个职责划分源码，不拆成六个独立安装包。Sodium/Iris 兼容性未实测。

## 本地构建与手工验证

使用 Java 21。在有网络的本机，Linux/macOS 运行 `./gradlew build`，Windows 运行 `gradlew.bat build`；安装 `build/libs/Santa's Super Spell-0.1.5-fabric-1.21.1.jar`（不带 `-sources`）。

建议先用单人测试存档验证彩铃与三槽酿造；再发射一瓶、确认冷却、复按 `M` 并观察落点白圈和爆炸纸屑；联机时两名玩家都装同版，一人打开雷达，另一人确认能看到悬浮地图板，再分别按 `J`、离开世界或关闭画质，观察服务器是否照常投放与清理地图板。客户端画面、联机交互与这些逐项玩法验证不能由专用服务器启动结果代替。
