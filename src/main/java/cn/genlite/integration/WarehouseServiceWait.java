package cn.genlite.integration;

import java.util.concurrent.TimeUnit;

/** Global heartbeat only. Normal asynchronous dependency startup gets a grace period, prolonged outages remain visible. */
final class WarehouseServiceWait {
    private boolean waiting,warned;
    private long since,lastWarning;
    boolean warning(long now,boolean ready) {
        if(ready) {waiting=false;warned=false;return false;}
        if(!waiting) {waiting=true;since=now;return false;}
        if(now-since<TimeUnit.SECONDS.toNanos(30) || warned && now-lastWarning<TimeUnit.SECONDS.toNanos(60)) return false;
        warned=true;lastWarning=now;return true;
    }
}
