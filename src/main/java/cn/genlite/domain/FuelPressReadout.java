package cn.genlite.domain;

/** One projection for all three machine surfaces. No scheduler or inventory access. */
public record FuelPressReadout(State state, int seconds, int straw, int fuel, int missing) {
    public enum State { PRESSING, NEEDS_STRAW, FULL, PAUSED }

    public static FuelPressReadout of(Machine machine,boolean active,double progress) {
        return of(machine,active,progress,false);
    }

    public static FuelPressReadout of(Machine machine,boolean active,double progress,boolean canDeliver) {
        int missing=Math.max(0,FuelPress.INPUT-machine.input());
        State state=machine.removed() || machine.paused() || !active ? State.PAUSED
            : FuelPress.full(machine) && !canDeliver ? State.FULL : missing>0 ? State.NEEDS_STRAW : State.PRESSING;
        int seconds=state==State.PRESSING ?
            Math.clamp((int)Math.ceil(FuelPress.SECONDS*(1-progress)),1,FuelPress.SECONDS) : 0;
        return new FuelPressReadout(state,seconds,machine.input(),machine.buffer(),missing);
    }

    public int panelFrame() {
        return switch(state) {
            case PRESSING -> seconds;
            case NEEDS_STRAW -> FuelPress.SECONDS+missing;
            case FULL -> FuelPress.SECONDS+4;
            case PAUSED -> FuelPress.SECONDS+5;
        };
    }
}
