# leaf 部署记录

2026-11-11：已部署连接版文件，未启动、重启或热重载服务器。

- Genlite：`C:/Users/32633/Desktop/leaf/plugins/update/Genlite-1.0.0.jar`，正常启动时替换旧版本。
- PlayerVault首次安装：`C:/Users/32633/Desktop/leaf/plugins/PlayerVault-1.0.0.jar`，新插件必须放plugins根目录供服务端发现。
- 已初始化8份PlayerVault运行配置，`sharing.yml:dsb.enabled=true`；个人/信任开启，金币/星愿点开启、PlayerPoints关闭，其余配置保持构建包默认。
- 备份：`C:/Users/32633/Desktop/leaf/.codex-backups/genlite-playervault-deploy-20261111-120853`。包含原Genlite配置/库存、已安装及旧待更新JAR、部署清单。
- 两份JAR SHA256与已通过测试的构建一致；8份YAML解析与布尔开关检查通过；Genlite原库存SHA256前后一致。
- 下次正常启动后才实际加载、切换和迁移库存。真实服务器及玩家流程仍待验证；不要将本次文件部署写成库存已迁移。

详细校验与哈希见 `target/verification/leaf-deployment/deployment.json`；功能及迁移说明见 [PlayerVault连接](PlayerVault连接.md)。

## 2026-11-11 机器像素面板部署
- 生成器与物流核心菜单已迁移为 machine-panel-version 3，保留原悬停文字、未知字段和注释；迁移在副本上二次执行通过后同步。
- 新 JAR：plugins/update/Genlite-1.0.0.jar，411650 字节；未覆盖运行中的正式 JAR。
- 同步 CE configuration/界面/机器面板.yml 和 textures/font/machine 目录；连同菜单及 JAR 共133文件，SHA256逐项一致。
- 备份：C:/Users/32633/Desktop/leaf/.codex-backups/genlite-machine-panels-20261111-195051。
- 清单：target/verification/machine-ui/deployment.json；备份目录也有副本。
- 未修改机器或仓库库存；未重启、未热卸载、未重建资源包。下次启动加载JAR，并重建下发CE资源包后验收。

## 机器材料Lore与文字修正
版本4菜单、9px升级材料字体图标及基线修正已同步。备份：C:/Users/32633/Desktop/leaf/.codex-backups/genlite-lore-icons-20261111-200105。138文件SHA256一致；清单target/verification/machine-ui/lore-deployment.json。未改库存、未重启、未重建资源包。

## 机器文案统一与可产数量修复
已暂存新JAR并迁移两个菜单、语言、机器HUD和核心全息配置；备份C:/Users/32633/Desktop/leaf/.codex-backups/genlite-unified-wording-20261111-201850。141文件哈希一致，CE资源变化0；清单target/verification/machine-ui/unified-deployment.json。未改库存、未重启；本次沿用现有资源包。

## 2026-11-12 仪器面板v7
运行绿底/非运行暗红底，生成器与物流核心共用仪器样式。备份：C:\Users\32633\Desktop\leaf\.codex-backups\genlite-instrument-20261112-124146。同步142文件并核对SHA256；JAR放plugins/update，正式运行JAR仅备份。两份配置在副本执行实际迁移并二次幂等校验；211测试通过。未改账本，未重启和重建CE包，实服待验收。
