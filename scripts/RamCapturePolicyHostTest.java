import com.js.nowakelock.data.counter.RamCapturePolicy;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public class RamCapturePolicyHostTest {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] args) throws Exception {
        RamCapturePolicy policy = new RamCapturePolicy(1000);
        check(!policy.accepting());
        check(policy.accept(0,"tag","pkg","id") == -1);
        policy.start(10);
        check(policy.accept(9,"tag","pkg","id") == -1);
        ExecutorService workers = Executors.newFixedThreadPool(8);
        AtomicInteger admitted = new AtomicInteger();
        for (int i=0;i<8;i++) workers.submit(() -> {
            for (int n=0;n<2000;n++) if (policy.accept(10,"tag","pkg","id") == 10) admitted.incrementAndGet();
        });
        workers.shutdown();
        check(workers.awaitTermination(15,TimeUnit.SECONDS));
        check(admitted.get()==1000 && policy.status().admitted==1000);
        check(!policy.accepting() && policy.canPersist(10));
        long cutoff = policy.status().endedAtMs;
        check(cutoff > 0);
        policy.stop(10,"stopped");
        check(!policy.canPersist(10) && policy.status().endedAtMs == cutoff);
        policy.start(12);
        policy.stop(10,"storage-error");
        check(policy.accepting() && policy.accept(10,"tag","pkg","id")==-1);
        check(policy.accept(12,"a".repeat(1025),"pkg","id")==-1);
        check(policy.status().reason.equals("field-limit") && !policy.canPersist(12));
        policy.start(13);
        check(policy.accept(13,"tag","pkg","id")==13);
        policy.stop(13,"storage-error");
        check(!policy.accepting() && !policy.canPersist(13));
        policy.start(14);
        check(policy.status().endedAtMs==0 && policy.status().admitted==0 && policy.accept(14,"tag","pkg","id")==14);
        System.out.println("PASS: default off, concurrent budget, generation fence, explicit stop, field bounds, storage fail-closed, fresh session");
    }
}
