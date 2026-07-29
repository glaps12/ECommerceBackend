package com.glaps12.ecommerce.dao;

import com.glaps12.ecommerce.entity.Address;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

import java.util.List;

@RepositoryRestResource(exported = false)
public interface AddressRepository extends JpaRepository<Address, Long> {
    List<Address> findByUserIdOrderByDateCreatedDesc(Long userId);
    java.util.Optional<Address> findByIdAndUserId(Long id, Long userId);
}
