package cn.genlite.domain;

/** Generator unlock, independent of warehouse/core connectivity. */
public record AutoSellRules(boolean enabled,int unlockLevel) {
    public AutoSellRules {if(unlockLevel<1 || unlockLevel>5) throw new IllegalArgumentException("auto-sell.yml:unlock-level="+unlockLevel+"; expected 1..5");}
    public static AutoSellRules defaults() {return new AutoSellRules(true,3);}
    public boolean unlocked(Machine m) {return enabled && !m.collectorType() && !FuelPress.is(m) && m.level()>=unlockLevel;}
}
