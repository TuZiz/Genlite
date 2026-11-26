package cn.genlite.gui;

import java.util.List;

/** Six list entries. Adjacent transparent slots let names/counts share the icon's action. */
public final class WarehouseOverviewLayout {
    public static final List<String> SHAPE=List.of("OCCC OCCC","CCCC CCCC","OCCC OCCC","CCCC CCCC","OCCC OCCC","P  N GGGX");
    private WarehouseOverviewLayout() {}
    public static int entryAt(int slot) {
        if(slot<0 || slot>=45) return -1;
        int col=slot%9;
        return col<=3?slot/18*2:col>=5?slot/18*2+1:-1;
    }
}
