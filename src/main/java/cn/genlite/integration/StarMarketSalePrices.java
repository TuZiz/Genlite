package cn.genlite.integration;

import cn.genlite.domain.SalePrices;
import java.math.BigDecimal;
import java.util.*;
import org.bukkit.plugin.Plugin;

/** Global owner only. Settings/Product ABI checked in both local and cloud StarMarket jars. */
public final class StarMarketSalePrices {
    private StarMarketSalePrices() {}
    public static SalePrices read(Plugin market) throws ReflectiveOperationException {
        if(market==null || !market.isEnabled() || !Boolean.TRUE.equals(call(market,"getReady"))) return SalePrices.unavailable();
        return decode(call(market,"getSettings"));
    }
    public static SalePrices decode(Object settings) throws ReflectiveOperationException {
        BigDecimal unit=(BigDecimal)call(settings,"getUnit");
        if(unit.signum()<=0) throw new IllegalStateException("StarMarket money-unit must be positive");
        Map<?,?> configured=(Map<?,?>)call(settings,"getConfiguredProducts");
        var result=new HashMap<String,BigDecimal>();
        for(Object product:configured.values()) {
            if(!Boolean.TRUE.equals(call(product,"getRecycle"))) continue;
            long salvage=((Number)call(product,"getSalvage")).longValue();if(salvage<=0) continue;
            String material=(String)call(product,"getMaterial");
            if(!material.matches("[A-Z0-9_]+")) throw new IllegalStateException("Invalid StarMarket material "+material);
            String id="minecraft:"+material.toLowerCase(Locale.ROOT);
            if(result.putIfAbsent(id,unit.multiply(BigDecimal.valueOf(salvage)))!=null) throw new IllegalStateException("Duplicate StarMarket recycle material "+id);
        }
        return new SalePrices(result);
    }
    private static Object call(Object target,String name) throws ReflectiveOperationException {return target.getClass().getMethod(name).invoke(target);}
}
