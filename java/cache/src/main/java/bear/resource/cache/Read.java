package bear.resource.cache;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * One of several reads, which runs once: on a thread of the executor, or on that of the caller when it gets there first.
 *
 * <p>So the caller waits only for what a thread has begun, and never for a thread: not when the executor is full, nor
 * when all its threads wait for reads inside theirs.
 */
final class Read implements Runnable {
    private final Runnable read;
    private final AtomicBoolean begun = new AtomicBoolean();
    private final CompletableFuture<Void> end = new CompletableFuture<>();

    private Read(Runnable read) {
        this.read = read;
    }

    /** Ends when all have, or throws what the first of them that fails has thrown. */
    static void all(List<Runnable> reads, Executor executor) {
        var all = reads.stream().map(Read::new).toList();
        for (var read : all) {
            try {
                executor.execute(read);
            } catch (RejectedExecutionException e) {
                // The caller runs it
            }
        }

        all.forEach(Read::run);
        try {
            all.forEach(read -> read.end.join());
        } catch (CompletionException e) {
            if (e.getCause() instanceof RuntimeException cause) {
                throw cause;
            }

            if (e.getCause() instanceof Error error) {
                throw error;
            }

            throw e;
        }
    }

    @Override
    public void run() {
        if (!begun.compareAndSet(false, true)) {
            return;
        }

        try {
            read.run();
            end.complete(null);
        } catch (Throwable e) {
            end.completeExceptionally(e);
        }
    }
}
