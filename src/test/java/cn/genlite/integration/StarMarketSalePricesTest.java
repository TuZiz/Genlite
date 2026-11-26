package cn.genlite.integration;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class StarMarketSalePricesTest {
    public record Product(String material,long salvage,boolean recycle) {
        public String getMaterial() {return material;} public long getSalvage() {return salvage;}public boolean getRecycle() {return recycle;}
    }
    public static class Settings {
        public BigDecimal getUnit() {return new BigDecimal("0.1");}
        public Map<String,Product> getConfiguredProducts() {return Map.of("logs",new Product("OAK_LOG",5,true),"stone",new Product("COBBLESTONE",1,true),"disabled",new Product("IRON_INGOT",20,false),"zero",new Product("DIRT",0,true));}
        public Map<String,Product> getProducts() {throw new AssertionError("Player listings/expanded open listings are not recycle rules");}
    }
    @Test void readsOnlyConfiguredRecyclingPricesNotPlayerOffersOrCustomPaperIds() throws Exception {
        var prices=StarMarketSalePrices.decode(new Settings()).prices();
        assertEquals(Map.of("minecraft:oak_log",new BigDecimal("0.5"),"minecraft:cobblestone",new BigDecimal("0.1")),prices);
        assertFalse(prices.containsKey("genlite:oak_log"));
    }
}
