# Genlite 开发约定

## 项目与构建

- 本仓库负责机器玩法。Java 25、Maven、Paper API `26.2.build.126-stable`；声明 Folia 支持。CraftEngine 26.9.2 为必需依赖，DreamSkyblock 与 Xerr 为可选集成。
- 入口 `cn.genlite.GenlitePlugin` 只装配生命周期。`config` 加载配置及幂等迁移；`domain` 纯业务；`storage` 原子持久化；`platform` 玩家/世界交互和调度；`gui` 菜单和会话；`display` 字效；`integration` 外部插件；`api` 任务接口。
- 构建 `mvn test package`。本机 Maven 在 `target/compat-tools/apache-maven-3.9.11/bin/mvn.cmd`。本地依赖位置由 pom.xml 的 `plugins.dir` 指定，禁止将 Paper、CE、DreamSkyblock、Xerr API 打进 JAR。
- 工作区可能存在用户尚未提交的跨任务修改，不重置、不清理、不覆盖无关文件；只有明确要求才提交、推送、重启或重建服务器资源包。

## 当前业务事实

- 生成器通过手动绑定物流核心共享燃料能力，核心不是向各生成器背包搬运燃料。保留产出传输粒子、各生成器颜色、机器全息字开关。
- 拆机保存输出方式和绑定；重新放置时绑定仍有效则继续使用，失效则回退原地掉落。基础熔炼机已退役，不重新添加。
- 未切换的原仓库为 **空岛 UUID 归属**，不是玩家背包；`WorldState.warehouses` 保存旧库存。启用PlayerVault DSB后，原库存按同一home UUID幂等导入team账户，同种资源占一格，数量BigInteger。不得把格数误改为最大堆叠数量。
- 机器数据、待领取凭证、WarehouseLink切换标记/outbox/迁移清单同属Genlite原子状态（schema2，兼容读1）。缓冲移入outbox与扣除必须同一事务；目标回执后才清投递、计数与发粒子。每机最多一笔等待，失效/满仓/超时保留同ID和字节重试。

## 仓库拆分边界

- 独立仓库项目位于 `D:/codex/PlayerVault`。它负责个人及可选DSB队伍仓库、信任、容量、付费解锁、存取、分页、持久化和集成 API。
- Genlite 保留生成器、物流核心、共享燃料、传输特效和机器任务计数；通过 PlayerVault API 访问仓库，不读写其数据文件。
- 旧共享库存只能映射同一DSB home UUID的team账户；禁止选岛主、复制给成员或同时消费两份库存。首次切换备份原状态文件，迁移批次与BigInteger数量保留审计，目标importTeam保留旧容量/合并溢出且不扣款。
- PlayerVault的dsb.enabled=true且服务就绪时自动切换库存和产出，中央入口打开team仓库；初次未安装/关闭DSB保留旧模式。切换标记一旦落盘，即使关闭/移除依赖也不得重开旧库。global心跳发现API和编码独立物品，state线程持久化；禁止将ItemStack交给IO线程。详见 `docs/PlayerVault连接.md`；构建/离线探针不代表实服验证。

## UI 与资源

- 中央仓库保留箱子六项清单，两列三行；不使用 Dialog，不改变玩家背包及快捷栏外观。每项可存取，旧全局仓库中心按钮返回总览。
- 首行名称/数量 top20/32；后两行 top53/65、89/101。图标仍为原版槽位；文字贴近图标左对齐，间隔4px。只在同列存在下一项时绘制短分隔线。
- 菜单一文件一界面，`gui/*.yml` 写 Shape、物品、动作及名称 Lore；反馈写 `lang/*.yml`。MiniMessage RGB、YAML 文案单引号、统一递归 nonItalic；禁止硬编码玩家文案。
- 原版固定名称由 `tools/warehouse/vanilla_zh.properties` 构建生成，客户端翻译不会回传服务端。保留稳定字形分配与自定义优先级，不重排旧编号。真实物品定义由 CE 所有，不用展示 Lore 覆盖库存实例。
- 资源脚本和字体布局验证见 `docs/中央仓库总览.md`。新插件不可发布同名 genlite 资源或抢占既有默认字体字符。

## 事务、线程与交付

- `GameTasks` 管理 global、region、player 所有权；Paper 与 Folia 均使用实际 Paper 调度 API。异步不可读世界、实体背包或菜单状态。
- `MachineEngine` 单写入线程完成业务事务和磁盘 IO，成功落盘后才发布不可变快照。存取必须经过凭证/托管，玩家退出、禁用或回调迟到不能重复发放。
- 持久化、资源导出和配置 IO 异步执行；保留原文件、未知字段和中文注释，迁移带版本且幂等，错误注明文件与路径。不得无日志回退默认值。
- 使用 mc-plugin-neuron 的 begin/validate/finish 记录真实证据；现有源码和依赖是首要 API 依据。
- 按变更范围运行最小测试和必要构建，检查最大文件与职责边界。区分编译、离线验证、实服验证和用户认可，不把 `folia-supported` 声明当作实测。
- 同步服务器前备份，JAR 放 `plugins/update`；不动机器库存、不热卸载插件。未要求发布时以源码和构建产物交付。

- 机器菜单已接入四行原生像素面板；gui/generator.yml 与 gui/core.yml 分开配置，燃料/仓库真实图标分别位于零起算slot9/14。素材与迁移见 docs/机器像素面板.md；未实服验收，不改玩家背包。
- 机器面板版本8保留米白仪器机壳与红/绿LCD，仅三按钮文字按50px按钮居中、底行top78；v7迁移只修改按钮排版和颜色，不覆盖自定义LCD/文案。未采用art中的其他整套设计候选。

- 自动出售使用 StarMarket 系统回收价、默认3级解锁，订单持久化 SENDING 后付款，结果不确定不自动重付。实际 Vault 提供者为 Ecolink 时使用异步 `creditVaultQuiet`，不得失败后回退 Vault 再付款；成功回执落盘后计入在线会话每10分钟收益汇总。玩家可在Invero游戏设置或`/genlite notices`切换个人提示，PDC随玩家正常保存；关闭/退出/禁用清空，不补刷，不影响入账。详见 `docs/生成器自动出售.md`。
- 自动出售默认生成器3级解锁，无需核心；StarMarket运行时configuredProducts系统回收价经Vault支付机器放置者。只卖新产物，沿用燃料规则。WorldState.sales与耗能原子保存，SENDING异常记录禁止盲目重付；人工恢复须先核对经济流水。拆放移动本机累计及待结算来源，但保留原订单收款人。见docs/生成器自动出售.md。
