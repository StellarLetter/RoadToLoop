# 客户端兼容与平台差异

> 只记录当前可验证状态；规则见 `docs/intent.md`，完整行为与验证记录见 `README.md`。

## 客户端判定与注册表

- 无 mod 客户端可进服；共享注册表不新增会触发同步的 `MenuType` / `Item` / `Block` / `Entity`。
- 客户端模组进服后主动发送 `roadtoloop:handshake`（VarInt 协议版本，当前为 1）；Paper 插件只在收到握手后把该玩家当作模组客户端，再执行依赖模组的入服动作（扩容栏位、状态同步、伊莱斯砧显示等）。
- 未握手玩家按“仅服务端”兜底处理：原版界面 + 服务端兜底（侧边栏记分板、粒子、饥饿值遮盖等）；详见 README「客户端兼容性」。
- 伊莱斯显示方块 `roadtoloop:eiles_anvil` 只在客户端注册；服务端不注册它，通过 `roadtoloop:eiles_display` payload 向注册了通道的客户端提供显示状态。
- Simple Voice Chat 集成可选：只在检测到 `voicechat` 插件时加载；客户端模组不再引用 voicechat mod。

## Paper 平台差异

- 没有 Mixin：心灵损伤只对可拦截的文本事件（聊天/告示牌等）乱码，标题、副标题、动作栏、Boss 栏、已打开界面标题等保持可读；详见 README「Paper 26.4 插件」。
- 扩容栏位通过 NMS 重建玩家 `InventoryMenu` 实现，需要模组客户端；无模组客户端使用 `/roadtoloop backpack` 箱子兜底。
- 沉重对无模组客户端使用每 tick 重发被压到 6 的生命包作为饥饿值遮盖。
- 危险/和平药水的生成影响依赖 Paper 事件；心灵损伤的语音过滤依赖 Simple Voice Chat Bukkit 插件。
- 旧 Fabric attachment 玩家数据不迁移到 Paper（玩家状态存于 Bukkit PDC）；旧 `config/roadtoloop*` 不自动迁移到插件数据目录。
