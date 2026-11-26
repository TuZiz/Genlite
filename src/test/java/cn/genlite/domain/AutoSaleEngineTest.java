package cn.genlite.domain;

import cn.genlite.config.LogisticsConfiguration;
import cn.genlite.storage.AtomicStateFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import java.math.BigDecimal;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.logging.Logger;
import static org.junit.jupiter.api.Assertions.*;

class AutoSaleEngineTest {
    @TempDir Path temporary;
    @Test void scheduledProductionPublishesOneDurableOrderFuelDebitAndQuestCounterTogether() throws Exception {
        var base=TestRules.load();var types=new HashMap<>(base.types());var t=types.get("timber_generator");var levels=new HashMap<>(t.levels());var l=levels.get(3);
        levels.put(3,new Rules.Level(1,l.count(),l.fuelItems(),l.bufferItems(),l.valueMultiplier(),l.collectorSlots()));
        types.put("timber_generator",new Rules.Type(t.input(),t.output(),t.fuelPerItem(),t.baseValue(),levels,t.upgrades(),t.fuel(),t.range()));
        var r=new Rules(types,45,LogisticsConfiguration.load(Path.of("src/main/resources/logistics.yml")));
        var g=TestRules.machine("timber_generator",3,64).output(OutputMode.AUTO_SELL);var file=new AtomicStateFile(temporary.resolve("state.json"));file.read();file.write(new WorldState(2,Map.of(g.id(),g),Map.of()));
        var engine=new MachineEngine(file,r,Logger.getAnonymousLogger());var produced=new CountDownLatch(1);
        engine.questListener(c -> produced.countDown());engine.salePrices(new SalePrices(Map.of(t.output(),new BigDecimal("0.5"))));
        try {
            engine.start().get(5,TimeUnit.SECONDS);engine.lease(g.id(),true);assertTrue(produced.await(4,TimeUnit.SECONDS));
            var state=engine.snapshot();assertEquals(state,file.read());assertEquals(1,state.sales().pending().size());assertEquals(0,state.machines().get(g.id()).buffer());
            assertEquals(64-l.count()*t.fuelPerItem(),state.machines().get(g.id()).fuel());assertEquals((long)l.count(),state.questCounters().get(g.home()+"|genlite.produce:"+t.output()));
            assertTrue(state.parcels().isEmpty());assertTrue(state.warehouses().isEmpty());assertTrue(Files.exists(temporary.resolve("state.json.before-auto-sell.bak")));
            assertEquals("sale_pending",Production.status(state.machines().get(g.id()),r,state,Set.of(g.id())));
        } finally {engine.close();}
    }
}
