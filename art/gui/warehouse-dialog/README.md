# 中央仓库 · Rafter Dialog 预览

当前状态：用户已取消 Dialog，继续采用 `../warehouse-overview/redesign-v3/warehouse-list-full.png` 的六格箱子 UI。本目录保留历史探索，未部署，不是当前开发方案。

状态：当前服务器 Rafter JAR 的离线编译、文本度量、布局校验和资源包构建已通过；首页、第二页、空仓库及点击区域已目视检查。不是游戏截图，尚未接入 Genlite 业务，也未部署到服务器。

## 外观和交互边界

- 480×306 逻辑尺寸，双列六项，细边框、低饱和深绿底、金色选中态与库存数量。
- 使用 Xerr 现有 `fusion_pixel.ttf` 原文件；普通文字 10px，标题 20px。当前 Rafter 要求整数字宽，不能任意设置为 12px、14px、16px。
- 图标直接复用 Genlite 已有 CE 材料贴图。本版使用图片节点展示图标，不模拟真实 ItemStack 或悬停物品 Lore。
- 选中条目、翻页与关闭使用 Rafter 结构化动作。存取按钮只改变预览提示，不读取或修改真实库存；全局仓库只保留入口外观。
- Dialog 无箱子槽位拖放：正式实现需按钮提交存取，或者打开原有箱子界面。此预览不绘制、不修改玩家背包。
- 示例物品和数量为静态数据；页内名称、数量、状态文字是独立文本节点，未烘焙到底图中。

## 文件

- `project/core/menus/warehouse.yml`：可编辑菜单，入口 `genlite:warehouse-preview`，页面 `home` / `next` / `empty`。
- `project/core/ui/`：隔离预览主题、与 Xerr 一致的字体和图像素材。
- `project/generate/contract/`：当前安装 JAR 实际导出的 Schema、布局、资源度量与源指纹。
- `project/generate/validation/report.txt`：实际离线检查记录。
- `previews/`：三种状态的预览、点击区域及渲染限制报告。
- `project/generate/resource-pack/` 和 `resource-pack.zip`：本版独立预览包。
- `design.py`：确定性底图与示例菜单生成；`OfflinePreview.java` / `build.py`：匹配当前服务器 JAR 的离线适配器。

创作 CLI 当前未安装。适配器仅调用服务器 JAR 内的 MenuRepository、AuthoringExport、PreviewRenderer、PackBuild，不启服、不执行脚本或业务动作。构建需 Java 25、Python/Pillow/PyYAML，以及当前服务器 Rafter JAR 和本地缓存依赖；脚本中的服务器路径可调整。

## 插件自带素材与 CE 合并路径

正式落地建议：**Genlite JAR 内嵌菜单、字体和贴图源文件 → 释放到 Rafter 的 Genlite 专属素材/菜单路径 → Rafter 统一编译一次 → CE 合并统一生成包**。主题必须局部指定，不能用本预览的全局 `theme.yml` 覆盖服务器主题。共享字体须校验哈希，冲突时明确报错。

当前编译器把字体图集和着色器输出到 `assets/rafter` 与 `assets/minecraft`。因此本独立预览包不能与服务器另一份独立构建的 Rafter 包直接叠加，否则可能覆盖字形分配或着色器。Genlite 可以打包素材源文件，但不应把这份独立编译结果当作可随意叠加的生产资源。

CE 最终应只合并一份统一 Rafter 构建产物。按当前 Rafter 实际输出目录，可在 CE 原有 `resource-pack.merge-external-folders` 列表中追加 `Rafter/generate/resource-pack`，保留现有 Xerr 等条目；若由 Genlite 复制统一构建结果到 `Genlite/generated/resource_pack`，则只选择该路径，不能两份同时合并。路径方案需在正式接入时实现生命周期与生成时序，本轮未实现自动释放、构建触发或部署。

合并后还需检查 Xerr/Rafter 的 Minecraft 字体与着色器冲突，并在实际客户端验证 GUI 缩放、悬停、点击、资源包加载与存取业务。本次不声称已完成这些运行时验证。
