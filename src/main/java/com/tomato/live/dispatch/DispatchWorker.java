package com.tomato.live.dispatch;

import com.tomato.live.order.*;
import jakarta.annotation.*;
import java.time.Instant;
import java.util.Set;
import java.util.concurrent.*;
import org.slf4j.*;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Consumes a queue of order ids on its own thread, never inside an HTTP request. */
@Component
class DispatchWorker {
    private static final Logger log = LoggerFactory.getLogger(DispatchWorker.class);
    private final BlockingQueue<Long> queue = new LinkedBlockingQueue<>();
    private final Set<Long> queued = ConcurrentHashMap.newKeySet();
    private final DispatchService service;
    private final DispatchRepository repo;
    private final OfferRepository offers;
    private final Thread thread = new Thread(this::run, "dispatch-worker");

    DispatchWorker(DispatchService service, DispatchRepository repo, OfferRepository offers) {
        this.service = service;
        this.repo = repo;
        this.offers = offers;
    }

    @PostConstruct
    void start() {
        thread.setDaemon(true);
        thread.start();
    }

    @PreDestroy
    void stop() { thread.interrupt(); }

    @EventListener
    void on(OrderStatusChanged event) {
        if (event.status() == OrderStatus.READY) enqueue(event.orderId());
    }

    /** Expires timed-out offers and re-queues waiting orders. The database makes this restart-safe. */
    @Scheduled(fixedDelay = 1000)
    void sweep() {
        offers.expire(Instant.now(), Offer.Status.PENDING, Offer.Status.EXPIRED);
        repo.unassigned(OrderStatus.READY).forEach(this::enqueue);
    }

    private void enqueue(Long id) {
        if (queued.add(id)) queue.add(id);
    }

    private void run() {
        while (!Thread.currentThread().isInterrupted()) {
            try {
                Long id = queue.take();
                queued.remove(id);
                service.offer(id);
            } catch (InterruptedException e) {
                return;
            } catch (Exception e) {
                log.error("Dispatch failed", e);
            }
        }
    }
}
