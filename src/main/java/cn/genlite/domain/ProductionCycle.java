package cn.genlite.domain;

/** Cosmetic monotonic clock projection, published only after the production commit. */
public record ProductionCycle(long deadlineNanos,long intervalNanos) {
    public double progress(long now) {
        return intervalNanos<=0?0:Math.max(0,Math.min(1,1.0-(double)(deadlineNanos-now)/intervalNanos));
    }
}
