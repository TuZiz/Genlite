# 游戏设置：收益提示开关

用户要求：自动出售收益每10分钟汇总，在已有Invero游戏设置新增个人开关。
沿用已安装游戏设置：176×108底板、40×73卡片、Xerr fusion_pixel_quest_12_sc.ttf原生12px文字。已有全息/任务卡位置不动，新增右侧x118、y18卡片，热区为第7～9列的前4行，返回按钮不动。

资产ID income-on / income-off / income-unknown，文字「收益」「提示」，复用现有ON/OFF/灰线开关、木框和currency gold_coin图标。纯本地像素素材复合，不调用AI生成；不改变旧资产或字符编号。新字形使用settings字体E929～E92B，E927/E928仍为已有间距。

参考：leaf CraftEngine/resources/dreamskyblock/resourcepack/assets/dreamskyblock_menus/textures/gui/settings/；上次记录位于D:/codex/DreamSkyblock/output/imagegen/game-settings-preview/image-brief.md。
导出：integrations/invero/sale-notices/pack/，菜单integrations/invero/workspace/游戏设置.yml；预览art/gui/game-settings/preview-4x.png。
状态：三个40×73 RGBA状态图已复合导出，704×432最近邻三卡预览已目视检查，字体/PNG路径及新增字形引用已验证。游戏内尚未验证。不开启资源包构建或服务器重启。
