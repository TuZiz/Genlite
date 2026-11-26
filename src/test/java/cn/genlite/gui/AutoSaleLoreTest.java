package cn.genlite.gui;

import cn.genlite.config.*;
import cn.genlite.domain.*;
import cn.genlite.display.MachineText;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.gson.GsonComponentSerializer;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.nio.file.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class AutoSaleLoreTest {
    @Test void realDynamicLoreAndTitlesHavePricesPayeesUnlockAndNoUnresolvedTags() throws Exception {
        var definitions=MachineConfigurations.read(Path.of("src/main/resources/genlite"));var rules=new Rules(definitions.rules().types(),45,LogisticsConfiguration.load(Path.of("src/main/resources/logistics.yml")));
        var language=new YamlConfiguration();language.load(Path.of("src/main/resources/lang/zh_cn.yml").toFile());var messages=new Messages(language);
        var menu=new YamlConfiguration();menu.load(Path.of("src/main/resources/gui/generator.yml").toFile());var text=new MachineText(rules,definitions.displays(),messages,Component::text);
        var exported=new ArrayList<Map<String,Object>>();
        for(int level:List.of(2,3)) for(boolean available:List.of(false,true)) for(OutputMode mode:OutputMode.values()) {
            if(level==2 && mode==OutputMode.AUTO_SELL) continue;
            var m=Machine.create(new Position(UUID.randomUUID(),"test",0,64,0),UUID.randomUUID(),UUID.randomUUID(),"timber_generator",level).contents(64,0,0,Map.of()).output(mode);
            var draft=WorldState.empty().draft();draft.machines.put(m.id(),m);draft.saleIncome.put(m.id(),new BigDecimal("1234.50"));var state=draft.freeze();
            var prices=available?new SalePrices(Map.of("minecraft:oak_log",new BigDecimal("0.5"))):SalePrices.unavailable();
            var values=MachinePanelValues.of(menu,m,rules,state,Set.of(m.id()),text.variables(m,state,Set.of(m.id())),messages,prices);
            AutoSaleText.add(values,m,rules,state,prices,messages);values.put("sale_payee",Component.text("Tu_Zi"));
            values.put("sale_quote",available?messages.render(menu.getString("sale.unit-price"),values):messages.key("sale.no-price"));
            var lore=MachineOutputLore.build(menu,"elements.O.",m,rules,values,messages);String plain=plain(lore);
            assertFalse(plain.contains("<"));assertTrue(plain.endsWith("打开中央仓库"));
            if(mode!=OutputMode.AUTO_SELL) {
                for(String symbol:List.of("O","o")) {
                    String other=plain(MachineOutputLore.build(menu,"elements."+symbol+".",m,rules,values,messages));
                    for(String saleLabel:List.of("自动出售：","回收单价","收款玩家","本机累计","待入账","仅出售新产物","解锁自动出售")) assertFalse(other.contains(saleLabel),mode+": "+other);
                    assertFalse(other.contains("Tu_Zi"));assertFalse(other.contains("1234.5"));
                    assertTrue(other.contains("当前模式"));assertTrue(other.contains("切换输出模式"));assertTrue(other.endsWith("打开中央仓库"));
                }
            } else {assertTrue(plain.contains("Tu_Zi"));assertTrue(plain.contains("1234.5"));assertTrue(plain.contains(available?"0.5":"暂不可售"));assertEquals(available?"自动出售":"出售暂停",plain(List.of(values.get("panel_status"))));}
            var title=new MachinePanelTitle(menu,messages).title(values);assertNonItalic(title);
            for(Component line:lore) assertNonItalic(line);
            if(mode==OutputMode.AUTO_SELL && available) {
                for(String symbol:List.of("O","o")) {
                    var raw=menu.getStringList("elements."+symbol+".lore");
                    for(int i=0;i<raw.size();i++) {
                        var result=raw.get(i).equals("<sale_details>")?Component.join(net.kyori.adventure.text.JoinConfiguration.newlines(),
                                lore.subList(i,i+menu.getStringList("sale.available-lore").size())):messages.render(raw.get(i),values);
                        emit(exported,"src/main/resources/gui/generator.yml","elements."+symbol+".lore."+i,raw.get(i),result);
                    }
                }
            }
            if(level==2) assertTrue(plain(MachineUpgradeLore.build(menu,messages,m,rules,values,Map.of())).contains("解锁自动出售"));
        }
        for(String key:language.getKeys(true)) if(language.isString(key)) {
            var fixture=Map.of("request",Component.text("00000000-0000-0000-0000-000000000001"),"payee",Component.text("Tu_Zi"),"coins",Component.text("0.5"),"state",messages.key("sale.state.checking"),
                    "item",Component.text("原石"),"amount",Component.text(2),"owned",Component.text(8));
            var dynamic=new HashMap<>(fixture);
            if(key.equals("sale.income-summary")) {dynamic.put("amount",Component.text("$1.40"));dynamic.put("balance",Component.text("$55786.39"));}
            var component=messages.format(key,dynamic);assertNonItalic(component);emit(exported,"src/main/resources/lang/zh_cn.yml",key,language.getString(key),component);
            if(key.equals("sale.income-summary")) assertEquals("+$1.40 │ 当前余额：$55786.39 （自动出售）",plain(List.of(component)));
        }
        var file=Path.of("target/verification/auto-sell/components.json");Files.createDirectories(file.getParent());Files.writeString(file,new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(exported));
    }
    private void emit(List<Map<String,Object>> output,String path,String field,String raw,Component result) throws Exception {
        var placeholders=new ArrayList<String>();var matcher=java.util.regex.Pattern.compile("<([a-z_]+)>").matcher(raw);
        while(matcher.find()) placeholders.add(matcher.group(1));
        output.add(Map.of("path",path,"field",field,"text_hash",java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(raw.getBytes(java.nio.charset.StandardCharsets.UTF_8))),
                "component",com.google.gson.JsonParser.parseString(GsonComponentSerializer.gson().serialize(result)),"placeholders",placeholders,
                "runtime",Map.of("source","plugin_test","entry","MachineOutputLore.build / Messages.format")));
    }
    private String plain(List<Component> lines) {return String.join("\n",lines.stream().map(PlainTextComponentSerializer.plainText()::serialize).toList());}
    private void assertNonItalic(Component c) {assertEquals(TextDecoration.State.FALSE,c.decoration(TextDecoration.ITALIC));c.children().forEach(this::assertNonItalic);}
}
