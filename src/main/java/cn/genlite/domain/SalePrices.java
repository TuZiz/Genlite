package cn.genlite.domain;

import java.math.BigDecimal;
import java.util.Map;

/** Published on global, consumed as an immutable snapshot by the state writer. */
public record SalePrices(Map<String,BigDecimal> prices) {
    public SalePrices {prices=Map.copyOf(prices);if(prices.values().stream().anyMatch(p -> p.signum()<=0)) throw new IllegalArgumentException("Nonpositive sale price");}
    public static SalePrices unavailable() {return new SalePrices(Map.of());}
    public BigDecimal price(Machine m,Rules rules) {
        var price=prices.get(rules.types().get(m.type()).output());
        return price!=null && price.multiply(BigDecimal.valueOf(rules.level(m).count())).compareTo(new BigDecimal("1000000000"))<=0?price:null;
    }
}
