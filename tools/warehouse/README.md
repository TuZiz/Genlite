# 仓库原版名称源

`vanilla_zh.properties` 复制自用户提供的 `D:/codex/GlobalChain/src/main/resources/vanilla_zh.properties`，不修改原文件。补充的硫黄尖锥与音乐唱片两项已对照 Minecraft 26.2 官方 `zh_cn.json` 验证。

这是仓库材质包的**构建输入**，不改变真实物品名称、指令别名或客户端语言。`tools/build_warehouse_ui.py` 先保留现有 `物品名称.yml` 标签，再从本文件读取 `item.minecraft.*` / `block.minecraft.*`，只生成当前 Paper API Material 快照内的名称。`materials-26.2.json` 来自项目实际依赖的 `Material.values()`，不执行服务器注册表 API。

`label-allocation.json` 保存新增物品的稳定字形分配。现有23项字形不重新编号；新增字形避开既有中央仓库和CE默认偏移字符区。升级Minecraft版本时更新原版名称和Material快照，保留已有分配后重新运行构建脚本，再同步菜单、CE配置与贴图并重建资源包。菜单只更新名称映射版本，不重置库存。

页面固定文字不能读取客户端本地化后的字符串；实际物品悬停仍由原版/CE提供。本文件不是运行时可热重载的语言配置，修改后需要重新构建配套标签与材质包。
