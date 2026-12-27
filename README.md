# 朔望之路 (`roadtoloop`)

Minecraft **26.4** Paper 插件（本体，源码在 `paper/`），实现特殊附魔 / 猩红经验体系；`fabric/` 是可选客户端模组（HUD、界面、模型、粒子），不装仍可进服。项目入口与规范见 [AGENTS.md](AGENTS.md)，意图见 [docs/intent.md](docs/intent.md)，当前状态见 [docs/facts/](docs/facts/)。

## 功能

- **突破原版最高等级的升格附魔**，采用手写清单：
  - 保护 / 爆炸保护 / 弹射物保护 / 摔落缓冲：最高 **VI**
  - 破甲 / 穿透：最高 **VII**
  - 火焰附加 / 冲击 / 击退：最高 **V**
  - 抢夺 / 突进 / 快速装填 / 激流 / 耐久 / 横扫之刃：最高 **V**
  - 致密 / 效率 / 亡灵杀手：最高 **VII**
  - 锋利 / 力量：最高 **IX**
  - 多重射击 / 火矢：最高 **III**
  - 实现方式：不改原版 `max_level`。特殊报价会把超上限等级直接写入物品的附魔组件（`ItemEnchantments.Mutable.upgrade` 只会截断到 255）。原版附魔台生成永远不会看到这些等级。
  - 效率数值：物品上的效率 **VI / VII** 等级不变（名称、报价概率、升格门槛照旧），但采矿速度按原版 **VII / IX** 的数值计算（`等级² + 1`：50 与 82）。做法是在物品的 `attribute_modifiers` 组件里追加一条 `mining_efficiency` 的 `add_value` 修饰符（VI +13、VII +32，id `roadtoloop:efficiency_ascension_bonus`），并以原版的 `display: hidden` 隐藏其提示框行。附魔台写入、伊莱斯砧合并、以及 `/roadtoloop fix` 都会按当前等级重算这条修饰符；服务端和无 mod 客户端都按补偿后的速度挖掘。不做旧存档自动迁移，旧物品可用 `/roadtoloop fix` 一键修正。
  - **升格数值（服务端）**：
    - 破甲：V / VI / VII 分别无视当前护甲有效性的 80% / 90% / 100%；I~IV 仍按原版每级 -15%。
    - 穿透：V / VI / VII 分别可共命中 7 / 9 / 11 个生物（VII 按同规律外推）。
    - 致密：VI / VII 每格下落高度 +8 / +14（原版每级 +0.5）。
    - 亡灵杀手：VI / VII 总增伤 +25 / +50（仅对 `#minecraft:sensitive_to_smite` 目标）。
    - 锋利（沿用云端脚本）：VI~IX 总增伤 +10 / +28 / +60 / +120（替换原版 0.5×等级+0.5）。
    - 力量：VI / VII / VIII / IX 分别为无力量伤害的 +250% / +550% / +1100% / +2200%（加成叠在无力量伤害上）；VII 起满蓄力箭矢的无力量基础伤害固定为 8，不再有原版 6~10 的暴击波动。
    - 火矢：II / III 为每秒 2.5 / 6 点火焰伤害、持续 5 秒；III 对火焰免疫或带抗火效果的目标仍每秒 1 点。
    - 火焰附加：III / IV / V 为每秒 2.5 / 5 / 9 点火焰伤害、持续 8 秒；V 对火焰免疫或带抗火效果的目标仍每秒 1.5 点。
    - 冲击：III / IV / V 水平击退 9 / 12 / 15 格，垂直最高上升 1.5 / 1.75 / 2 格。
    - 击退：III / IV / V 水平击退 7 / 9 / 12 格，垂直最高上升 1.25 / 1.5 / 1.75 格。
    - 抢夺：IV / V 的稀有掉落概率（加之后）至少 8% / 15%，首次失败后再以 85% / 90% 尝试一次；装备掉落概率（加之后）至少 16% / 24%；常见掉落数量仍按原版每级上限 +1。原本基础/原版等级概率更高的稀有掉落保留更高值。
    - 快速装填：IV 装填时间 -1.0 秒；V -1.15 秒（0.10 秒；服务端额外保留 1 tick 实现）。
    - 耐久：非盔甲每点耐久消耗实际扣除 1 点的概率为 IV 1/6、V 1/9；盔甲为 IV 50%、V 35%。
    - 横扫之刃：IV / V 额外造成武器基础伤害的 125% / 200%；横扫范围以主目标为中心外扩 1.15×0.35×1.15 / 1.4×0.5×1.4（原版为 1.0×0.25×1.0）。
    - 通用保护（沿用云端脚本）：保护 V 的减伤为 25%、VI 为 50%，并按 VI/V 的数量与顺位提高保护上限；保护 I~IV 以及其他保护类仍按原版系数。
    - 多重射击 II/III、突进 IV/V、激流 IV/V 保持原版。
  - 升格行为通过 Paper 事件与少量 NMS/反射实现：新增伤害类型 `roadtoloop:burning`（火焰，受火焰保护影响）与 `roadtoloop:searing`（不受火焰免疫/抗火阻止的燃烧附加伤害）；抢夺 IV/V 的稀有掉落概率在启用及资源重载时替换实体战利品表的概率条件，装备掉落补掷在 `EntityDeathEvent`；横扫范围通过临时外扩主目标碰撞箱并在 tick 末恢复；快速装填 V 在 `ServerTickStartEvent` 修正装填进度。无 mod 客户端同样生效。
  - 当前实现的边界：耐久 IV/V 只处理玩家物品；击退/冲击的实际位移按平坦地面默认摩擦 0.6 与 MC 物理模拟换算；稀有掉落若原表基础概率更高则不会降为 8%/15%。
  - **升级注意**：插件只在文件缺失时生成默认伤害脚本，不会覆盖已有的 `plugins/RoadToLoop/roadtoloop-damage.script` 与 `roadtoloop-damage-production.script`。0.7.0 的脚本侧升格数值需要随插件一起替换（或把新逻辑合并进现有脚本）；否则新数值不会生效。0.7.0 的默认脚本以云端最新版为基线（锋利 VI~IX、保护 V/VI）。
- **新增自定义附魔**（数据驱动 JSON）：
  - 扩容 `roadtoloop:expansion` —— 胸甲，等级 I–III，额外 +3/+6/+9 个物品栏槽位。
  - 扩容背包界面：装有本模组客户端时，扩容槽位直接绘制在**原版物品栏界面的右侧**，呈 3 列网格，高度与当前容量精确一致（3/6/9 格；容量为 0 时不显示）。这些槽位属于玩家自己的物品栏菜单（容器 id 0），因此拿起、放下以及 Shift 点击移出都沿用普通物品栏交互。服务端只对注册了本模组通道的客户端追加这些额外菜单槽位；没有本模组的客户端保持原版 46 格物品栏菜单，并使用 `/roadtoloop backpack` 的箱子式兜底界面。原先用于独立背包窗口的 **B** 键绑定已移除。
  - 追踪 `roadtoloop:homing` —— 弓/弩，等级 I–III。玩家开始拉弓时，模组锁定准星偏移最小且处于该等级范围与初始半角内的合法目标。该锁定在拉弓过程中转身时依然保留（会按玩家视角校验），并由这一箭继承（之后按箭矢速度校验）。若目标失效、距离超过 1.5 × 范围，或夹角超过该等级半角（20°/25°/30°），锁定即解除。转向使用以角度误差为输入的 PID 控制器，输出上限 60°/s（每 tick 3°）；对目标移动有轻微预判。没有视线检查或避障：若目标在墙后，箭会朝墙飞并撞上。
  - 重振 `roadtoloop:rally` —— 盾牌，等级 I–III，破盾冷却 ×0.9/×0.8/×0.7。
  - 隐身在本版本中有意不实现。
- **特殊附魔名称为粉色渐变**：三个自定义附魔以及任何超过原版最高等级的附魔（例如锋利 X），其名称出现的任何地方都绘制为粉色：物品与附魔书提示框、附魔台报价线索提示框。颜色以该附魔的最高级为基准（升格附魔取升格上限，如保护 VI、锋利 IX；自定义附魔取注册最高级 III）：最高级为 `#FF55FF`，每比最高级低一级就更灰一档（`#E264E1`、`#C673C4`、`#A983A6`，差 3 级及以上统一最灰档），始终是粉紫色。普通附魔保持原版灰色。这仅用于显示（不改变物品数据或服务端逻辑），因此没有本模组的客户端仍看到原版颜色。
- **药水** —— 可在原版酿造台从原版**粗制的药水**（水 + 下界疣）酿造的低阶自定义药水；酿造配方为数据驱动（`data/roadtoloop/recipe/brewing`，由 `tools/generate_potion_recipes.py` 生成，共 62 个文件）。**高阶药水尚未实现**（下界之星药水 = 力量 III + 速度 I + 抗性提升 II，以及力量 III/IV、抗性提升 IV+ 的层级及其长年折磨副作用）。

  | 药水 | 粗制的药水 + | 基础 | 红石（延长） | 萤石（强化） | 效果 |
  |---|---|---|---|---|---|
  | 念力 | 回响碎片 | 1:30 | 3:30 | — | 生效期间 +2.0 格方块交互距离与 +2.0 格实体交互距离（`reachBonusBlock` / `reachBonusEntity`） |
  | 伪翼 | 羽毛 | 3:00 | 8:00 | — | 像鞘翅一样滑翔：空中按跳跃键；烟花按正常方式加速，并在与真实鞘翅相同的条件下结束滑翔（落地、骑乘、飘浮、创造模式飞行、攀爬、碰撞）。**仅限装有模组的客户端**（开始滑翔是客户端行为） |
  | 危险 | 骨粉 | 1:30 | 3:30 | — | 饮用者周围 8 区块生成范围内的敌对生物自然生成尝试会额外进行 `dangerExtraSpawnAttempts` 次掷骰；该范围内自然生成的敌对生物会带有更好的盔甲 / 武器 |
  | 和平 | 危险药水 + 发酵蛛眼 | 1:30 | 3:30 | — | 该范围内敌对生物的自然生成尝试以 `peaceSpawnReduction` 的概率被跳过（伪和平：仍会有部分生物生成） |
  | 发光 | 发光浆果 | 3:00 | 8:00 | — | 为饮用者施加原版发光效果，并在玩家脚下放置 15 级原版 `light` 方块（真实世界光源，所有客户端可见）；玩家移动、效果结束、退出登录或死亡时移除 |
  | 标记 | 荧光墨囊 | 1:30 | 3:30 | — | 饮用者造成的任何伤害都会使目标获得 25 秒原版发光（光灵箭式描边，隔墙可见） |
  | 鳞甲 | 犰狳鳞甲 | 伤害吸收 I，3:00 | — | 伤害吸收 II，3:00 | 原版伤害吸收；重复饮用只会刷新，不会叠加额外生命 |
  | 饱和 | 蜂蜜瓶 | 瞬间 | — | — | 完全恢复饥饿值与饱和度（19 级原版瞬间饱和效果） |

  - 每个版本也都有喷溅（`+ 火药`）与滞留（`+ 龙息`）配方。
  - 转化（发酵蛛眼）：危险 → 和平，发光 ↔ 标记；保持层级（基础/延长），因此使用目标药水自己的时长。
  - 不新增任何药水 / 状态效果 / 物品注册表项：自定义药水就是原版药水物品，带有 `custom_name`（翻译键 + 中文回退）、`custom_color`、**空**的原版 `potion` id 和 `custom_effects`。状态类药水带有不可见的幸运标记（`amplifier` = kind id）；服务端在 `LivingEntity#addEffect` 中拦截它并转换为模组自己的状态，因此幸运效果实际上从不生效。鳞甲 / 饱和包含真实的原版效果。因此原版客户端看到的是被修改的原版药水物品（回退名称；标记在原版提示框中显示为幸运），并从共享的回退侧边栏记分板目标读取自定义状态（标题现为 朔望之路，行格式 `效果 mm:ss`，猩红等级行 `猩红经验等级 <等级>`）。
  - 装有本模组客户端时：提示框会把标记替换为模组的效果名称与时长；自定义状态会以 HUD 图标形式出现在原版效果图标旁，并作为物品栏界面效果面板中的一行，使用模组自绘的 18×18 图标，风格与原版状态效果一致（`assets/roadtoloop/textures/mob_effect/*.png`，由 `tools/generate_potion_icons.py` 生成）。
  - 状态时长按玩家存储（`roadtoloop:potion_status` attachment），且只在玩家在线时计时。死亡、牛奶与 `/effect clear` 会像清除原版效果一样清除它们。
- **伊莱斯砧**
  - 2×2×2 多方块结构：底层 4 块是**任意砧（默认 `#minecraft:anvil`，可用 `eilesAnvilBaseBlocks` 配置）**，另有 4 个顶层位置。顶层位置必须使用本模组的**伊莱斯砧物品**放置（`/roadtoloop anvil [player]` 给予 4 个）；不用该物品、直接用普通岩浆块搭出的结构不再生效。
  - 伊莱斯砧物品是带 `custom_data` 的**原版砧物品**（不新增物品注册表项），名称为 伊莱斯砧。对方块使用它会在真实世界中放置一个**岩浆块**，并记录该位置为伊莱斯方块。因此没有本模组的客户端看到的正是兜底形态：4 个砧 + 4 个岩浆块。
  - 装有本模组时，会注册一个**新的显示方块 `roadtoloop:eiles_anvil`**，但**只在客户端注册**（服务端完全不注册它），且从不存储在服务端世界中。自定义 `roadtoloop:eiles_display` payload 告诉客户端要显示哪些位置/部件：`part=2` 是单个伊莱斯方块；4 个顶部伊莱斯方块 + 4 个底部砧组成 2×2×2 后，锚点位置得到 `part=0`（一个 2×2×2 合并模型：原版砧的形状/主体贴图，加岩浆盖），其余 7 个位置得到 `part=1` 不可见占位。服务端每秒（128 格内）按玩家重发这一显示 payload，结构被破坏时用普通方块更新恢复旧位置。放置/破坏伊莱斯顶部方块、对已激活结构右键（含潜行右键，同样会走到方块使用事件）、以及 `/roadtoloop anvil build` 之后，服务端会在同一游戏刻末尾立即补发一次该 payload（晚于本刻的方块更新与预测确认包），因此客户端渲染前最后拿到的总是显示方块，不会在交互后短暂看到顶部的岩浆回退方块。另外，发给玩家的原版真实方块更新（例如右键后方块使用处理器末尾重发被点方块与相邻方块时携带的岩浆块/铁砧）不再由服务端丢弃，而是由客户端模组拦截：显示中的位置收到的更新先暂存，等下一次 `eiles_display` payload 更新显示集合后，不再显示的位置应用暂存的真实状态，仍显示的位置丢弃暂存更新；服务端在显示集合变空时也会发一次空 payload 供客户端清空集合。没有本模组的客户端永远不会收到该 payload，也不做任何拦截，只看到兜底形态；因为服务端不注册新方块，仅有 Fabric API 的客户端也不会遇到未知注册表项。
  - 破坏伊莱斯顶部方块时，除原版岩浆掉落外，还会向破坏者返还 1 个伊莱斯砧物品。（只有玩家直接破坏才返还物品；爆炸/活塞不返还。）
  - 右键已激活的结构（空手，或未手持伊莱斯砧物品时）会打开**原版砧界面**（`MenuType.ANVIL`；不新增菜单类型）。服务端替换结果逻辑：
    - 即使附魔互斥或不适用于该物品，也可以合并附魔，**只要结果等级低于该附魔的原版最高等级，或最高等级为 1**（例如锋利 IV + 亡灵杀手 IV 允许；锋利 V + 亡灵杀手 V 不允许；多重射击 I + 穿透 I 允许）。对每个已存在且与新附魔冲突的附魔都按同一规则检查。
    - **这里只能写入或合并原版附魔（`minecraft` 命名空间）**：模组自己的附魔（`roadtoloop:expansion`、`homing`、`rally`、`special_protection`）以及第二格中其他模组添加的附魔都会被跳过。升格等级（超过原版最高等级，如锋利 IX）也**不会写入**；写入的等级上限为原版最高等级（最高等级为 1 的保持 1）。
    - 普通砧行为（修复、重命名、兼容附魔、经验消耗和 40 级上限）不变。
    - 每个取出的物品都会标记**烙印**与**灼热**（等级取自配置，默认 I）。已存在的更高等级会保留，不会降低或叠加。
  - 物品标记存储在原生 `custom_data` 中，同时也写为原版 lore 行，因此没有本模组的客户端也能看到并持有它们。结构不会因使用而损坏（与普通砧不同）。
  - 伊莱斯显示方块仅存在于客户端且没有对应物品；它只会通过自定义 payload 作为按玩家的视觉覆盖应用。服务端的方块注册表中只有原版条目。用普通岩浆块搭建的旧 0.3.0 结构不再生效。
  - **烙印** 等级 n：耐久消耗乘以 `0.5n + 1`（烙印 II 使物品可用寿命减半）。小数点数会在耐久损失之间累计在物品的 `custom_data` 中，因此长期平均正好等于该乘数（烙印 I：两次 1 点伤害会先扣 1 点再扣 2 点耐久）。
  - **灼热** 等级 n：物品第一次使用（右键使用、对物使用、攻击，或任何耐久损失）会触发持有者的**灼烧**；只要带灼热物品仍在物品栏或副手中，每 20 tick 就会把该效果刷新为 24 分钟。代价见下文列表。
- **代价** —— 存储在按玩家的 `roadtoloop:cost_status` attachment 中的永久状态。它们**不会**被死亡、牛奶、`/effect clear` 或重新登录移除；只有 `cost clear` 能移除（同时恢复生命枯竭造成的最大生命降低）。死亡时会把该 attachment 复制给重生后的玩家。
  - **永恒虚弱**：无限虚弱（被移除时重新施加）。
  - **沉重**：服务端始终取消疾跑标志。对**没有**本模组的客户端，只会把发出的 `ClientboundSetHealthPacket` 食物值降到 6（原版客户端需要食物 > 6 才能疾跑）；服务端仍使用真实饥饿值进行生命恢复/饥饿，并向该玩家显示一行侧边栏（真实食物值）。**装有**本模组的客户端会收到代价状态，并由客户端 mixin 在本地阻止开始/继续疾跑。不再有任何移动速度修正。
  - **灼烧** 等级 n：带灼热物品首次使用后施加；持续 24 分钟，只要持有者物品栏/副手仍有灼热物品就每秒刷新。每 40 tick（2 秒）扣除 n 点生命值，无视盔甲、附魔保护、抗性提升、状态效果、伤害吸收与无敌；**只有抗火能阻止它**。不会产生击退（伤害类型带 `minecraft:no_knockback`）。创造模式与旁观者不承受该伤害（灼烧状态与计时照常保留，回到生存/冒险后继续扣血）。
  - **衰败**：饥饿值锁定为 1，饱和度锁定为 0。
  - **生命枯竭** 等级 n：每在线 20 分钟，最大生命永久降低 n（可累计；加入时重新应用属性修饰符）。
  - **孤独诅咒** 等级 n：每秒一次，若 10n 格内有任何其他玩家，则半径内每个其他玩家受到 1 点**绝对**伤害（自定义 `roadtoloop:absolute` 伤害类型；无视盔甲、保护附魔、抗性提升、状态效果、伤害吸收、无敌帧与无敌；带 `minecraft:no_knockback`，不会产生击退）。旁观者与死亡玩家不计入目标，创造模式玩家不承受该伤害。
  - **遗忘诅咒**：仅为状态标记 —— **尚未实现**（此前的日出通知已应要求移除）。
  - **失忆**：标记为玩家角色扮演；状态标记仅作为标记。
  - **失语**：若安装了 Simple Voice Chat，玩家的麦克风数据包会被取消（其他人听不到）；打字/聊天仍正常。
  - **心灵损伤**：若安装了 Simple Voice Chat，玩家的麦克风数据包以及**发给**他们的所有语音数据包都会被取消。服务端会把发给他们的文本（聊天/系统消息、标题、副标题、动作栏、已打开界面的标题、伪装聊天）替换为原版 `§k` 乱码，并且他们自己发送的聊天消息与告示牌编辑会在广播/保存前转换为乱码文本。部分客户端界面（物品名称、Boss 栏、记分板/队伍文本、实体名牌）尚未乱码 —— 见已知限制。
  - Simple Voice Chat 是**可选**依赖：构建时以 `compileOnly` 引用其 API，并声明 `voicechat` 入口与 `suggests`；若没有语音模组，插件入口根本不会加载。Paper 版在 `paper-plugin.yml` 中把 `voicechat` 声明为 `dependencies.server` 的 `required: false` + `join-classpath: true`（`load: AFTER`），这样 Paper 插件类加载器能看到 voicechat API，而 voicechat 缺席时插件仍照常加载。
- **自定义伤害结算脚本**
  - 仅服务端。在 `LivingEntity#actuallyHurt`（以及单独重写、不调用 super 的 `Player#actuallyHurt`）开始时——在盔甲、抗性、附魔保护、伤害吸收和扣血之前——由脚本计算 `final_damage`（生命伤害）和 `absorbed_damage`（伤害吸收护盾伤害）。外层 `hurtServer` 检查（无敌、死亡、抗火、盾牌格挡、受伤冷却、冰冻倍率、头盔处理等）与伤害后行为（击退、音效、死亡/不死图腾、事件）保持原版。若脚本被禁用、未加载或执行失败，则使用原版结算（热重载失败会保留上一个有效脚本）。
  - 语言是一个小型 Python 风格子集：注释（`#`）、赋值与 `+=`/`-=`/`*=`/`/=`/`%=`、`+ - * / // % **`、比较、`and`/`or`/`not`、`in`/`not in`、`a if c else b`、`if`/`elif`/`else`、`for`、`while`、`break`/`continue`/`pass`、列表、字典、缩进块与函数调用。没有 `def`、`class`、`import`、lambda、文件/网络访问或任意 Java 访问。单次结算最多执行 100000 条语句，对循环有界并防止挂起。
  - 原始上下文（所有数字均为浮点数，全部是只读快照）：`raw_damage`（进入 `actuallyHurt` 的伤害，已通过上述外层检查）、`target`、`source`、`world`。`target.armor_enchantments` 以 `{slot, item, id, level, max_level}` 列出已装备盔甲上的每个附魔——是原始附魔数据，不是预计算的保护系数。`target.equipment` 包含每个装备槽的物品及其原始附魔列表、伤害与最大耐久；`target.armor_value` 是 `floor(护甲属性)`，`target.toughness_value` 是转成 float 后的韧性——正是原版 `CombatRules` 实际使用的输入；`target.attributes` / `target.attribute_bases` 包含所有实体属性；`target.effects` 包含 `{id, amplifier, duration, infinite, ambient, visible}`。`source` 暴露伤害类型 ID、全部伤害类型标签、常用无视标志（`bypasses_armor`、`bypasses_effects`、`bypasses_resistance`、`bypasses_enchantments` 等）、攻击者/直接实体快照、原始武器物品与位置。`world` 暴露维度、时间、雨天与雷暴。
  - 副作用辅助函数：`hurt_armor(x)`（只调用原版 `hurtArmor` 损耗盔甲耐久）和 `award_resistance_stats(before, after)`（只发放原版 `DAMAGE_RESISTED` / `DAMAGE_DEALT_RESISTED` 统计）。自定义脚本仍可使用原版快捷函数 `vanilla_armor(x)`（原版盔甲/无视/耐久公式）、`vanilla_magic(x)`（原版抗性提升 + 附魔保护）、`vanilla_settle(x)`（按顺序执行两者）直接执行原版公式。内置数学/列表辅助函数包括 `min`、`max`、`clamp`、`abs`、`floor`、`ceil`、`round`、`sqrt`、`pow`、`len`、`range`、`sum`、`int`、`float`、`str`、`bool`，以及 `log`/`print`（单次结算最多 20 条消息，写入服务端日志）。
  - 首次启动时，内置的默认文件会写入 `config/roadtoloop-damage.script`（路径可配置）。**默认代码在脚本中显式重写原版 26.4 伤害结算**：使用 floor 后的护甲、韧性、20 点护甲上限/20% 下限、武器附魔中的破甲、抗性提升效果、所有装备上的保护类附魔及其伤害类型条件、20 点附魔保护上限与伤害吸收；它不调用 `vanilla_armor`/`vanilla_magic`/`vanilla_settle`，只为保留原版副作用调用 `hurt_armor` 与 `award_resistance_stats`。文件头记录了所有变量、辅助函数与限制，并包含注释掉的自定义示例。
  - 热重载：服务端每秒检查一次脚本文件，并原子替换新编译的代码；`/roadtoloop reload` 与 `/roadtoloop damage reload` 会强制重载。该检查在服务端 tick 上运行，因此被 `pause-when-empty-seconds` 暂停的空 26.4 服务器在再次运行 tick 前不会轮询。新的非法代码会报告到日志与 `/roadtoloop damage status`，并继续保持上一个有效脚本。文件加载后删除也会保留上一个有效脚本；下一次显式重载/启动会重新创建默认文件。不新增命令注册项、网络包、客户端功能或依赖。
- **自定义伤害产生脚本**
  - 与结算脚本分开的另一个服务端脚本文件，默认 `config/roadtoloop-damage-production.script`（`damageProductionScriptFile`）。它在伤害交给目标之前运行，输出 `produced_damage` 取代原版在该位置算出的伤害；未启用、尚未加载或执行出错时回退到原版值。默认脚本用脚本显式重写原版 26.4 攻击公式（`kind` 见下），`other` 保持原值。
  - 攻击公式接管点：`Player#attack` 主目标（`player_melee`）、`Player#doSweepAttack`（`player_sweep`）、`Player#stabAttack`（`player_stab`）、非玩家 `LivingEntity#stabAttack`（`stab`）、`Mob#doHurtTarget`（`mob_melee`）、`AbstractArrow#onHitEntity`（`arrow`）、`ThrownTrident#onHitEntity`（`trident`）。其余伤害（摔落、火焰、爆炸、药水、直接调用 `hurtServer` 的伤害等）在 `Player#hurtServer` / `LivingEntity#hurtServer` 入口以 `other` 运行。已由攻击位置算过的同一次调用不会在入口重复运行。
  - 输入与结算脚本相同（`raw_damage`、`target`、`source`、`world`），另有 `weapon`（本次攻击实际使用的武器物品快照，可能是 `None`）与 `attack` 字典：`kind`、`base_damage`，以及按种类提供的 `attack_strength_scale`、`critical`（player_melee）、`cooldown_applied`（player_stab）、`projectile_speed` / `crit_arrow` / `crit_bonus`（arrow）。辅助函数 `enchant_damage(x)`（原版附魔增伤）与 `item_attack_bonus(x)`（原版物品攻击加成）；完整字段见默认脚本文件头。
  - 保持原版：攻击能否发生、暴击与横扫的音效/粒子、击退、饥饿消耗、统计、物品耐久与附魔后置效果、难度缩放、无敌帧与盾牌格挡。脚本只决定伤害数值；箭的暴击随机加成以 `crit_bonus` 给出，自定义公式可自行忽略。
  - 两个脚本共用 `damageScriptHotReload` 与服务端 tick 重载任务；`/roadtoloop damage reload` 同时重载两个脚本，`/roadtoloop damage status` 分别显示两个脚本的开关/文件/版本/错误。
- **猩红经验**
  - 每名玩家独立的等级/进度池，使用原版经验曲线。
  - 玩家死亡时，其全部猩红经验（当前等级 + 进度按原版曲线换算为点数）以猩红经验球掉落，猩红等级/进度清零。任何玩家都能吸收这些经验球；吸收会增加猩红经验，绝不会喂给经验修补或原版经验。除非开启 `dropCrimsonOnKeepInventory`，否则遵守 `keepInventory`。
  - 自定义猩红 HUD 条只在玩家至少吸收过一次猩红经验后显示。它直接绘制在**原版经验条上方、生命/饥饿行下方**（5 px 条 + 1 px 间距）。显示时，生命、饥饿、盔甲、空气与坐骑生命行通过 Fabric 的状态栏高度注册表上移 6 px（手持物品提示与叠加消息跟随新的堆叠高度）。解锁后，原版等级数字下移 2 px 并继续绘制在猩红条上方；猩红等级数字居中绘制在原版数字正上方（间距 1 px），因此两个数字从不重叠。
  - 附魔台特殊报价要求显示等级（`costs[slot]`）作为猩红等级门槛，每次使用消耗 `slot + 1` 级猩红等级（1/2/3）——与原版实际从普通等级中扣除的数量相同。普通等级/青金石行为保持原版。
  - 装有本模组客户端时，特殊报价行会在原版绿色等级要求数字左侧显示猩红等级要求，并在左侧等级图标旁显示每次使用的猩红消耗（1/2/3）；其提示框按原版 `+ N级经验` 风格追加一行猩红信息（`+ 3级猩红经验`），玩家不足时则显示红色的猩红等级要求。玩家缺少所需猩红等级时该选项置灰且不可点击，与原版等级不足的外观一致。原版/无模组客户端保持原版显示；服务端仍会拒绝点击。
  - 对**没有**本模组的客户端：侧边栏记分板目标显示猩红等级（仅对至少吸收过一次的无模组玩家），行格式 `猩红经验等级 <等级>`；药水状态行格式 `效果名 mm:ss`、沉重显示 `饱食度 <值>`（不再带玩家名）；未吸收过猩红经验的玩家即使有药水侧栏，也不会显示猩红等级；猩红经验球看起来像原版经验球；附魔台的红色符文效果以红色尘埃粒子呈现，并少量叠加红色药水涡旋粒子（`ENTITY_EFFECT`）与红→暗红变色尘粒（`DUST_COLOR_TRANSITION`）这两种原版粒子。
- **特殊书与原版书架**
  - 特殊书 = 带 `custom_data` 标记与自定义名称的原版 `minecraft:book`，并为装有模组的客户端提供动态红光模型。尚无计划中的获取方式；使用 `/roadtoloop book`（管理员）。
  - 右键原版书架会打开一个单格书架界面。装有模组的客户端获得熔炉风格界面：原版熔炉背景、上方 64x64 书架面板、一个居中的书架槽位，以及下方标准玩家物品栏。没有本模组的客户端获得带 8 个锁定槽位的单行箱子兜底界面。模组界面有意复用现有箱子菜单类型 + 打开后的标记数据包——注册新菜单类型会同步给所有客户端，导致原版/无模组客户端无法进入服务器。
  - 最多计算 15 个有效书架；优先计算特殊书架（k = min(15, 有效特殊书架数)）。
  - 满 15 个书架时，第三档报价可能以 `min(1, k/15 × maxSpecialChance)` 的概率被特殊报价替换/增强。触发、候选选择和等级由附魔种子、槽位和 k 确定性地决定。
  - 盾牌在原版 26.4 中没有 `ENCHANTABLE` 组件，放进附魔台后原版会清空三档报价、无法附魔。本模组在附魔台满足特殊报价条件（15 个有效书架、至少一个特殊书架且本次种子能产生特殊报价）时，为盾牌只显示第三档特殊报价（重振等），其余两档清空；不满足条件时盾牌仍不可附魔。
  - 强制执行候选附魔的兼容性；冲突的原版概念会从报价中移除。线索始终显示特殊附魔。
  - **斧头的升格特殊报价池只保留工具类**：原版锋利（`#minecraft:enchantable/sharp_weapon`）与亡灵杀手（`#minecraft:enchantable/weapon`）都把斧头算作可附魔物品，但它们对斧头不是主要适用物品（`primary_items` 为 `#minecraft:enchantable/melee_weapon`，只有剑与矛）。因此斧头的升格候选额外要求原版 `isPrimaryItem`：目前只有效率（V→VII）与耐久（III→V），锋利、亡灵杀手等武器类升格不会出现在斧头特殊报价中；斧头仍保留原版 ≤ V 的锋利/亡灵杀手。其他物品的升格候选仍按 `canEnchant` 筛选。
  - 装有模组的客户端会持续获知附近特殊书架的位置（不是只在附魔台界面打开时），并按**来源书架**为每个原版附魔符文着色：从装有特殊书的书架飞出的符文为红色，普通书架的符文保持原版颜色。无模组客户端则在其使用的附魔台周围看到红色尘埃粒子，外加少量原版红色药水涡旋与变色尘粒（仅发给该玩家）。

## 客户端兼容性

- 本模组装于 Paper 服务端与可选 Fabric 客户端：原版客户端玩家可以加入并游玩；只有在客户端注册了通道时才会发送自定义 payload。
- 客户端模组进服后会主动发送 `roadtoloop:handshake`（VarInt 协议版本，当前为 1）。Paper 插件只在收到握手后把该玩家当作模组客户端。
- 不新增共享注册表的物品、方块、实体、药水或状态效果。特殊书是原版书，猩红经验球是原版 `ExperienceOrb`，自定义药水是原版药水物品（见上文“药水”）。
- 仅客户端功能：猩红 HUD、物品栏界面内的扩容区域（客户端渲染 + 追加到玩家自己物品栏菜单的客户端显示槽位；服务端只为模组客户端追加匹配槽位）、特殊书模型、猩红经验球渲染器、符文红色粒子着色、自定义药水提示框效果行、带模组自备图标的药水状态 HUD/物品栏行，以及开始伪翼滑翔（原版客户端没有鞘翅时无法开始鞘翅飞行）。所有自定义药水效果本身由服务端权威判定，除伪翼滑翔外对原版客户端也有效。

## 构建

本仓库使用的环境：

- JDK 25（`D:\Java\jdk-25.0.4.1+1`）
- Gradle 用户目录 `D:\Gradle\home`
- Fabric Loom 1.19-SNAPSHOT、Minecraft 26.4、Fabric Loader 0.20.1、Fabric API 0.169.4+26.4

```powershell
$env:JAVA_HOME='D:\Java\jdk-25.0.4.1+1'
$env:GRADLE_USER_HOME='D:\Gradle\home'
.\gradlew.bat -p fabric build
```

Jar：`fabric/build/libs/roadtoloop-0.6.1.jar`（可选客户端，放进玩家客户端 `mods/`）。客户端仅含客户端逻辑与协议/数据类，不再提供服务端 Mixin 或服务端入口；没有自动部署任务。

## Paper 26.4 插件

服务端逻辑在 `paper/` 独立 Gradle 子工程（Paper API `26.4.build.71-alpha` / paperweight userdev，Java 25），是插件本体；`fabric/` 只保留客户端功能（HUD、界面、模型、粒子等），客户端与服务端之间沿用原有的 `roadtoloop:*` payload 通道。

```powershell
$env:JAVA_HOME='D:\Java\jdk-25.0.4.1+1'
$env:GRADLE_USER_HOME='D:\Gradle\home'
.\gradlew.bat -p paper build
# 产物：paper/build/libs/RoadToLoop-Paper-0.7.0.jar
```

- **模块结构**：`paper/src/main/java` 包含全部服务端源码（Paper 平台层在 `paper/` 子包，平台无关逻辑在同包的共享类）；`fabric/src/main/java` 只包含客户端包、客户端 Mixin、协议 payload 及其所需的数据类，`fabric.mod.json` 声明 `environment: "client"`。两个模块独立构建，Paper 模块已不再引用 Fabric 源码。
- **客户端判定（握手）**：Fabric 客户端在 `ClientPlayConnectionEvents.JOIN` 主动发送 `HandshakePayload`（`roadtoloop:handshake`，VarInt 协议版本 1）。Paper 插件收到后把该玩家标记为模组客户端，再执行依赖它的入服动作（扩容栏位、状态同步、伊莱斯砧显示），并重发真实生命/饥饿值。未握手的玩家全程按原来的“仅服务端装 mod”兜底行为处理：原版界面 + 计分板/粒子/假饥饿值等。
- **注册表**：自定义附魔 `roadtoloop:expansion` / `homing` / `rally`、伤害类型 `roadtoloop:absolute` 及其 `bypasses_*` 标签在 Paper 启动引导（`bootstrapper`）阶段通过 Registry Events API 注册，不再需要 datapack JSON；62 个酿造配方通过 `Bukkit.getPotionBrewer().addPotionMix` 注册。
- **配置与数据**：配置文件为插件数据目录下的 `plugins/RoadToLoop/roadtoloop.properties`；伤害脚本为 `plugins/RoadToLoop/roadtoloop-damage.script` 与 `plugins/RoadToLoop/roadtoloop-damage-production.script`。旧的 `config/roadtoloop*` 不会自动迁移，需手工移到 `plugins/RoadToLoop/`。玩家状态（猩红经验、代价、药水状态、扩容背包）保存在玩家 Bukkit PDC（JSON 编码，沿用原数据 record 的 CODEC）；**不迁移** Fabric attachment 旧数据。
- **命令**：`/roadtoloop` 子命令语义不变；管理员权限节点为 `roadtoloop.admin`（默认 OP，不读 OP 等级）。`debug=true` 的 `/roadtoloop debug ...` 测试命令暂未移植。
- **已知平台差异**：
  - 没有 Mixin：心灵损伤只对聊天/告示牌等事件可拦截的文本乱码，标题、副标题、动作栏、Boss 栏、已打开界面标题保持可读；伊莱斯砧的真实方块更新拦截改由客户端模组完成（0.6.1 起），Paper 插件不需要丢包；≤0.6.1 的旧客户端在 Paper 上仍可能有极短一帧闪回岩浆块。
  - 扩容栏位通过 NMS 重建玩家 `InventoryMenu`（替换为带 9 个额外槽位的子类并整包同步）实现，需要模组客户端；无模组客户端仍走 `/roadtoloop backpack` 箱子兜底。
  - 沉重对无模组客户端的饥饿值遮盖改为每个 tick 重发被压到 6 的生命包，不再拦截原版发出的每个生命包。
  - 危险/和平药水的生成影响、心灵损伤语音过滤依赖 Paper 事件/Simple Voice Chat Bukkit 插件；语音集成仅在检测到 `voicechat` 插件时加载。
  - 未在 Fabric 与 Paper 间迁移旧玩家数据；纸面版本为 0.7.0。

## 配置

首次启动时会创建 `config/roadtoloop.properties`（Paper 版为插件数据目录下的 `plugins/RoadToLoop/roadtoloop.properties`）。默认值：

| 键 | 默认值 | 含义 |
|---|---|---|
| `maxSpecialChance` | `1.0` | `p = min(1, k/15 × 此值)` |
| `specialSlot` | `2` | 可产生特殊报价的报价槽位 |
| `specialLevelByK` | `true` | 按 k 缩放允许的特殊等级 |
| `dropCrimsonOnKeepInventory` | `false` | 开启 `keepInventory` 时仍掉落猩红经验球 |
| `scoreboardFallback` | `true` | 向符合条件的无模组客户端显示侧边栏记分板（猩红等级与自定义药水状态） |
| `reachBonusBlock` | `2.0` | 念力生效时增加的方块交互距离 |
| `reachBonusEntity` | `2.0` | 念力生效时增加的实体交互距离 |
| `dangerExtraSpawnAttempts` | `2` | 危险饮用者生成范围内每区块额外的敌对自然生成尝试次数 |
| `peaceSpawnReduction` | `0.75` | 和平饮用者生成范围内一次敌对自然生成尝试被跳过的概率 |
| `potionScoreboardFallback` | `true` | 在无模组客户端的兜底侧边栏中显示自定义药水状态 |
| `debug` | `false` | 注册 `/roadtoloop debug ...` 测试命令 |
| `eilesAnvilBaseBlocks` | `#minecraft:anvil` | 伊莱斯砧 2×2 底层的方块 ID / `#标签`，以逗号分隔（顶层始终回退为岩浆块，并要求使用伊莱斯砧物品） |
| `eilesAnvilBrandLevel` | `1` | 从伊莱斯砧取出的物品所附加的烙印等级 |
| `eilesAnvilScorchLevel` | `1` | 从伊莱斯砧取出的物品所附加的灼热等级 |
| `damageScriptEnabled` | `true` | 启用自定义伤害结算脚本；默认脚本用脚本显式重写原版结算公式 |
| `damageScriptFile` | `roadtoloop-damage.script` | 结算脚本文件路径；相对路径按配置目录解析 |
| `damageProductionScriptEnabled` | `true` | 启用自定义伤害产生脚本（攻击公式与进入 `hurtServer` 前的数值）；默认脚本显式重写原版攻击公式 |
| `damageProductionScriptFile` | `roadtoloop-damage-production.script` | 产生脚本文件路径；相对路径按配置目录解析 |
| `damageScriptHotReload` | `true` | 每秒检查两个伤害脚本文件并热重载变更的代码 |

## 命令

- `/roadtoloop book [player]` —— 给予一本特殊书（OP）。
- `/roadtoloop anvil [player]` —— 给予 4 个伊莱斯砧物品（用于顶层的带标记砧物品；OP）。
- `/roadtoloop anvil build <x> <y> <z>` —— 管理员/测试辅助：在该锚点放置完整的 4 砧 + 4 标记顶层伊莱斯砧结构（OP）。
- `/roadtoloop backpack` —— 打开箱子式扩容兜底界面（所有玩家；面向没有本模组的客户端——模组客户端改用物品栏界面）。
- `/roadtoloop fix` —— 按物品当前的效率等级重算自己**全背包**物品的采矿速度补偿（所有玩家，无权限，只作用于执行者自己）。
- `/roadtoloop xp get [player]`、`xp add <points> [player]`、`xp set <level> [player]`、`xp unlock [player]` —— OP。
- `/roadtoloop potion give <kind> [version] [form] [player]` —— OP。`kind`：`reach`、`fake_wings`、`danger`、`peace`、`glow`、`mark`、`scales`、`saturation`；`version`：`base`（默认）、`long`、`strong`；`form`：`potion`（默认）、`splash`、`lingering`。
- `/roadtoloop potion status [player]`、`/roadtoloop potion clear [player]` —— OP。
- `/roadtoloop cost give <kind> [level] [player]` —— OP。施加一个永久代价。`kind`：`eternal_weakness`、`heaviness`、`scorch`、`decay`、`aphasia`、`mind_damage`、`life_drain`、`amnesia`、`forgetting_curse`、`loneliness_curse`；`level` 默认为 1（无等级的 kind 会忽略）。
- `/roadtoloop cost clear [player]` —— OP。清除所有代价状态，并恢复生命枯竭造成的最大生命损失。
- `/roadtoloop cost status [player]` —— OP。列出当前生效的代价，包含剩余灼烧 tick / 累计生命枯竭降低量。
- `/roadtoloop cost item <brand|scorch> <level>` —— OP。设置手中物品的烙印或灼热等级（0 表示移除）。
- `/roadtoloop reload` —— 重载配置（OP）。同时重新读取伊莱斯砧方块列表并强制重载两个伤害脚本。
- `/roadtoloop damage reload` —— 立即重新读取伤害结算与伤害产生脚本；若文件缺失则重新创建对应的默认文件（OP）。
- `/roadtoloop damage status` —— 分别显示两个伤害脚本的启用/热重载状态、脚本文件、已加载的版本/时间以及最近一次加载/运行错误（OP）。
- `debug=true` 时，仅 OP 可用的 `/roadtoloop debug ...` 命令：`putbook`、`scan`、`openenchant`、`openshelf`、`setitem`、`click`、`state`、`dropcrimson`、`expset`、`expinfo`。

## 本次会话中的验证结果

升格数值（0.7.0）：

- `./gradlew -p paper build` 通过；`DamageScriptEngineTest` 新增破甲 V/VI/VII、亡灵杀手 VI/VII、致密 VI/VII、横扫之刃 IV/V、力量 VI~IX 的默认脚本断言，`AscensionRulesTest` 覆盖耐久概率、火焰参数、穿透、抢夺目标与击退/冲击位移模拟，全部测试通过。
- 在隔离的 Paper 26.4-71 副本（端口 25580，仅装 `RoadToLoop-Paper-0.7.0.jar`）启动：默认伤害脚本生成并加载为第 1 版；启动日志确认 `roadtoloop:burning` / `roadtoloop:searing` 注册成功；日志显示 `Applied looting IV/V rare-drop overrides to 11 loot pools`；RCON 执行 `/roadtoloop damage status` 报告两个脚本均已加载、无错误。
- 实机联调（模组 Fabric 客户端 + 共享 Paper 26.4-71 测试服）通过：修复握手后 `ExpansionInventory.attachServerSlots` 未重新挂上 `ContainerListener`/`ContainerSynchronizer` 的问题后，`/give`、`/roadtoloop book` 与拾取等获得的物品能正常显示在客户端；同时把测试服旧默认伤害脚本替换为 0.7.0 新脚本后，力量 VIII 满蓄力按无力量基础伤害 8 点乘以 12 生效，满蓄力不再保留原版 6~10 的随机波动，其余脚本侧数值也随新脚本加载。

Paper 移植（0.6.1）：

- Fabric：`./gradlew build` 通过，全部测试通过。
- Paper：`./gradlew -p paper build` 通过；在独立的 Paper 26.4-71 服务器（端口 25580，`server/26.4-paper-migrate-test` 的空白副本）上启动，插件正常加载，`roadtoloop:expansion`/`homing`/`rally` 与 `roadtoloop:absolute` 注册成功（启动日志校验可附魔胸甲/弓/盾牌），伤害脚本默认文件生成并加载；RCON 执行 `/roadtoloop reload`、`/roadtoloop damage status` 正常返回。配置文件、伤害脚本已改为插件数据目录 `plugins/RoadToLoop/` 下，`./gradlew -p paper build` 通过；测试服原有 `config/roadtoloop*` 已移到 `plugins/RoadToLoop/`，重启 0.6.1 后日志确认两个伤害脚本从 `plugins/RoadToLoop/` 加载，`config/` 下不再生成 roadtoloop 文件。
- 模组客户端（真实 Fabric 客户端 + Paper 26.4-71，2026-12-23）：补齐客户端 `roadtoloop:handshake` 的 C2S 载荷注册后，进服握手被正确识别；无模组侧栏的 `rtl_crimson` 队伍成员与分数行会被移除（模组客户端不再残留“朔望之路”标题；`getPlayersTeam` 查询修复）；死亡掉落的猩红经验球可拾取并增加猩红经验，且不与普通经验球合并。`RoadToLoop-Paper-0.6.1.jar` 与 `roadtoloop-0.6.1.jar` 的构建及测试均通过。
- 尚未完成：无模组客户端完整的界面与玩法实机联调仍需逐项复测；Paper 版的客户端侧行为以 Fabric 侧既有验证为准。

本地独立 Fabric 26.4 服务器（端口 25568）加上装有模组的 Fabric 客户端，以及一个仅有 Fabric API（没有 roadtoloop）的客户端：

- 15 个书架围成一圈并放入 15 本特殊书，保证生成了特殊报价（`costs[2] = 30`）并应用了特殊附魔。按现行规则，显示等级是猩红门槛，每次使用消耗 `slot + 1` 级猩红等级；下面的猩红门槛测试验证了扣减（30 → 27）。
- 猩红门槛（独立 Fabric 26.4 服务器端口 25579 + 模组客户端，zh_cn，15 个特殊书架，特殊报价 `costs[2] = 30`）：第三行在原版绿色等级要求 `30` 的左侧显示猩红要求 `30`，左侧等级图标旁显示每次使用的猩红消耗 `3`；猩红等级为 5 时该行像原版等级不足一样置灰（槽位/等级精灵禁用、不可点击），提示框以红色显示 `猩红等级要求：30`；猩红等级为 30 时该行激活，猩红数字为猩红色，提示框列出 `花费：3颗青金石`、`+ 3级经验`、`+ 3级猩红经验`。服务端在猩红等级 30 时的调试点击返回 `true`，猩红 30 → 27，原版等级 100 → 97（3 级）；猩红等级 3 时点击返回 `false` 且不扣费。
- 普通槽位点击正常，不消耗猩红等级。
- 拾取猩红经验球为猩红池增加 100 点（`70 级 → 70 级 21%`）。
- 扩容 II 提供 6 格容量；存放的物品正常显示；取下胸甲会掉落溢出物品并显示容量 0。
- 无模组客户端成功加入；没有发送自定义 payload。其猩红分数可在服务端目标以及面向无模组玩家的观察者队伍中看到。
- 拾取时解锁：清除已吸收标记后，管理员 `xp set 10` 仍保持 false；拾取 10 点猩红经验球后变为 true 并推进等级/进度。
- 死亡掉落：3 级（27 点）玩家的猩红数据在死亡后归零；强制加载测试区块后，掉落的猩红经验球存在且 Value 为 27。
- 熔炉式书架界面：模组客户端显示上方书架面板与单格书架槽位，下方为标准玩家物品栏；仅有 Fabric API 的客户端显示原版单行箱子界面。两者在同一服务器上打开；由于没有注册自定义菜单类型，无模组客户端不受影响。
- 客户端启动无错误地加载了 roadtoloop 资源包与所有 mixin，包括猩红门槛提示框/按钮 mixin。
- 按书架着色符文（独立 Fabric 26.4 服务器端口 25568 + 模组客户端，附魔台周围一圈书架）：只有 `(0, 100, 2)` 的书架放有特殊书，圈内其他书架为普通书架时，在附魔台界面**关闭**的情况下也能在世界中看到原版符文粒子；来自特殊书架的符文为红色，来自普通书架的符文保持白色。服务端每次扫描发现附近特殊书架位置变化时都会发送，不再要求玩家打开附魔台菜单。单测覆盖了符文来源计算（包括原版浮点边界舍入）与按书架匹配。
- 物品栏界面内的扩容区域（独立 Fabric 26.4 服务器端口 25581 + 模组开发客户端 + 仅有 Fabric API 的客户端）：模组客户端在原版物品栏窗口右侧显示扩容区域，扩容 III 时为 3×3 格、II 时为 3×2、I 时为 3×1；取下胸甲后区域隐藏（存放的物品堆叠掉落/被重新拾取），重新装备后恢复，重生后区域仍在。无模组客户端穿着扩容 III 胸甲成功加入，保持原版物品栏界面（无扩容区域），并使用 `/roadtoloop backpack` 作为箱子式兜底。`./gradlew build` 通过，包含新的布局/槽位单测。
- 所有模组 ID、命名空间、命令、配置/资源路径与类名都已同步为 `roadtoloop`。这是破坏性数据变更：旧的 `cosmosench`/`syzygypath` 世界数据不会迁移。
- 特殊附魔名称颜色：按距该附魔最高级差几级取粉色阶（最高级 `#FF55FF`，逐级更灰至 `#A983A6`），`./gradlew build` 通过，包括 `EnchantmentUtilTest` 对取色阶与最高级夹取的断言；实机外观待在测试服目视确认。此前的统一粉色曾在独立 26.4 测试服务器上由用户目视确认。
- 药水（独立 Fabric 26.4 服务器端口 25590 / RCON 25591，新世界，+ 模组客户端）：`./gradlew build` 通过，包括 `ModPotionsTest`（设计时长——3:30 = 4200 tick——内容往返与 62 个酿造配方文件与 Java 定义一致）。在实际服务器上，`粗制的药水 + 回响碎片` 酿出了念力药水（自定义名称、颜色、隐藏的幸运标记 amplifier 0、时长 1800），`+ 红石` 生成了延长版本；该实机检查是在延长时长仍为 5400 时进行的，因此发现问题并修正为 4200（配方已重新生成，单测断言 4200）。在模组客户端饮用念力药水后应用了念力状态（RCON `potion status` 显示其倒计时），并将方块/实体交互距离从 4.5/3.0 提升到 6.5/5.0（生存模式）。客户端提示框显示 `Potion of Reach` / `Reach (01:30)` 而非标记，HUD 显示药水状态图标。
- 实机测试后的后续修复：用户报告只有自定义状态时，物品栏效果面板会保持空白直到添加原版效果——原版 `EffectsInInventory#extractRenderState` 在没有原版效果时会提前 `return`，而 `TAIL` 只覆盖方法最后一个返回点，因此注入点移到了 `HEAD`。用户还要求状态图标不要复用原版效果精灵；按原版像素风格绘制了五个自己的 18×18 图标（`reach`、`fake_wings`、`danger`、`peace`、`mark`），并通过 `PotionKind#iconSprite()` 接入。包含这两项改动的最终构建编译通过且单测通过；物品栏面板与新图标的最后一次游戏内确认留给测试者。
- 伪翼后续修复（0.2.1）：移除了烟花加速拦截器，因此烟花现在会像真实鞘翅一样加速伪翼滑翔。`LivingEntityFallFlyingMixin` 仍然只跳过“每 20 tick 随机损坏一个滑翔物品”的代码块（没有滑翔物品时列表为空），但现在会执行与原版相同的 `canGlide()` 终止检查（落地、乘客、飘浮、创造模式飞行会通过 `stopFallFlying()` 结束滑翔），并每 10 tick 触发相同的 `ELYTRA_GLIDE` 游戏事件；`travelFallFlying` 中的碰撞/攀爬终止保持原版。`./gradlew build` 通过。

- 伊莱斯砧与代价（0.3.0）：`./gradlew build` 通过，包括新单测（`EilesAnvilRulesTest` 针对“非最高级或最高级为 1”的可写入规则、`CostStatusDataTest` 针对代价 attachment 编解码、`ItemCostsTest` 针对罗马数字）。一次独立的 `./gradlew runServer`（Fabric 26.4，端口 25665，新世界）加载了模组、所有服务端 mixin（`AnvilMenuAccessor`、`ItemStackCostMixin`、`PlayerCostMixin`）、`roadtoloop:absolute` 伤害类型以及新增的原版伤害类型无视标签，无错误到达 `Done` 后停止。**尚未实机测试**：搭建多方块并使用其砧界面（包括原版客户端预览）、取出带烙印/灼热的物品、灼烧的触发/刷新/伤害时序、烙印耐久、沉重疾跑兜底、孤独诅咒伤害以及代价命令。（0.3.0 的语音/文本占位实现已被下方 0.4.0 取代。）
- 伊莱斯砧与代价、语音与乱码（0.4.0）：`./gradlew build` 通过，包括新的 `EilesAnvilDataTest`（已保存数据编解码）与 `MindDamageTextTest`。一次独立 Fabric 26.4 开发服务器（端口 25666，**装有 Simple Voice Chat**）初始化了 roadtoloop，加载了 voicechat 插件 id `roadtoloop`、已保存数据类型，并无错误到达 `Done`。实机客户端检查：0.4.0 模组客户端用 `/roadtoloop anvil build 0 100 0` 搭建结构，并渲染出带岩浆盖的合并 2×2×2 砧；右键它打开了原版砧界面；mods 文件夹为空的无模组客户端加入后看到了兜底的 4 砧 + 4 岩浆块。给该无模组玩家施加 `沉重` 后，客户端栏显示饥饿 **6**，而侧边栏 `饱食度` 行显示真实 **17**（服务端保留真实饥饿值并每秒发送强制生命包）。给模组玩家施加 `心灵损伤` 并发送聊天后，服务端→客户端聊天与玩家自己的聊天都显示为原版 `§k` 字符。**注册表同步修复**：早期一个在服务端注册显示方块的 0.4.0 构建会让仅有 Fabric API 的客户端因 “Received a registry entry that is unknown to this client” 被踢出；最终构建**只在客户端**注册该方块，并通过 `EilesDisplayPayload` 发送其状态。最终构建复测：仅有 Fabric API 的客户端（fabric-api jar，无 roadtoloop）成功加入，模组客户端仍渲染合并模型（夜视下俯视）。**最终仅客户端注册构建尚未实机测试**：砧菜单、放置/破坏伊莱斯砧物品以取回物品、`沉重` 的模组客户端疾跑阻止、语音麦克风/收听取消（已确认插件加载，未测音频）、告示牌文本乱码、标题/副标题/动作栏/打开界面标题乱码，以及精确的无模组兜底视图（兜底逻辑/服务端世界存储未变）。
- 追踪箭空指针崩溃修复（2026-12-19）：26.4 的 `AbstractArrow#getWeaponItem()` 对未记录武器的箭（骷髅/发射器/旧箭/武器损坏后）返回 `null`，原实现直接传给 `EnchantmentUtil.level` 导致 `stack.isEmpty()` NPE，服务端 tick 崩溃（云端崩溃日志 `HomingHandler.onArrowTick` / `EnchantmentUtil.level`）。现在 `EnchantmentUtil.level` 把 `null` 栈与空栈同等视为 0 级，`HomingHandler.onArrowTick` 在武器为空时清除该箭状态并直接返回；新增单测 `EnchantmentUtilTest.nullOrEmptyStackHasNoEnchantmentLevel` 覆盖这两种输入，`./gradlew build` 通过。真实追踪箭逻辑不变；本次未实机复测。
- 盾牌附魔台重振（2026-12-20）：`./gradlew build` 通过（全部单测通过）。独立 `./gradlew runServer`（Fabric 26.4，工作树内独立世界，端口 25701）启动到 `Done` 并加载了 `EnchantmentMenuMixin` 的三个新增重定向（`isEnchantable`、`getEnchantmentCost`、`selectEnchantment`），无 mixin 注入错误后已停止。**尚未实机测试**：把盾牌放入满 15 个特殊书架的附魔台，确认第三档只出现特殊报价（重振或升格耐久）且点击写入附魔、不满足条件时仍无报价；模组客户端与仅 Fabric API 客户端的界面显示也待实机确认。
- 自定义伤害产生脚本（0.5.0，2026-12-20）：`./gradlew build` 通过，包括 `DamageScriptEngineTest` 的默认产生脚本公式断言（player_melee / player_sweep / player_stab / stab / mob_melee / arrow / trident / other，含空手与暴击箭加成）与 `produced_damage` 校验，以及 `DamageScriptManagerTest` 的两个脚本各自默认生成、独立开关、独立热重载/语法错误保留上一有效版本、运行错误按阶段记录。独立 Fabric 26.4 开发服务器（端口 25670，RCON，超平坦世界）无 mixin 错误启动，两个默认脚本都加载为第 1 版。实机 RCON 检查：默认脚本下 `/damage` 4 点使猪 10 → 6（`other` 保持原值）；把产生脚本改为 `produced_damage = raw_damage * 2` 后 `/damage` 2 点使猪 6 → 2（产生值 4 再经结算）；改为 `produced_damage = missing_var` 后伤害回退为原版 1 点（猪 2 → 1），`/roadtoloop damage status` 单独记录「伤害产生脚本」的运行错误；直接写入 `produced_damage = raw_damage * 3` 后不执行命令，约 1 秒内自动热重载（产生脚本第 2 版），`/damage` 2 点使猪 10 → 4；`/roadtoloop damage reload` 报告两个脚本各自的版本。模组客户端（0.4.0 jar）加入同一开发服后，用测试期临时命令在服务端调用 `Player#attack` / `Player#stabAttack` / `LivingEntity#stabAttack`（测试后命令已移除）实测：钻石剑满蓄力近战 20 → 13（7 点），锋利 V 钻石剑原版 `raw_damage = 10`，默认产生脚本同样 20 → 10 且状态无运行错误；钻石剑横扫主目标 20 → 13.112、副目标 20 → 19.06（7 / 1 点经僵尸 2 点护甲结算）；玩家突刺 4 点（cooldown 生效）20 → 16；僵尸空手突刺 4 点（weapon 为 `None`）20 → 16；僵尸空手近战每击 3 点（村民 100 → 85，约 5 击）；只对 `mob_melee` ×2 的脚本使僵尸每击 6 点（村民 100 → 88，约 2 击）；无武器落箭（damage 2、速度 0.2）20 → 19；落下的三叉戟 20 → 12（8 点）。各攻击位置的日志确认了 `attack.kind`、`base_damage`、`attack_strength_scale`、`critical`、`cooldown_applied`、`projectile_speed`、`crit_arrow`、`crit_bonus` 与 `weapon` 的取值；未用真实鼠标/键盘触发攻击，未实测带弓的箭、暴击箭随机加成与带 `item_attack_bonus` 的物品（这些路径由单测覆盖）。
- 自定义伤害脚本（2026-12-19）：`./gradlew build` 通过，包括 `DamageScriptEngineTest`（Python 风格控制流/集合/运算符/函数、默认脚本、原始盔甲附魔列表、输出校验、步数限制）与 `DamageScriptManagerTest`（默认文件生成、热重载、非法重载回退、缺失文件回退/重新生成、运行时错误状态）。独立 Fabric 26.4 开发服务器（端口 25670，RCON）同时加载 `LivingEntityDamageScriptMixin` 与 `PlayerDamageScriptMixin` 并无错误启动；首次启动写出 `config/roadtoloop-damage.script` 并加载 revision 1。实机 RCON 检查：默认脚本使僵尸在 `/damage ... 4` 下从 20 降到 16 生命；把有效代码替换为 `final_damage = 1` 并执行 `/roadtoloop damage reload` 后，僵尸受到的 4 点伤害变为 20 → 19；热重载 `final_damage = 2`（revision 2）使猪受到的 4 点伤害变为 10 → 8；热重载 `final_damage = len(target.armor_enchantments)`（revision 3）后，装备保护 IV 钻石胸甲的僵尸受到 4 点命令伤害只掉 1 点生命，确认原始盔甲附魔列表已填充；热重载 `absorbed_damage = min(target.absorption, raw_damage)`（revision 4）后，带有伤害吸收 V（20 点吸收）的猪吸收了 4 点，生命保持 10 而吸收降到 16。旧 jar 的 0.4.0 模组客户端加入同一服务器：在 `final_damage = 3` 且 `natural_health_regeneration=false` 时，`/damage EilesTester 4` 使玩家生命从 19.5 变为 16.5，确认了单独的 `Player#actuallyHurt` 重写路径。`/roadtoloop damage status` 报告了已加载文件与 revision。服务器 tick 循环运行时验证了自动热重载（该空测试服务器设置 `pause-when-empty-seconds=0`）。未实机测试：死亡/不死图腾、击退与受伤音效路径，以及实机服务器上的热重载失败（单测覆盖了后者）。默认代码随后改为在脚本中显式重写原版结算（不再调用 `vanilla_armor`/`vanilla_magic`/`vanilla_settle`，只为原版副作用调用 `hurt_armor` 与 `award_resistance_stats`），并在新的独立 Fabric 26.4 开发服务器上复测：无甲猪在 4 点 `player_attack` 下 10 → 6；装备保护 IV 钻石胸甲的僵尸（armor_value 10、韧性 2、EPF 4）在 4 点 `player_attack` 下 20 → 17.768959；抗性提升 V 的猪受到 4 点伤害仍为 10 → 10；破甲 IV 钉头锤攻击者攻击护甲值 10 的僵尸时 20 → 16。新单测覆盖默认显式公式的盔甲/韧性/保护、抗性提升+破甲+火焰保护及绕过标志；默认脚本测试只提供 `hurt_armor` 与 `award_resistance_stats`，因此默认代码不可能依赖原版快捷函数。
- 斧头升格池仅保留工具类（2026-12-20）：`./gradlew build` 通过（`AscensionTableTest.axeAscensionPoolExcludesWeaponEnchantments` 覆盖斧头非主要物品被排除、主要物品保留、非斧头物品维持 `canEnchant`）。`AscensionTable.supportsAscension` 对斧头额外要求原版 `isPrimaryItem`，锋利/亡灵杀手等武器类升格不再进入斧头特殊报价池，效率与耐久升格仍可出现。**尚未实机测试**：把斧头放进满 15 特殊书架的附魔台确认特殊报价只剩效率/耐久升格。
- 无模组客户端的额外红色粒子（0.4.0）：隔离 Fabric 26.4 服务器（端口 25571）加上仅有 Fabric API 的客户端（无 roadtoloop）。通过 `/roadtoloop debug putbook` 在 15 个有效书架中的 2 个放入特殊书（`debug scan` 回报 有效书架=15，特殊=2），`debug openenchant` 为无模组玩家打开附魔台菜单后截图：附魔台上除原有红色尘埃（`DUST`）外，还出现了新增的红色药水涡旋粒子（`ENTITY_EFFECT`，纯红）与红→暗红变色尘粒（`DUST_COLOR_TRANSITION`）；两者都以小数量（每 5 / 10 tick 各 1 个）仅通过 `ServerLevel#sendParticles(player, ...)` 发给该无模组玩家。装有模组客户端的按书架染色分支未改动。`./gradlew build` 通过。

## 已知限制 / 备注

- 扩容区域只绘制在生存模式物品栏界面。创造模式使用 `CreativeModeInventoryScreen`，未扩展；创造模式玩家仍可使用 `/roadtoloop backpack`。从主物品栏 Shift 点击保持原版快速移动规则，不会把物品移入扩容槽位（Shift 点击扩容槽位会把物品移回主物品栏）。
- 在 26.4 中，原版附魔点击扣除的**普通等级等于 `slot + 1`**（观察到：显示费用 30 → 普通经验等级 100 → 97），而不是显示的 `costs[slot]`。本模组不改变原版行为；猩红费用与该次实际扣除量一致（1/2/3 级猩红等级），而显示的数字是启用该报价的猩红等级门槛。
- 模组书架界面仍通过原版箱子菜单同步，并隐藏 8 个未使用的容器槽位；物品放置限制仍由服务端强制执行。有意不注册共享菜单类型，因为菜单类型会同步并破坏无模组客户端兼容性。
- 特殊书的获取方式、隐身与最终平衡数值仍有意延后。
- 药水限制：高阶药水（下界之星药水以及力量 III/IV、抗性提升 IV+ 的层级及其生效后的惩罚）未实现。伪翼只对装有模组的客户端启动滑翔。危险 / 和平只影响敌对生物自然生成（`NaturalSpawner`，MONSTER 类别），不影响刷怪笼、袭击或结构。发光药水在玩家脚下的方块不是空气时不会放置光源方块；服务器崩溃可能遗留光源方块（仅当其所在世界加载时才会清理）。自定义状态只对玩家生效（喷溅/滞留药水的自定义状态对非玩家实体会被忽略，但其原版效果仍生效）。
- 追踪已在独立实机服务器/客户端上做了冒烟测试：20 格距离、偏角 10° 的追踪箭命中了静止的铁傀儡，而同样偏角的普通弓未命中。偏角 15° 的箭在 60°/s 转向速率限制下未命中。完整的锁定角边界情况与重振仍待实机测试。
- 猩红经验球渲染与特殊书的动态红光需要客户端模组；原版客户端看到原版经验球与书本贴图。
- 伊莱斯砧 / 代价限制（0.4.0）：
  - 砧界面为原版 `MenuType.ANVIL` 界面。没有模组的客户端仍会在本地自行计算原版预览，因此只有服务端规则允许的结果可能在服务端同步后才出现，而不是立即出现；点击与取出结果仍由服务端判定。尚未用真实无模组客户端检查。
  - 沉重：没有模组的客户端获得**仅客户端的饱食度假象**（发出的生命包食物值上限为 6，使原版“食物 > 6 才能疾跑”的检查失败）；服务端继续使用真实饥饿值进行生命恢复/饥饿与自身检查。只有在 `scoreboardFallback` 与 `potionScoreboardFallback` 均开启（默认）且仅对带有沉重的无模组玩家时，侧边栏才会以 `<player> 饱食度` 显示真实食物值。装有 0.4.0 模组的客户端会收到代价状态并在本地阻止疾跑。比 0.4.0 更旧的模组客户端缺少代价状态通道，因此按无模组客户端处理（饱食度假象、无假方块）。没有移动速度惩罚。
  - 失语 / 心灵损伤：Simple Voice Chat 集成是可选的（`compileOnly` API；`voicechat` 入口；`suggests`）。若没有语音模组，麦克风/收听部分直接不生效。文本乱码覆盖系统聊天、送达受害者的玩家聊天、标题/副标题/动作栏、打开界面标题与伪装聊天；受害者自己的聊天会以乱码系统消息重新广播，其告示牌编辑也以乱码存储。**尚未乱码**：物品名称/lore、Boss 栏、记分板/队伍文本、实体名牌以及客户端界面标签。要对所有字符串做客户端渲染，需要单独的客户端 mixin。
  - 失忆仅作角色扮演标记。遗忘诅咒仅作标记 —— **尚未实现**（按最新指示已移除日出通知）。
  - 灼烧触发器挂在物品使用、对物使用、攻击与耐久损失上。因此“首次使用”实现为其中任一动作；只要有灼热物品在物品栏或副手中，24 分钟计时器就会刷新。生物（非玩家）不会触发灼热。
  - 代价尚无自定义 HUD/图标：永恒虚弱使用原版虚弱效果，衰败在饥饿条可见，生命枯竭体现在最大生命，孤独诅咒/灼烧只能通过其伤害与 `cost status` 命令观察。模组 HUD 显示需要新图标，UI 规范要求先询问。
  - 伊莱斯砧：显示方块 `roadtoloop:eiles_anvil` **只在客户端**注册；服务端从不注册它，也从不把它存储在世界中。服务端只向注册了该 payload 的客户端（新版模组）发送自定义 `roadtoloop:eiles_display` payload。搭建物品是带标记的原版砧物品（不新增物品注册表）；`/roadtoloop anvil` 给予 4 个，破坏伊莱斯顶部方块返还 1 个（外加原版岩浆掉落）。目前没有定义此之外的配方/获取方式。客户端假状态使用完整方块碰撞与硬度 5，而顶部兜底岩浆硬度为 0.5，因此挖掘时间/击中轮廓略有差异；顶部模型使用原版砧+岩浆贴图（无新增 PNG）。用普通岩浆块搭建的旧 0.3.0 结构不再生效。
  - 服务端不注册任何伊莱斯方块，因此无模组客户端（无论是否装有 Fabric API）都不会收到未知注册表项；仅有 Fabric API 的客户端在实机测试中加入了 0.4.0 服务器。旧的 0.3.0 客户端同样没有显示 payload，因此看到兜底形态。
- 伤害脚本限制：
  - 注入点在 `actuallyHurt` 开头。外层 `hurtServer` 门槛（无敌、死亡、抗火、盾牌格挡、受伤冷却、头盔耐久、冰冻倍率）无法被脚本覆盖，伤害后行为（击退、受伤/死亡音效、死亡/不死图腾、生物效果 `onMobHurt`、判定条件、Fabric 伤害事件）保持原版。返回 `final_damage = 0` 只会在该注入点内抑制生命损失，不会抑制外层受伤反馈。
  - `target`/`source`/`world` 是只读快照；对它们赋值只会修改脚本的本地字典。盔甲耐久与抗性统计是副作用：默认脚本通过 `hurt_armor` 与 `award_resistance_stats` 保留它们；自定义脚本若跳过这两个函数，也会跳过对应的原版副作用。
  - 默认重写按命中前快照计算。如果本次伤害自身恰好打碎一件盔甲，原版会在同一击后续计算前更新盔甲/保护值，而默认脚本仍用命中前的盔甲值与附魔列表；这种罕见边界下伤害可能略有差异。
  - 该语言有意保持为小型子集（无 `def`/`class`/`import`，无文件/网络/Java 访问，每行一条语句，无多行括号续行）。`for`/`while` 循环受 100000 条语句上限约束。
  - 自动热重载在服务端 tick 上运行，因此被 `pause-when-empty-seconds` 暂停的空服务器不会轮询；`/roadtoloop reload` 与 `/roadtoloop damage reload` 仍可按需执行。
  - 既不调用 super、也不经过玩家路径的 `actuallyHurt` 重写（例如身体盔甲吸收全部伤害的狼）保持原版行为，不会调用伤害脚本。
  - 伤害产生脚本只替换交给目标的伤害数值；原版攻击判定、暴击/横扫判定及其音效与粒子、击退（其伤害参数仍按原版值）、饥饿消耗、统计与后置效果保持不变。`other` 没有攻击公式输入（`base_damage = raw_damage`），只提供 `raw_damage` 与 `target` / `source` / `world` 快照。覆写 `doHurtTarget` 且不调用 super 的生物（如铁傀儡、蜜蜂）由 `other` 兜底。
  - 产生脚本的默认公式在脚本中用 double 运算后转回 float，极端数值可能与原版 float 运算有末位差异。`arrow` 的 `crit_bonus` 是原版这一次暴击箭随机加成的数值；重写箭公式时若改变伤害基准，它不会随新基准重新随机。
