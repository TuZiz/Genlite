package cn.genlite.domain;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

/** One pending payment per machine; totals grow by machine, not by production tick. */
public record SaleLedger(Map<UUID,Sale> pending,Map<UUID,BigDecimal> income) {
    public SaleLedger {pending=Map.copyOf(pending);income=Map.copyOf(income);}
    public static SaleLedger empty() {return new SaleLedger(Map.of(),Map.of());}
}
