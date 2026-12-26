package com.tomato.live.dispatch;

import com.tomato.live.order.*;
import com.tomato.live.user.User;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.*;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

public interface DispatchRepository extends Repository<Order, Long> {
    /** Row lock: parallel accepts by the same rider wait here, one at a time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> lockRider(@Param("id") Long id);

    @Query("select count(o) from Order o where o.riderId = :rider and o.status in :active")
    long countActive(@Param("rider") Long rider, @Param("active") List<OrderStatus> active);

    @Query("select o.id from Order o where o.status = :ready and o.riderId is null order by o.updatedAt")
    List<Long> unassigned(@Param("ready") OrderStatus ready);

    /** Atomic claim: succeeds for only one rider per order. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Order o set o.riderId = :rider, o.version = o.version + 1, o.updatedAt = :now "
            + "where o.id = :id and o.riderId is null and o.status = :ready")
    int claim(@Param("id") Long id, @Param("rider") Long rider, @Param("now") Instant now,
              @Param("ready") OrderStatus ready);

    @Query("select new com.tomato.live.dispatch.Load(o.riderId, o.restaurantId, o.status, o.dropLat, o.dropLng) "
            + "from Order o where o.riderId is not null and o.status in :active")
    List<Load> loads(@Param("active") List<OrderStatus> active);
}
