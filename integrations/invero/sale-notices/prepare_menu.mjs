import fs from 'node:fs';
import YAML from 'file:///D:/infinite-canvas/canvas-agent/node_modules/yaml/dist/index.js';
const root='D:/codex/Genlite';
const source=process.argv[2]??'C:/Users/32633/Desktop/leaf/plugins/Invero/workspace/游戏设置.yml';
const doc=YAML.parseDocument(fs.readFileSync(source,'utf8'));
doc.set('layout',['HHHQQQSSS','HHHQQQSSS','HHHQQQSSS','HHHQQQSSS','   BBB   ']);
if(!doc.get('title').includes('\ue92b')) doc.set('title',doc.get('title')+'<font:dreamskyblock_menus:settings_space>\ue928</font><font:dreamskyblock_menus:settings>\ue92b</font>');
doc.setIn(['items','S'],{
  material:'PAPER', item_model:'dreamskyblock_menus:hitbox',
  name:'<#F5D39A>✦ 自动出售收益提示 <#8A9A86>| <#D2BA90>个人显示',
  lore:['','<#D2BA90> ▪ 每 <#FFD17A>10 分钟<#D2BA90>汇总收益与当前余额','<#D2BA90> ▪ 关闭后不影响出售和金币到账','','<#FFD17A> ▶ 左键点击切换开关'],
  action:{left:'playerPerform "genlite notices"\ntrue'}
});
let watch=doc.getIn(['nodes','Settings__Watch','value']);
// Match existing indentation without changing the original script's other branches.
if(!watch.includes('function income()')) {
watch=watch.replace(/([ \t]*)function tracking\(\) \{/, (_,space)=>`${space}function income() {\n${space}    var p = plugin('Genlite');\n${space}    if (p == null || !p.saleNoticesReady(viewer.getUniqueId())) return 'unknown';\n${space}    return p.saleNoticesEnabled(viewer.getUniqueId()) ? 'on' : 'off';\n${space}}\n${space}function tracking() {`);
watch=watch.replace("var qChars = {on: '\\ue924', off: '\\ue925', unknown: '\\ue926'};", "var qChars = {on: '\\ue924', off: '\\ue925', unknown: '\\ue926'};\n    var sChars = {on: '\\ue929', off: '\\ue92a', unknown: '\\ue92b'};");
watch=watch.replace('function title(h, q)', 'function title(h, q, s)');
watch=watch.replace("+ qChars[q] + '</font>';", "+ qChars[q] + '</font>' +\n            '<font:dreamskyblock_menus:settings_space>\\ue928</font>' +\n            '<font:dreamskyblock_menus:settings>' + sChars[s] + '</font>';");
watch=watch.replace("var h = read('holograms', hologram), q = read('tracking', tracking);", "var h = read('holograms', hologram), q = read('tracking', tracking), s = read('income', income);");
watch=watch.replace("var key = h + '/' + q;", "var key = h + '/' + q + '/' + s;");
watch=watch.replace('setTitle(title(h, q))','setTitle(title(h, q, s))');
}
if(!watch.includes('sChars[s]') || !watch.includes("s = read('income', income)") || !watch.includes('function income()')) throw Error('Installed watcher no longer matches verified baseline');
doc.setIn(['nodes','Settings__Watch','value'],watch);
const out=process.argv[3]??root+'/integrations/invero/workspace';fs.mkdirSync(out,{recursive:true});
fs.writeFileSync(out+'/游戏设置.yml',doc.toString({defaultStringType:'QUOTE_SINGLE',lineWidth:0}));
fs.writeFileSync(root+'/integrations/invero/sale-notices/watch.js',watch);
console.log('Prepared three-card menu; original buttons, return, and session-owned title watcher preserved.');
