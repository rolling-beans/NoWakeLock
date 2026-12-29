package com.js.nowakelock.data.counter;

import java.util.concurrent.atomic.AtomicReference;

/** Lock-free admissions; only the provider may start/stop a session. No persistent fallback. */
public final class RamCapturePolicy {
    public static final int CALLBACK_LIMIT = 4096;
    public static final int MAX_DB_BYTES = 64 * 1024 * 1024;
    public static final RamCapturePolicy INSTANCE = new RamCapturePolicy(CALLBACK_LIMIT);
    public static final long REJECTED = -1;
    public static final class State {
        public final long epoch;
        public final int admitted, suppressed;
        public final String reason;
        public final long endedAtMs;
        State(long epoch, int admitted, int suppressed, String reason, long endedAtMs) {
            this.epoch = epoch; this.admitted = admitted; this.suppressed = suppressed; this.reason = reason; this.endedAtMs = endedAtMs;
        }
        public boolean running() { return "running".equals(reason); }
        public boolean writable() { return running() || "limit".equals(reason); }
    }
    private final int limit;
    private final AtomicReference<State> state = new AtomicReference<>(new State(0,0,0,"off",0));
    public RamCapturePolicy(int limit) {
        if (limit <= 0) throw new IllegalArgumentException("Invalid capture limit");
        this.limit = limit;
    }
    public State status() { return state.get(); }
    public void start(long epoch) { state.set(new State(epoch,0,0,"running",0)); }
    public boolean accepting() { return state.get().running(); }
    public long accept(long expectedEpoch, String name, String pkg, String instanceId) {
        for (;;) {
            State old = state.get();
            if (!old.running() || old.epoch != expectedEpoch) return REJECTED;
            if (name.length() > 1024 || pkg.length() > 256 || instanceId.length() > 2048) {
                State next = new State(old.epoch,old.admitted,old.suppressed+1,"field-limit",System.currentTimeMillis());
                if (state.compareAndSet(old,next)) return REJECTED;
                continue;
            }
            int count = old.admitted+1;
            State next = new State(old.epoch,count,old.suppressed,count >= limit ? "limit" : "running",count >= limit ? System.currentTimeMillis() : 0);
            if (state.compareAndSet(old,next)) return old.epoch;
        }
    }
    public boolean canPersist(long epoch) {
        State s = state.get();
        return s.epoch == epoch && s.writable();
    }
    public void stop(long epoch, String reason) {
        for (;;) {
            State old = state.get();
            if (old.epoch != epoch) return;
            if (state.compareAndSet(old,new State(epoch, old.admitted,old.suppressed,reason,old.endedAtMs != 0 ? old.endedAtMs : System.currentTimeMillis()))) return;
        }
    }
}
