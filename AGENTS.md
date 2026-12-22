# AGENTS.md — 朔望之路（roadtoloop）协作规范

本文件是本仓库所有 Agent / 协作者的强制约定。开始任何改动前先读本文件与 [README.md](README.md)；功能语义以
[特殊附魔与经验体系实现计划.md](../../docs/特殊附魔与经验体系实现计划.md) 为准，README 记录已实现并验证过的行为。
本规范与用户当次的明确指示冲突时，以用户的指示为准，并在同一次提交里更新本文件。

## 0. 项目速览

| 项 | 值 |
|---|---|
| 仓库根 | `plugins/RoadToLoop`（独立 git 仓库，非 SMP 子模块），包名 `me.stellarletter.enchants`，mod id `roadtoloop` |
| 平台 | Minecraft 26.4 / Paper 插件（`paper/`，Paper API 26.4 / paperweight userdev / Java 25）；`fabric/` 是可选 Fabric 客户端（Fabric Loader 0.20.1 / Fabric API 0.169.4+26.4 / Loom 1.19-SNAPSHOT，仅客户端逻辑） |
| 本机工具链 | `JAVA_HOME=D:\Java\jdk-25.0.4.1+1`，`GRADLE_USER_HOME=D:\Gradle\home` |
| 本地测试服 | Paper：`server/26.4-paper-migrate-test`（手工放插件到 `plugins/`）；旧 Fabric 测试服已封存 |
| Paper 插件 | `paper/` 独立 Gradle 子工程（Paper API 26.4 / paperweight userdev / Java 25），构建 `.\gradlew.bat -p paper build`，产物 `paper/build/libs/RoadToLoop-Paper-0.6.1.jar` |
| 云端 | 本项目**不部署云端** |

主要代码分布（服务端：`paper/src/main/java/me/stellarletter/enchants/`；可选客户端：`fabric/src/main/java/me/stellarletter/enchants/client/`、客户端 Mixin 与 `network/`）：

- `xp/` 猩红经验数据、掉落/吸收、记分板回退；`table/` 特殊报价生成与门槛判定；
- `shelf/` 特殊书架；`enchant/` 自定义附魔（expansion / homing / rally）；
- `anvil/` 伊莱斯砧多方块、物品、显示方块与结构同步；显示方块 `roadtoloop:eiles_anvil` **只在客户端注册**（服务端用 `EilesDisplayPayload` 发送假显示状态，保证无 mod/Fabric API 客户端 registry sync 不被踢）；`cost/` 永久代价、物品烙印/灼热、文字乱码；
- `damage/` 自定义伤害脚本（Python 风格精简语言、原始实体/装备快照、默认脚本显式重写原版 26.4 公式、默认脚本生成与热重载），分伤害产生（`DamageProduction`，攻击公式与 `hurtServer` 入口兜底）与伤害结算（`DamageScriptSettlement`，`actuallyHurt`）两个脚本阶段；`mixin/` 的 `LivingEntityDamageScriptMixin` 与 `PlayerDamageScriptMixin` 覆盖结算入口（玩家的 `actuallyHurt` 是不调用 super 的重写，单独注入）与 `hurtServer` 兜底，`MobDamageScriptMixin`、`AbstractArrowMixin`、`ThrownTridentDamageScriptMixin` 接管攻击公式的伤害产出；
- `compat/` 可选的 Simple Voice Chat 服务端集成；`client/` 猩红 HUD、附魔台显示、书架界面、客户端代价状态；`mixin/` 原版注入点；`network/` 仅在客户端注册通道后发送的 payload；
- Simple Voice Chat 集成只在 Paper 插件端（`compat/VoiceChatIntegration.java`），不会打进客户端；客户端不再引用 voicechat mod。
- 资源：客户端资源在 `fabric/src/main/resources/assets/roadtoloop/`；服务端数据在 `paper/src/main/resources/data/roadtoloop/` 与 `paper/src/main/resources/roadtoloop/`（默认伤害脚本）。
- `paper/`：Paper 26.4 插件本体（独立 Gradle 子工程，`-p paper` 构建），已包含全部服务端源码；`paper/src/main/java/me/stellarletter/enchants/paper/` 为平台层（入口、Paper 事件监听、配置、PDC 玩家数据、插件消息、命令）。`fabric/` 只保留客户端模组：客户端包、客户端 Mixin、`network/` payload 与客户端所需的数据类，`fabric.mod.json` 为 `environment: "client"`。客户端模组进服发送 `roadtoloop:handshake`，Paper 插件收到后才把玩家当作模组客户端并执行依赖模组的入服动作（扩容栏位、状态同步、伊莱斯砧显示）。

## 1. 修改流程：先给方案，再 fork，完成后合并

**任何改动都不得直接在主工作区（master）进行。** 每个会话/任务从 master 切出一个独立分支和工作树
（git worktree），在独立目录里工作；完成后 rebase、合并回 master，再清理。

### 1.1 修改前：先给方案与修改范围

**任何改动（代码、资源、数据 JSON、配置、构建脚本、文档）动手之前，必须先向用户给出简短方案和明确的修改范围，得到用户明确确认后才能开始修改。**

- 方案至少写清：要解决/实现什么、怎么做（关键类/方法/Mixin、数据与网络格式变化）、影响面（玩家可见行为、有/无 mod 客户端、兼容性、配置与 README 等）、验证方式（`build`/单测/实机）以及已知风险与本次不做的事。
- 修改范围要列出**具体文件/类清单**（如 `src/main/java/.../Xxx.java`、资源、`README.md`、本文件），并声明只改这些。只读调查（读代码、查日志、跑构建但不动文件）不需要确认。
- 执行中如需改动清单之外的文件、需求有变化或发现范围扩大，先停下补充方案与范围，重新确认后再继续。
- 委派子 Agent / 协作者时，方案与修改范围同样随任务下发，并只允许其修改范围内的文件。
- 用户当次明确说“直接改、不用确认”时按其指示执行，但动手前仍要在同一轮回复里说明方案与修改范围。
- 顺序：**方案 → 用户确认 → 按 §1.2 创建 worktree 与分支 → 修改**；本节优先于后文的 fork 流程。

### 1.2 开始

```powershell
cd D:\COSMOS\SMP\plugins\RoadToLoop
git status --short                      # 主工作区有他人未提交改动时不要去动它
git worktree add ..\..\.worktrees\roadtoloop\<task-slug> -b agent/<task-slug> master
```

- `<task-slug>`：英文小写 + 连字符，能描述任务（如 `hud-vanilla-recolor`）。同名分支已存在时加后缀，不要复用它人的分支。
- 工作树固定放在 `D:\COSMOS\SMP\.worktrees\roadtoloop\<task-slug>`：在 mod 仓库之外，永不提交。
- 本仓库无远程，`master` 即主线；创建分支前先看 `git log -1 master` 是否是最新状态（其它会话可能刚合并过）。
- 若 master 在你工作期间前进：`git rebase master`，解决冲突并重新构建、复测后再合并。

### 1.3 提交

- 每个逻辑变更（一个可独立描述的修复/功能/文档）完成后提交一次，不要把多件事混进一个 commit。格式沿用现有历史：
  `type(scope): 描述`（`feat` / `fix` / `docs` / `refactor` / `chore`）。
- 只 `git add <你的具体文件>`；**禁止 `git add -A` / `git add .`**，避免把其它会话的改动带进来。
- 不提交构建产物（`build/`、`.gradle/`）、日志或密钥。
- 不推送远程（本仓库无 remote；任何 push 都需用户明确要求）。

### 1.4 合并

```powershell
# 1. 在 worktree 里：rebase 到最新 master，重新构建通过
cd D:\COSMOS\SMP\.worktrees\roadtoloop\<task-slug>
git rebase master
.\gradlew.bat -p paper build
.\gradlew.bat -p fabric build

# 2. 在主工作区：确认干净后合并（--no-ff 保留任务边界）
cd D:\COSMOS\SMP\plugins\RoadToLoop
git status --short          # 必须干净；不干净就停下告诉用户，不要 stash 或提交他人的改动
git merge --no-ff agent/<task-slug> -m "merge: <task 摘要>"

# 3. 清理
git worktree remove ..\..\.worktrees\roadtoloop\<task-slug>
git branch -d agent/<task-slug>
```

- 冲突只处理你自己改过的文件/区域；冲突出现在其它模块（或你看不懂的他人改动）时停止，报告用户，不要猜测性覆盖。
- 任务未完成或被放弃：保留分支与 worktree，不合并，向用户说明。
- 合并后在主工作区构建（见 §5）。Paper 插件没有自动部署任务，需要本地测试时把 `paper/build/libs/RoadToLoop-Paper-*.jar` 手工放进 Paper 测试服的 `plugins/`；客户端 jar 放进玩家客户端的 `mods/`。

### 1.5 并行协作

- 多个会话可各自持有独立 worktree/分支并行修改**不同位置**。改前先看 `git worktree list` 与最近合并，避免与进行中的任务
  改同一文件/同一段代码；可能重叠时先联系对方或用户。
- 某个会话的 worktree 与分支只属于它：不进去改、不切换它的分支、不删它的 worktree。
- 构建共用 `GRADLE_USER_HOME` 是安全的；本地测试服是共享资源，重启/停服前确认没有别的会话在测。

## 2. UI 规范（强制）

### 2.1 总原则：像原版，不像模组

- **原版是唯一基准**。动手前先看 26.4 原版实现（反编译源码在 `docs/_mcsrc` / Loom 缓存），确认原版怎么画、怎么算、
  用什么颜色、间距与层序；能通过 mixin 挂到原版既有元素上，就不新建界面元素。
- 不自定义 Screen / HUD 图层 / 字体 / 颜色表，也不手绘贴图素材，除非用户明确要求。需要显示新条目（例如额外一条
  猩红经验条）时，复用对应原版贴图/控件并改色；需要原版没有的素材时先问用户。
- 复用原版贴图时**只改颜色**：可运行时 tint，也可保存一份与原版逐像素同形（仅换色）的副本；不得重画形状。
  尺寸、坐标、间距、层序、字体、阴影照抄原版常量。
- 新增的文案与数字跟随原版句式、颜色与灰化/红字状态；不另加标题、说明行或自造术语。
  `zh_cn.json` / `en_us.json` 同步。

### 2.2 附魔台特殊报价（现行契约）

- 猩红等级**门槛**（= 界面显示的 `costs[slot]`）：显示在原版绿色等级要求数字的**左侧**，样式与原版数字一致。
- 每次**消耗**（= `slot + 1`，即 1/2/3 级）：显示在左侧原版等级图标**旁边**，与图标同一行。
- Tooltip：在原版费用行后按原版风格追加猩红消耗，效果类似 `3级经验 + 3颗青金石 + 3级猩红经验`
  （追加项为 `+ 3级猩红经验`）；表达不足时按原版缺级样式显示红色要求。
- 猩红等级不足：该选项与原版普通等级不足完全一致（置灰、不可点击），由服务端最终拒绝。
- **禁止**把猩红信息改写成自定义摘要（如“30级猩红经验要求 3级每次消耗”），禁止另起一行、另造图标。
- 语义不得随显示改：门槛看 `costs[slot]`，消耗看 `slot + 1`；客户端只做显示，判定与扣减在服务端。
- 无 mod 客户端：界面保持原版，服务端照常拦截。

### 2.3 猩红经验条与 HUD

- **额外增加一条**猩红经验条是允许的（现行实现：原版条上方 5 px 条 + 1 px 间隔）；关键是素材不自己画，而是用原版
  经验条的贴图改色（形状、尺寸、像素布局与原版一致，只换颜色）。不得为猩红另画一套条/面板。
- 素材可取原版贴图的改色副本（如 `textures/gui/sprites/hud/crimson_experience_bar_progress.png`，与
  `minecraft:textures/gui/sprites/hud/experience_bar_progress.png` 同为 182×5、逐像素同形、仅颜色不同），
  也可运行时用原版贴图 + tint；背景继续直接用原版 `hud/experience_bar_background`。
- 位置、宽高、进度显示语义与原版经验条一致；经验值数字、等级、提示文本沿用原版字体与位置规则。

### 2.4 其它界面

- 书架界面、背包等沿用原版容器/屏幕的贴图与布局（如原版箱子/熔炉背景、原版槽位）；没有原版对应物时先问用户。

## 3. 兼容性与设计红线

- **无 mod 客户端必须能进服**：不新增会触发注册表同步的 `MenuType` / `Item` / `Block` / `Entity`；自定义 payload
  只在客户端注册了通道后发送；无 mod 玩家走原版界面 + 服务端兜底。
- **不改原版 `max_level`**：高等级通过特殊报价直接写入物品附魔组件。
- **命名空间 `roadtoloop` 不改**；改 ID、改数据格式属破坏性变更，需用户明确批准；不迁移旧 `cosmosench` 数据。
- 判定以服务端为准；客户端只负责显示与预测。
- 不引入新依赖，除非用户同意（先列方案与来源）。
- 新增/修改配置项：更新 README 的配置表与默认值。

## 4. 编码与文档

- Java 源码 UTF-8 无 BOM；中文注释优先（现有注释为英文的文件可沿用英文）。
- 一个逻辑变更一个 commit；README 需同步功能、命令、配置与验证结果（“Verified in this session”段写实际测过的路径）。
- 计划文档与实现不一致时，以用户最新指示为准并同步 README。
- 新增/调整类的位置遵循现有包结构（见 §0）。

## 5. 构建与验证

```powershell
$env:JAVA_HOME='D:\Java\jdk-25.0.4.1+1'
$env:GRADLE_USER_HOME='D:\Gradle\home'
.\gradlew.bat -p paper build       # 插件本体；paper/build/libs/RoadToLoop-Paper-0.6.1.jar
.\gradlew.bat -p fabric build      # 可选客户端；fabric/build/libs/roadtoloop-0.6.1.jar
```

- 改代码必须两个 `build` 都通过；新增逻辑尽量补单元测试（Paper 测试在 `paper/src/test/java`，客户端测试在 `fabric/src/test/java`）。Paper 版不提供自动部署任务；测试时把 jar 放进独立的 Paper 26.4 测试服（如 `server/26.4-paper-migrate-test`，不要动其他会话的服务器）。
- **改 UI 必须实机验证**：mod 客户端与仅 Fabric API 的客户端各看一次，并与原版同场景对比；附魔台等需覆盖
  “猩红足够 / 不足 / 无 mod”三种状态。把结论写进 README。
- Paper 测试服 `server/26.4-paper-migrate-test`；旧 Fabric 测试服已封存；不碰云端。
- 重启/停止服务器（含本地测试服）前先确认没有其它会话在用。

## 6. 收尾清单

- [ ] 动手前已向用户给出方案与修改范围并获确认（或用户明确免除确认），且只改了范围内文件
- [ ] 改动在独立 worktree/分支完成，commit 只含自己的文件
- [ ] `./gradlew.bat -p paper build` 与 `./gradlew.bat -p fabric build` 通过；UI 改动有实机截图/验证
- [ ] README（及配置/命令/语言文件）已同步
- [ ] 已 rebase 最新 master 并 `--no-ff` 合并，worktree 与分支已清理
- [ ] 仅在需要时从主工作区部署本地测试服；未触碰云端
