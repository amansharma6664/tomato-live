package com.tomato.live.order;

import com.tomato.live.user.*;
import java.util.List;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

public interface BrowseRepository extends Repository<Order, Long> {
    List<Order> findTop50ByCustomerIdOrderByIdDesc(Long id);
    List<Order> findTop50ByRestaurantIdOrderByIdDesc(Long id);
    List<Order> findTop50ByRiderIdOrderByIdDesc(Long id);
    List<Order> findTop50ByOrderByIdDesc();

    @Query("select u.id from User u where u.role = ?1 order by u.id desc limit 20")
    List<Long> latestIds(Role role);
}
