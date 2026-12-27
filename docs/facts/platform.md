# 平台与构建状态

> 只记录当前可验证状态；长期规则见 `docs/intent.md`，构建命令与代码地图见 `AGENTS.md`，行为与命令详情见 `README.md`。

- 仓库：`plugins/RoadToLoop`，独立 git 仓库，包名 `me.stellarletter.enchants`，mod id 与命名空间 `roadtoloop`。
- 平台：Minecraft 26.4；Paper 插件（`paper/`，Paper API `26.4` / paperweight userdev / Java 25）；可选 Fabric 客户端（`fabric/`，Fabric Loader 0.20.1 / Fabric API 0.169.4+26.4 / Loom 1.19-SNAPSHOT，仅客户端）。
- 当前版本：Paper `0.7.0`（`paper/build.gradle.kts`）、Fabric `0.6.1`（`fabric/build.gradle.kts`）。
- 构建产物：Paper `paper/build/libs/RoadToLoop-Paper-0.7.0.jar`；Fabric 客户端 `fabric/build/libs/roadtoloop-0.6.1.jar`（版本以各自构建文件为准）。
- 入口：Paper `paper/src/main/java/me/stellarletter/enchants/paper/RoadToLoopPlugin.java`（引导入口 `RoadToLoopBootstrap` / `RegistryBootstrap`）；Fabric 客户端 `fabric/src/main/java/me/stellarletter/enchants/client/RoadToLoopClient.java`。
- 模块：`paper/` 包含全部服务端源码（平台层在 `paper/src/main/java/me/stellarletter/enchants/paper/`，平台无关逻辑在 `paper/src/main/java/me/stellarletter/enchants/`）；`fabric/` 只保留客户端逻辑与资源（`fabric.mod.json` 为 `environment: "client"`）；资源分别在 `paper/src/main/resources/`、`fabric/src/main/resources/`。
- 配置与数据：`plugins/RoadToLoop/roadtoloop.properties`；伤害脚本 `plugins/RoadToLoop/roadtoloop-damage.script` 与 `plugins/RoadToLoop/roadtoloop-damage-production.script`（相对路径按配置目录解析）；玩家状态存于玩家 Bukkit PDC。旧 `config/roadtoloop*` 与 Fabric attachment 旧数据不自动迁移。
- 命令与权限：`/roadtoloop` 各子命令见 README；管理员权限节点 `roadtoloop.admin`（默认 OP，不读 OP 等级）。
- 测试位置：Paper 单测 `paper/src/test/java`；客户端单测 `fabric/src/test/java`；实机验证要求见 `docs/intent.md`。
- 本地测试服：根工作区 `server/26.4-paper-migrate-test`（共享资源，手工把 jar 放进 `plugins/`）；旧 Fabric 测试服已封存；本项目不部署云端。
- 已知偏差：`debug=true` 的 `/roadtoloop debug ...` 测试命令暂未移植；Paper 版无 Mixin 的平台差异见 `docs/facts/compat.md` 与 README「已知平台差异」；README「已知限制 / 备注」列出当前未实现或有意延后的功能。
