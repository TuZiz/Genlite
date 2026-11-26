package cn.genlite.gui;

import java.math.BigInteger;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WarehousePageTest {
    @Test void emptyStockStillHasOnePage() {
        var page=WarehousePage.of(Map.of(),99);
        assertEquals(0,page.index());assertEquals(1,page.pages());assertTrue(page.entries().isEmpty());
    }
    @Test void completePagingDoesNotDuplicateOrLoseTypes() {
        var stock=new HashMap<String,BigInteger>();
        for(int i=0;i<45;i++) stock.put("minecraft:item_"+String.format("%02d",i),BigInteger.valueOf(i+1));
        var visible=new HashSet<String>();
        for(int i=0;i<8;i++) {
            var page=WarehousePage.of(stock,i);
            assertEquals(8,page.pages());assertEquals(i==7?3:6,page.entries().size());assertEquals(45,page.types());
            for(var entry:page.entries()) assertTrue(visible.add(entry.item()));
        }
        assertEquals(stock.keySet(),visible);
    }
    @Test void quantityChangesDoNotResortItemsOrResetThePage() {
        var stock=new HashMap<String,BigInteger>();
        for(int i=0;i<12;i++) stock.put("minecraft:item_"+i,BigInteger.ONE);
        var before=WarehousePage.of(stock,1);
        stock.replaceAll((k,v) -> k.endsWith("9")?BigInteger.TEN.pow(100):BigInteger.TEN);
        var after=WarehousePage.of(stock,1);
        assertEquals(1,after.index());
        assertEquals(before.entries().stream().map(WarehousePage.Entry::item).toList(),after.entries().stream().map(WarehousePage.Entry::item).toList());
    }
    @Test void shrinkingStockClampsLastPageAndPreservesHugeCounts() {
        BigInteger huge=BigInteger.TEN.pow(100).add(BigInteger.valueOf(123));
        var page=WarehousePage.of(Map.of("minecraft:stone",huge,"minecraft:air",BigInteger.ZERO),4);
        assertEquals(0,page.index());assertEquals(1,page.types());assertEquals(huge,page.entries().getFirst().count());
    }
    @Test void overviewFormatsSmallCountsExactlyAndLargeCountsWithoutOverflow() {
        assertEquals("12,800",WarehousePage.visibleCount(BigInteger.valueOf(12800)));
        assertEquals("9,999,999",WarehousePage.visibleCount(BigInteger.valueOf(9999999)));
        assertEquals("1.00e7",WarehousePage.visibleCount(BigInteger.TEN.pow(7)));
        assertEquals("1.23e100",WarehousePage.visibleCount(new BigInteger("123"+"0".repeat(98))));
        assertTrue(WarehouseTitle.width("9,999,999")<=48);
        assertTrue(WarehouseTitle.width("1.23e100")<=48);
    }
}
