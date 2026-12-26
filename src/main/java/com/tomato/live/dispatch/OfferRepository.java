package com.tomato.live.dispatch;

import com.tomato.live.dispatch.Offer.Status;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

public interface OfferRepository extends JpaRepository<Offer, Long> {
    List<Offer> findByRiderIdAndStatusAndExpiresAtAfter(Long riderId, Status status, Instant now);
    long countByRiderIdAndStatusAndExpiresAtAfter(Long riderId, Status status, Instant now);
    boolean existsByOrderIdAndStatus(Long orderId, Status status);
    /** Riders who were offered this order recently. */
    boolean existsByOrderIdAndRiderIdAndExpiresAtAfter(Long orderId, Long riderId, Instant since);

    /** Returns 1 only if the offer is this rider's, still pending and not timed out. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update Offer o set o.status = :accepted where o.id = :id and o.riderId = :rider "
            + "and o.status = :pending and o.expiresAt > :now")
    int accept(@Param("id") Long id, @Param("rider") Long rider, @Param("now") Instant now,
               @Param("pending") Status pending, @Param("accepted") Status accepted);

    @Transactional
    @Modifying
    @Query("update Offer o set o.status = :expired where o.status = :pending and o.expiresAt <= :now")
    int expire(@Param("now") Instant now, @Param("pending") Status pending, @Param("expired") Status expired);

    List<Offer> findByStatusAndExpiresAtAfter(Status status, Instant now);
    List<Offer> findByOrderIdAndExpiresAtAfter(Long orderId, Instant since);
}
