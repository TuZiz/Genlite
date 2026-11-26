package cn.genlite.domain;

import java.math.BigDecimal;
import java.util.UUID;

/** Immutable durable price and payee snapshot; never repriced during retries. */
public record Sale(UUID id,UUID machine,UUID home,UUID payee,String item,int count,BigDecimal unitPrice,String phase) {
    public BigDecimal total() {return unitPrice.multiply(BigDecimal.valueOf(count));}
    public Sale phase(String next) {return new Sale(id,machine,home,payee,item,count,unitPrice,next);}
    public Sale machine(UUID next) {return new Sale(id,next,home,payee,item,count,unitPrice,phase);}
}
