package dev.dhanalakshmi.paymentgateway.connector.iso8583;

import org.jpos.iso.ISOException;
import org.jpos.iso.ISOMsg;
import org.jpos.iso.ISOPackager;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Borrow/release pool of {@link SynchronousIso8583Channel} sessions, same shape as an
 * ordinary resource pool (JDBC-style take/put) rather than routing by STAN — a channel is
 * held exclusively for the duration of one call, so no cross-channel correlation map is
 * needed. Backpressure is free: borrow() blocks when every session is checked out.
 */
public class Iso8583ChannelPool implements AutoCloseable {

    private static final int HEARTBEAT_STAN_MIN = 900_000;
    private static final int HEARTBEAT_STAN_MAX = 999_999;

    private final BlockingQueue<SynchronousIso8583Channel> available;
    private final List<SynchronousIso8583Channel> allChannels;
    private final ISOPackager packager;
    private final AtomicInteger heartbeatStanCounter = new AtomicInteger(HEARTBEAT_STAN_MIN);
    private ScheduledExecutorService heartbeatExecutor;
    private ScheduledFuture<?> heartbeatTask;

    public Iso8583ChannelPool(String host, int port, int poolSize, ISOPackager packager) {
        this.packager = packager;
        this.allChannels = new ArrayList<>(poolSize);
        for (int i = 0; i < poolSize; i++) {
            allChannels.add(new SynchronousIso8583Channel(host, port, packager));
        }
        this.available = new LinkedBlockingQueue<>(allChannels);
    }

    public SynchronousIso8583Channel borrow() throws InterruptedException {
        return available.take();
    }

    public void release(SynchronousIso8583Channel channel) {
        available.offer(channel);
    }

    public List<SynchronousIso8583Channel> allChannels() {
        return allChannels;
    }

    public void startHeartbeat(Duration interval) {
        if (interval.isZero() || interval.isNegative()) {
            return;
        }
        heartbeatExecutor = Executors.newSingleThreadScheduledExecutor(runnable -> {
            Thread thread = new Thread(runnable, "iso8583-heartbeat");
            thread.setDaemon(true);
            return thread;
        });
        heartbeatTask = heartbeatExecutor.scheduleAtFixedRate(
                this::runHeartbeatSweep, interval.toMillis(), interval.toMillis(), TimeUnit.MILLISECONDS);
    }

    private void runHeartbeatSweep() {
        for (SynchronousIso8583Channel channel : allChannels) {
            try {
                ISOMsg heartbeatRequest = new ISOMsg();
                heartbeatRequest.setPackager(packager);
                heartbeatRequest.setMTI("0800");
                int stan = heartbeatStanCounter.getAndUpdate(
                        current -> current >= HEARTBEAT_STAN_MAX ? HEARTBEAT_STAN_MIN : current + 1);
                heartbeatRequest.set(11, String.format("%06d", stan));
                channel.heartbeat(heartbeatRequest);
            } catch (ISOException ignored) {
            }
        }
    }

    @Override
    public void close() {
        if (heartbeatTask != null) {
            heartbeatTask.cancel(true);
        }
        if (heartbeatExecutor != null) {
            heartbeatExecutor.shutdownNow();
        }
        for (SynchronousIso8583Channel channel : allChannels) {
            channel.close();
        }
    }
}
