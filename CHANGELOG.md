# CHANGELOG — RoadToLoop（朔望之路）

本文件是项目唯一的日志文档，按会话记录；非必要不读取，需要时按关键词检索。

## 2026-12-27 — 灼烧与孤独诅咒不再产生击退

- 改动：`paper/.../paper/RegistryBootstrap.java` 给 `roadtoloop:absolute` 的标签表加上 `minecraft:no_knockback`，并把两组伤害类型标签提成包内常量 `ABSOLUTE_DAMAGE_TAGS` / `FIRE_DAMAGE_TAGS`；新增单测 `DamageTypeTagsTest`（absolute 必须含 `no_knockback`、6 条 bypass 语义不丢、burning/searing 保持不含 `bypasses_invulnerability`）。README「代价」的灼烧与孤独诅咒条目同步。
- 原因：代价伤害走 `new DamageSource(roadtoloop:absolute)`，没有直接实体也没有来源坐标；26.4 的 `LivingEntity#hurtServer` 只要伤害类型未被 `minecraft:no_knockback` 标记就会调用 `dealDefaultKnockback`，水平分量取 0 后仍执行一次默认击退（竖直上抛约 0.36、水平速度减半），于是灼烧每 2 秒扣血、孤独诅咒每秒扣血都会把玩家弹一下。`roadtoloop:burning`/`searing` 早已是同样处理。
- 验证：`-p paper build`、`-p fabric build` 均 BUILD SUCCESSFUL，新单测 4/4 通过；在本次运行派生的临时调试服（RoadToLoop 0.7.0 为本次构建）由用户实机测试通过。
- 遗留：调试服由基线派生时，`dsh-mc-dev` 的 `prepare-environment` 只按 `portRules` 重写 `server.properties`，不重写 `plugins/ZstdNet/zstdnet-server.properties` 的 `listen`/`target`，因此临时调试服继承了共享服的 25571→25570（共享服停着就连不上）；本次手工改为 `26003 → 127.0.0.1:26000`。该缺口属工具侧，待单独处理。

## 2026-12-27 — 修复创造模式仍承受灼烧（代价绝对伤害）

- 改动：新增 `cost/CostDamageRules.immuneToCostDamage`，并在 `CostStatusManager.absoluteDamage` 入口按游戏模式跳过结算：创造模式与旁观者不再承受代价的绝对伤害（灼烧、孤独诅咒）。代价状态与灼烧计时照常保留，回到生存/冒险后继续扣血。补单测 `CostDamageRulesTest`；README「代价」的灼烧与孤独诅咒条目同步。
- 原因：`roadtoloop:absolute` 在 `RegistryBootstrap` 中被注册进 `minecraft:bypasses_invulnerability` 等全部 bypass 标签，原版 `Player#isInvulnerableTo` 的创造模式无敌判定被绕过，导致带灼热物品的创造模式玩家每 40 tick 被扣血。
- 验证：`-p paper build`、`-p fabric build` 均通过（含单测）。未做游戏内实机复核（需带灼热物品的创造模式账户）。
- 遗留：`roadtoloop:burning` / `searing`（火焰附加/火矢的升格持续燃烧）未进 bypasses_invulnerability，创造模式本就免疫，未改动。

## 2026-12-27 — 按用户级 AGENTS.md 规范化项目文档

- 改动：重写 `AGENTS.md` 为项目入口（阅读顺序、构建与验证、文档索引、代码地图）；新增 `docs/intent.md`、`docs/facts/platform.md`、`docs/facts/compat.md`、`CHANGELOG.md`。
- 从原 `AGENTS.md` 迁出内容：定位/约束/设计决定与长期指令（修改流程、工作树、提交与合并、UI 规范、兼容性红线、构建与验证要求）进入 `docs/intent.md`；平台/构建/配置/兼容性等当前状态进入 `docs/facts/`；`AGENTS.md` 只保留入口、索引与代码地图。README.md 中指向不存在文件 `../../docs/特殊附魔与经验体系实现计划.md` 的链接已移除，改为指向项目入口文档与 README 自身的行为说明。
- 原因：用户级 `$DSH_HOME/AGENTS.md` 新增项目文档协作约定；原 `AGENTS.md` 混合了意图、现状与流程，且引用了不存在的计划文档；旧 Paper 版本号与子模块描述已过时。
- 验证：对 AGENTS.md、README.md、docs/intent.md、docs/facts/*.md、CHANGELOG.md 做 Markdown 相对链接与文件存在性检查，无缺失；`git diff --stat` 与 `git status` 确认仅新增/修改上述文档。另在 Ubuntu 用共享 Gradle 9.9.1 运行 `-p paper build` 与 `-p fabric build`，均 BUILD SUCCESSFUL（Paper 33s、Fabric 5s，含单测）。
- 遗留：`docs/intent.md` 由现有项目说明整理为草案，待用户确认；`README.md` 行为与历史验证记录保留原样；原 `AGENTS.md` 中“特殊附魔与经验体系实现计划”已不存在，功能语义以 README 与用户最新指示为准。
