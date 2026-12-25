package com.tomato.live.dispatch;

import static org.junit.jupiter.api.Assertions.*;

import com.tomato.live.user.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:race;DB_CLOSE_DELAY=-1")
class DispatchRaceTest {
    @Autowired DispatchService service;
    @Autowired OfferRepository offers;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;

    @Test
    void oneOrderGoesToOnlyOneRider() throws Exception {
        long order = readyOrder();
        List<Callable<Long>> accepts = IntStream.range(0, 10).mapToObj(i -> {
            long rider = rider();
            long offer = offer(order, rider);
            return (Callable<Long>) () -> service.accept(rider, offer);
        }).toList();
        assertEquals(1, successes(accepts));
    }

    @Test
    void riderNeverExceedsCapacity() throws Exception {
        long rider = rider();
        List<Callable<Long>> accepts = IntStream.range(0, 6).mapToObj(i -> {
            long offer = offer(readyOrder(), rider);
            return (Callable<Long>) () -> service.accept(rider, offer);
        }).toList();
        assertEquals(2, successes(accepts));
    }

    private long successes(List<Callable<Long>> tasks) throws Exception {
        var pool = Executors.newFixedThreadPool(tasks.size());
        try {
            return pool.invokeAll(tasks).stream().filter(f -> {
                try {
                    f.get();
                    return true;
                } catch (InterruptedException | ExecutionException e) {
                    return false;
                }
            }).count();
        } finally {
            pool.shutdown();
        }
    }

    private long rider() {
        User u = new User(UUID.randomUUID() + "@t.local", "x", Role.RIDER);
        u.setRiderProfile(2);
        return users.save(u).getId();
    }

    private long offer(long order, long rider) {
        return offers.save(new Offer(order, rider, Instant.now().plusSeconds(30))).getId();
    }

    private long readyOrder() {
        jdbc.update("insert into orders(version, status, paid, customer_id, restaurant_id, total, "
                + "created_at, updated_at) values (0, 'READY', true, 1, 1, 100, "
                + "current_timestamp, current_timestamp)");
        return jdbc.queryForObject("select max(id) from orders", Long.class);
    }
}
