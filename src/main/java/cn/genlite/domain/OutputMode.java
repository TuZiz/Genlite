package cn.genlite.domain;

public enum OutputMode {
    DROP, COLLECTOR, WAREHOUSE, AUTO_SELL;
    /** Legacy cycle; sale eligibility is decided by MachineActions. */
    public OutputMode next() {return switch(this) {case DROP -> COLLECTOR;case COLLECTOR -> WAREHOUSE;case WAREHOUSE,AUTO_SELL -> DROP;};}
    public String key() {return name().toLowerCase(java.util.Locale.ROOT);}
}
