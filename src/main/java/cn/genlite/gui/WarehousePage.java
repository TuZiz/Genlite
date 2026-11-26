package cn.genlite.gui;

import java.math.BigInteger;
import java.util.*;

/** Immutable view of the same durable warehouse; never copies or changes stored stock. */
record WarehousePage(int index,int pages,int types,List<Entry> entries) {
    static final int SIZE=6;
    record Entry(String item,BigInteger count) {}
    static WarehousePage of(Map<String,BigInteger> stock,int requested) {
        var all=new TreeMap<>(stock).entrySet().stream().filter(e -> e.getValue().signum()>0)
                .map(e -> new Entry(e.getKey(),e.getValue())).toList();
        int pages=Math.max(1,(all.size()+SIZE-1)/SIZE);
        int index=Math.clamp(requested,0,pages-1),start=index*SIZE;
        return new WarehousePage(index,pages,all.size(),List.copyOf(all.subList(start,Math.min(start+SIZE,all.size()))));
    }
    /** Keep short numbers exact; unusually large values remain exact in item lore. */
    static String visibleCount(BigInteger count) {
        String digits=count.toString();
        if(digits.length()>7) return digits.charAt(0)+"."+digits.substring(1,3)+"e"+(digits.length()-1);
        return digits.replaceAll("(?<=\\d)(?=(\\d{3})+$)",",");
    }
}
