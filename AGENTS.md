# AGENTS.md — RoadToLoop（朔望之路）入口

本文件是 `plugins/RoadToLoop`（独立 git 仓库）的项目入口，面向所有 Agent / 协作者。用户级约定见 `$DSH_HOME/AGENTS.md`（Git 管理项目；项目文档协作）。本规范与用户当次的明确指示冲突时，以用户的指示为准，并在同一次提交里更新本文件与相关文档。

## 1. 阅读顺序

1. 本文件：入口、构建与验证、文档索引、代码地图。
2. `docs/intent.md`：目标、非目标、约束、设计决定与长期指令（含修改流程、UI 规范、兼容性红线、构建与验证要求）。
3. 与本次改动相关的 `docs/facts/*.md`。
4. `README.md`：当前行为、客户端兼容性、命令、配置、已知限制与验证记录。
5. 相关代码与资源。`CHANGELOG.md` 只在需要历史时读取。

**动手前必读**：任何改动（代码、资源、数据、配置、构建脚本、文档）都必须先给方案与编辑范围并获用户确认；任何改动都必须新开独立工作树/分支，不得直接在 master 工作；完成后 rebase、合并。完整规则见 `docs/intent.md`。旧的手工工作树流程归档在根仓库 `docs/归档/工作树手工操作.md`。

## 2. 文档索引

| 文档 | 内容 |
|---|---|
| `docs/intent.md` | 意图：目标、非目标、约束、设计决定、长期指令（修改流程、UI、兼容性、验证、提交合并） |
| `docs/facts/platform.md` | 平台、版本、构建、入口、配置/数据、命令、测试与已知偏差 |
| `docs/facts/compat.md` | 客户端兼容、握手、注册表限制、Paper 平台差异 |
| `README.md` | 行为与配置说明、客户端兼容性、命令、已知限制、历史验证记录（既有文档） |
| `CHANGELOG.md` | 项目日志（按会话）；非必要不读 |
| 根工作区 `../../AGENTS.md`、`../../docs/intent.md`、`../../docs/facts/` | 根工作区入口、约束、环境与测试服/云端规则 |

## 3. 构建与验证

```powershell
$env:JAVA_HOME='D:\Java\jdk-25.0.4.1+1'
$env:GRADLE_USER_HOME='D:\Gradle\home'
.\gradlew.bat -p paper build       # Paper 插件本体（paper/build/libs/RoadToLoop-Paper-0.7.0.jar）
.\gradlew.bat -p fabric build      # 可选 Fabric 客户端（fabric/build/libs/roadtoloop-0.6.1.jar）
```

```bash
# 原生 Ubuntu 工具链路径见根仓库 docs/facts/environment.md
# wrapper 的 distributionUrl 是 Windows 路径且 gradlew 为 CRLF，Linux 下改用本机 Gradle 9.9.1
export JAVA_HOME=/home/sky/.jdks/jdk-25.0.5.1+2
export GRADLE_USER_HOME=/mnt/d/Gradle/home
/mnt/d/Gradle/gradle-9.9.1/bin/gradle -p paper build
/mnt/d/Gradle/gradle-9.9.1/bin/gradle -p fabric build
```

- 改代码必须两个 `build` 都通过；新增逻辑尽量补单元测试（Paper 测试在 `paper/src/test/java`，客户端测试在 `fabric/src/test/java`）。
- 改 UI 必须实机验证：mod 客户端与仅 Fabric API 的客户端各看一次，并与原版同场景对比；附魔台等需覆盖“猩红足够 / 不足 / 无 mod”三种状态。把结论写进 README。
- Paper 版没有自动部署任务；测试时把 jar 放进独立的 Paper 26.4 测试服（如根工作区 `server/26.4-paper-migrate-test`，不要动其他会话的服务器）；客户端 jar 放进玩家客户端 `mods/`。
- 根工作区 `server/26.4-paper-migrate-test` 是共享资源，重启/停服前先确认没有其他会话在用；旧 Fabric 测试服已封存；不碰云端。

## 4. 代码地图

> 模块职责的唯一出处。详细行为见 README；文件路径均相对于本仓库根。

| 区域 | 职责 | 入口 / 关键文件 | 改 X 看 Y |
|---|---|---|---|
| `paper/` | Paper 26.4 插件本体（独立 Gradle 子工程，`-p paper` 构建），包含全部服务端源码 | 入口 `paper/src/main/java/me/stellarletter/enchants/paper/RoadToLoopPlugin.java`；引导 `RoadToLoopBootstrap.java`、`RegistryBootstrap.java`；平台层 `paper/src/main/java/me/stellarletter/enchants/paper/`（事件监听、配置、PDC 玩家数据、插件消息、命令） | 改服务端行为/事件/命令看 `paper/.../paper/` 与 `README.md`；改平台注册看引导/注册表类 |
| `fabric/` | 可选 Fabric 客户端模组（仅客户端，`environment: "client"`），独立 Gradle 子工程（`-p fabric` 构建） | 入口 `fabric/src/main/java/me/stellarletter/enchants/client/RoadToLoopClient.java`；客户端包 `fabric/src/main/java/me/stellarletter/enchants/client/`；资源 `fabric/src/main/resources/` | 改 HUD/界面/模型/粒子等客户端显示看 `fabric/`；遵守 `docs/intent.md` 的 UI 规范 |
| `paper/src/main/java/me/stellarletter/enchants/xp/` | 猩红经验数据、掉落/吸收、记分板回退 | `xp/` 包内类 | 改猩红经验行为看 `xp/` 与 README「猩红经验」 |
| `paper/src/main/java/me/stellarletter/enchants/table/` | 特殊报价生成与门槛判定 | `table/` 包内类 | 改特殊报价规则/概率看 `table/`、`enchant/` 与 README「附魔台特殊报价」「特殊书与原版书架」 |
| `paper/src/main/java/me/stellarletter/enchants/shelf/` | 特殊书架 | `shelf/` 包内类 | 改特殊书架行为看 `shelf/` 与 README |
| `paper/src/main/java/me/stellarletter/enchants/enchant/` | 自定义附魔（expansion / homing / rally）与升格 | `enchant/` 包内类 | 改自定义附魔/升格数值看 `enchant/`、`table/` 与 README「功能」 |
| `paper/src/main/java/me/stellarletter/enchants/anvil/` | 伊莱斯砧多方块、物品、显示方块与结构同步 | `anvil/` 包内类；显示方块 `roadtoloop:eiles_anvil` 只在客户端注册，服务端经 `EilesDisplayPayload` 发送显示状态 | 改伊莱斯砧行为/显示/同步看 `anvil/` 与 README「伊莱斯砧」 |
| `paper/src/main/java/me/stellarletter/enchants/cost/` | 永久代价、物品烙印/灼热、文字乱码 | `cost/` 包内类 | 改代价/烙印/灼热/心灵损伤看 `cost/` 与 README「代价」 |
| `paper/src/main/java/me/stellarletter/enchants/damage/` | 自定义伤害脚本：语言、快照、默认脚本、热重载；分伤害产生（`DamageProduction`）与结算（`DamageScriptSettlement`） | `damage/` 包内类；默认脚本资源在 `paper/src/main/resources/roadtoloop/` | 改伤害脚本语义看 `damage/`、README「自定义伤害脚本」与根仓库 `docs/朔望之路自定义伤害脚本-上下文.md`（既有参考） |
| `paper/src/main/java/me/stellarletter/enchants/ascension/` | 升格数值与规则 | `AscensionRules.java` | 改升格规则看 `ascension/`、`table/` 与 README「功能」 |
| `paper/src/main/java/me/stellarletter/enchants/config/` | 插件配置读写 | `ModConfig.java` | 改配置项看 `config/` 与 README 配置表 |
| `paper/src/main/java/me/stellarletter/enchants/expansion/` | 扩容背包与物品栏槽位 | `expansion/` 包内类 | 改扩容栏位看 `expansion/`、`paper/.../paper/PaperPlayerData.java` 与 README「扩容」 |
| `paper/src/main/java/me/stellarletter/enchants/potion/` | 自定义药水、状态与记分板回退 | `potion/` 包内类（`ModPotions`、`PotionKind`、`PotionStatusManager` 等） | 改药水/状态看 `potion/` 与 README「药水」 |
| `paper/src/main/java/me/stellarletter/enchants/network/` | 服务端侧的网络 payload 与发送逻辑 | `network/` 包内类（如 `EilesDisplayPayload`、`PaperPackets`） | 改客户端通信看 `network/` 与 `fabric/.../network/`；自定义 payload 只在客户端注册通道后发送 |
| `paper/src/main/java/me/stellarletter/enchants/compat/` | 可选的 Simple Voice Chat 服务端集成（只在 Paper 插件端，不进客户端） | `compat/VoiceChatIntegration.java` | 改语音集成看 `compat/` 与 README「代价」相关条目 |
| `fabric/src/main/java/me/stellarletter/enchants/client/`、`mixin/`、`network/` | 客户端显示、客户端 Mixin 与 payload 定义 | 客户端包、`mixin/` 客户端 Mixin、`network/` payload | 改客户端显示/网络看 `fabric/` 的 `client/`、`mixin/`、`network/`；自定义 payload 只在客户端注册通道后发送 |
| `paper/src/main/java/me/stellarletter/enchants/paper/` | Paper 平台层：入口、事件监听、配置、PDC 玩家数据、插件消息、命令 | `RoadToLoopPlugin.java`、`PaperCommands.java`、`PaperPlayerData.java`、`RoadToLoopBootstrap.java`、`RegistryBootstrap.java` 等 | 改服务端事件/命令/注册/持久化看此包；Paper 版没有 Mixin，平台差异见 `docs/facts/compat.md` |
| `paper/src/main/resources/`、`fabric/src/main/resources/` | 服务端数据（`data/roadtoloop/`、默认伤害脚本 `roadtoloop/`）与客户端资源（`assets/roadtoloop/`、语言文件） | 资源目录 | 改注册表数据/默认脚本/贴图/语言看对应资源目录 |

## 5. 本文件与文档维护

- 遵循用户级 `$DSH_HOME/AGENTS.md` 的项目文档协作约定：`AGENTS.md` 为入口与代码地图唯一出处；意图、事实、日志分开；代码地图与受影响事实文档随代码在同一提交更新；历史只进 `CHANGELOG.md`。
- `README.md` 是既有行为与验证文档，保留并随功能同步；新的项目级现状写入 `docs/facts/`，不把历史过程写进 facts 或 intent。
- 发现本文件、事实文档与代码/配置/实测不符时，先判断谁违背意图，再修正对应一方；无法判断时报告用户。
- 本文件不含凭据。

## 6. 协作约定

跨项目协作（git、工作树、提交与合并、云端、服务器操作）的完整规则见 `docs/intent.md` 的「长期指令」与根仓库 `../../docs/intent.md`；本仓库任何改动都必须遵守“先方案确认、新工作树、合并回 master”的流程。
