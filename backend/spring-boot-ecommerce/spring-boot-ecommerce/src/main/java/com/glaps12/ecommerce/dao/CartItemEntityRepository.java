package com.glaps12.ecommerce.dao;

import com.glaps12.ecommerce.entity.CartItemEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

@RepositoryRestResource(exported = false)
public interface CartItemEntityRepository extends JpaRepository<CartItemEntity, Long> {
}
