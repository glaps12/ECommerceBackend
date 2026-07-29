package com.glaps12.ecommerce.dao;

import com.glaps12.ecommerce.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

import java.util.List;
import java.util.Optional;

@RepositoryRestResource(exported = false)
public interface OrderRepository extends JpaRepository<Order, Long> {
    List<Order> findByUserIdOrderByDateCreatedDesc(Long userId);
    Optional<Order> findByOrderTrackingNumber(String orderTrackingNumber);
}
