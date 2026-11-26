# Genlite → PlayerVault 队伍仓库连接

2026-11-11。连接版已投放 leaf 并开启DSB配置；服务器随后正常启动，现场核对两笔旧库存迁移均已完成，源待投递队列为空、目标回执存在。见 [leaf部署记录](leaf部署记录.md)。启动等待补丁已构建，仍待正常重启验证。

## 开启和范围

同时更新 Genlite 与 PlayerVault 的本次 JAR，正常重启；在 PlayerVault 的 `sharing.yml` 设置：

```yaml
schema-version: 1
personal:
  enabled: true
trust:
  enabled: true
dsb:
  enabled: true
```

个人仓库可独立关闭，不影响队伍仓库。DSB 默认 false，关闭时不加载其适配器。在从未切换的新安装上，未安装 PlayerVault 或关闭 DSB 时继续使用 Genlite 原仓库。已经切换过的安装不能靠关闭开关、移除依赖或单独回滚某个文件恢复旧库存；会保留投递并拒绝旧存取。

中央仓库指令、生成器/核心按钮均进入 PlayerVault 当前 DSB 队伍仓库。存取、分页、容量及付费解锁由 PlayerVault 完成，不再维护两份可消费库存。原地掉落仍按原规则运行；手动绑定、统一供能、机器全息字与粒子颜色不变。2026-11-11后续已将原六项贴图总览和全局仓库迁入PlayerVault独立资源包，CE合并PlayerVault/resourcepack，详见该项目docs/仓库界面与资源包.md；不改变玩家背包，不接入 Quest/Ymshop/StarForge 的材料扣除。

## 旧库存迁移

Genlite 在自己的状态线程原子提交一次切换：

1. 首次切换前复制实际状态文件到 `<storage-file>.before-playervault.bak`，例如 `machines.json.before-playervault.bak`；备份失败则不切换。
2. 每个非空旧空岛仓库转为一笔持久投递，保留 home UUID、请求 UUID、资源 ID、BigInteger 数量、原容量。旧仓库内容与投递不能同时消费。
3. 全局调度器构造标准原版/CE单件定义；只传不可变序列化结果给状态线程。定义先落盘，后调用目标 API；重试不能替换已有请求的物品字节。
4. PlayerVault `importTeam` 按同一 home UUID 派生目标账户，不选岛主、不向个人复制。导入与永久幂等回执一同落盘。旧容量及合并后资源种类数得到保留，上限10000；这是历史权益保留，不扣款、不增加购买次数。
5. 成功后 Genlite 再提交确认，并在 `warehouseLink.imported` 永久保留批次和数量清单。目标成功而源确认失败时，用原请求重试，不再增加库存。

迁移期间该空岛的新仓库产出暂停，其他空岛不受阻。已删除/非ACTIVE的空岛不会改投另一队伍，其迁移记录保留并输出 home/request 诊断。历史已预留的背包领取凭证仍属于原玩家；切换后恢复失败的旧仓库领取转回待领取凭证，不写回关闭的旧库存。

## 生产投递与满仓

生成器缓冲移入 outbox 与缓冲扣除是同一个 Genlite 原子事务。每台生成器最多一笔待确认投递；有未确认投递时暂停对应仓库存储模式的生产，不继续消耗燃料制造无限积压。原地掉落模式可以独立继续运行。

目标按请求 UUID 与完整参数去重；容量不足、背包保存标记未核对、API离线、未知响应或超时都保留原投递。最多每秒处理8笔，失败5秒后重试，单次等待最多10秒；重复诊断每笔至多每分钟一次。超时不能断定目标未提交。

目标确认后，Genlite 原子移除投递并更新 `genlite.transfer` 教学计数，随后发布一次传输粒子。源确认落盘失败时不发布计数或粒子，源状态冻结，重启后安全重试。成功后的纯视觉效果不在重启时补播。

PlayerVault 历史背包参与者仍需在重启后登录核对保存标记；未核对会阻塞新写入。日志会保留具体请求、空岛、机器与资源数量，不把这种阻塞当作丢弃产物的理由。CE定义变更导致 `item-changed` 时保留原字节，需先处理旧库存定义，不能删除投递重发新编号。

## 版本、生命周期与验证

Genlite 状态 schema1 可读，下一次持久化升级到 schema2；新建状态为2，未知版本拒绝加载。schema2用于避免旧版 Genlite 忽略外部投递并恢复旧写入。PlayerVault账本仍为schema2，沿用已有schema1升级。回滚必须同时核对两个插件账本、原备份和回执，不能只还原源文件。

`WarehouseDeliveryPump` 在 global 心跳发现服务与编码独立物品；真实玩家背包只由 PlayerVault 玩家调度器修改。两个插件的文件分别由各自单写入线程拥有。停止时关闭投递泵，迟到响应不能修改已关闭实例，未确认记录留待下次启动。

`PlayerVaultApi.ready()` 仅表示本地账本就绪，不代表 DSB 已完成异步家园加载。后台队伍投递还必须等待 `teamEnabled()`、`teamReady()`，随后按 `teamAvailable(home)` 验证具体家园。正常等待的前30秒不告警，持续不可用后每60秒至多提示一次；待投递记录始终保留，不回退旧仓库。真实队伍删除或API错误仍保留诊断。两个插件须配套更新。

启动等待补丁验证：Genlite 203项、PlayerVault 63项测试及各自 package 全部通过；覆盖账本先就绪、DSB后就绪及告警宽限/限频/恢复。未重启服务器，不宣称补丁已完成实服验证。

已执行 Genlite 201项、PlayerVault 62项测试与 package。离线双账本探针使用真实两个状态线程及原子文件，验证迁移回执丢失、满仓、源确认磁盘失败、两边重启和请求去重；单件物品字节为合成样例，不代表CE实物验证。复现：

```powershell
# 先分别构建/测试两个项目，再在 Genlite 根目录执行
python tools/warehouse/verify_playervault_connection.py
```

探针保存独立目录与日志到 `target/verification/warehouse-connection/probe-*`。仍需在测试服验证实际DSB成员变化、CE物品构建/序列化、两玩家GUI存取、真实经济扩容、Paper/Folia生命周期及玩家保存标记恢复。
