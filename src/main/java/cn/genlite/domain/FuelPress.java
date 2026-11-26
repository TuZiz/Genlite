package cn.genlite.domain;

import java.util.Map;

/** One press batch converts three straw into two pieces of ordinary fuel. */
public final class FuelPress {
    public static final String TYPE = "fuel_press";
    public static final String STRAW = "nextdoorfarm:golden_rice_harvest";
    public static final String FUEL = "genlite:fuel";
    public static final int SECONDS = 30;
    public static final int INPUT = 3, OUTPUT = 2, CAPACITY = 64;

    private FuelPress() {}

    public static boolean is(Machine machine) { return TYPE.equals(machine.type()); }

    public static Rules.Type rules() {
        return new Rules.Type(STRAW, FUEL, 0, 0,
                Map.of(1, new Rules.Level(SECONDS, OUTPUT, 1, CAPACITY, 1, 27)),
                Map.of(), new Rules.Fuel(FUEL, 1), null);
    }

    public static boolean full(Machine machine) { return machine.buffer() > CAPACITY - OUTPUT; }

    public static boolean canRun(Machine machine) {
        return canRun(machine,false);
    }

    static boolean canRun(Machine machine, boolean canDeliver) {
        return !machine.paused() && !machine.removed() && (canDeliver || !full(machine)) && machine.input() >= INPUT;
    }

    static Machine finish(Machine machine,boolean storeLocally) {
        int stored=machine.buffer()+(storeLocally?OUTPUT:0);
        return machine.contents(0,machine.input()-INPUT,stored,machine.inventory());
    }
}
