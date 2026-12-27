# CHANGELOG — RoadToLoop（朔望之路）

本文件是项目唯一的日志文档，按会话记录；非必要不读取，需要时按关键词检索。

## 2026-12-27 — 按用户级 AGENTS.md 规范化项目文档

- 改动：重写 `AGENTS.md` 为项目入口（阅读顺序、构建与验证、文档索引、代码地图）；新增 `docs/intent.md`、`docs/facts/platform.md`、`docs/facts/compat.md`、`CHANGELOG.md`。
- 从原 `AGENTS.md` 迁出内容：定位/约束/设计决定与长期指令（修改流程、工作树、提交与合并、UI 规范、兼容性红线、构建与验证要求）进入 `docs/intent.md`；平台/构建/配置/兼容性等当前状态进入 `docs/facts/`；`AGENTS.md` 只保留入口、索引与代码地图。README.md 中指向不存在文件 `../../docs/特殊附魔与经验体系实现计划.md` 的链接已移除，改为指向项目入口文档与 README 自身的行为说明。
- 原因：用户级 `$DSH_HOME/AGENTS.md` 新增项目文档协作约定；原 `AGENTS.md` 混合了意图、现状与流程，且引用了不存在的计划文档；旧 Paper 版本号与子模块描述已过时。
- 验证：对 AGENTS.md、README.md、docs/intent.md、docs/facts/*.md、CHANGELOG.md 做 Markdown 相对链接与文件存在性检查，无缺失；`git diff --stat` 与 `git status` 确认仅新增/修改上述文档。另在 Ubuntu 用共享 Gradle 9.9.1 运行 `-p paper build` 与 `-p fabric build`，均 BUILD SUCCESSFUL（Paper 33s、Fabric 5s，含单测）。
- 遗留：`docs/intent.md` 由现有项目说明整理为草案，待用户确认；`README.md` 行为与历史验证记录保留原样；原 `AGENTS.md` 中“特殊附魔与经验体系实现计划”已不存在，功能语义以 README 与用户最新指示为准。
