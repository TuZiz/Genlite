package cn.genlite.integration;

import java.math.BigDecimal;
import java.util.*;

/** Ephemeral online-session totals; no storage/replay. Safe for state, global and player ownership threads. */
public final class SaleEarnings {
    static final long INTERVAL=java.util.concurrent.TimeUnit.MINUTES.toNanos(10);
    public record Notice(UUID player,UUID session,BigDecimal amount) {}
    private final Map<UUID,UUID> sessions=new HashMap<>();
    private final Map<UUID,BigDecimal> totals=new HashMap<>();
    private final Set<UUID> muted=new HashSet<>();
    private long next;
    public SaleEarnings() {this(System.nanoTime());}
    SaleEarnings(long now) {next=now+INTERVAL;}
    public synchronized void join(UUID player) {join(player,true);}
    public synchronized void join(UUID player,boolean enabled) {
        sessions.put(player,UUID.randomUUID());totals.remove(player);
        if(enabled) muted.remove(player);else muted.add(player);
    }
    public synchronized boolean ready(UUID player) {return sessions.containsKey(player);}
    public synchronized boolean enabled(UUID player) {return ready(player) && !muted.contains(player);}
    public synchronized void enabled(UUID player,boolean enabled) {
        if(ready(player) && enabled(player)!=enabled) join(player,enabled);
    }
    public synchronized void quit(UUID player) {sessions.remove(player);totals.remove(player);muted.remove(player);}
    public synchronized Runnable confirmation(UUID player,BigDecimal amount) {
        UUID session=enabled(player)?sessions.get(player):null;
        return () -> record(player,session,amount);
    }
    private synchronized void record(UUID player,UUID session,BigDecimal amount) {
        if(enabled(player) && session!=null && session.equals(sessions.get(player)) && amount.signum()>0) totals.merge(player,amount,BigDecimal::add);
    }
    public synchronized boolean current(Notice notice) {return enabled(notice.player()) && notice.session().equals(sessions.get(notice.player()));}
    public synchronized void restore(Notice notice) {
        if(current(notice)) totals.merge(notice.player(),notice.amount(),BigDecimal::add);
    }
    public synchronized List<Notice> drain() {
        var notices=new ArrayList<Notice>();
        totals.forEach((player,amount) -> {UUID session=sessions.get(player);if(session!=null) notices.add(new Notice(player,session,amount));});
        totals.clear();return List.copyOf(notices);
    }
    public synchronized List<Notice> drainDue(long now) {
        if(now-next<0) return List.of();next=now+INTERVAL;return drain();
    }
    public synchronized void clear() {sessions.clear();totals.clear();muted.clear();}
}
