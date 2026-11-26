package cn.genlite.domain;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ProductionCycleTest {
    @Test void monotonicCycleClampsBeforeStartAfterDeadlineAndReset() {
        var cycle=new ProductionCycle(2000,1000);
        assertEquals(0,cycle.progress(900));assertEquals(0,cycle.progress(1000));
        assertEquals(.5,cycle.progress(1500));assertEquals(1,cycle.progress(2000));assertEquals(1,cycle.progress(2100));
        assertEquals(0,new ProductionCycle(3000,1000).progress(2000));
    }
}
