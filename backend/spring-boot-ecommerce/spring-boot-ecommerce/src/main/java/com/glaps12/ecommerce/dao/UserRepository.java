package com.glaps12.ecommerce.dao;

import com.glaps12.ecommerce.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.rest.core.annotation.RepositoryRestResource;

import java.time.Instant;
import java.util.Optional;

@RepositoryRestResource(exported = false)
public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);
    Optional<User> findByAuthTokenHashAndAuthTokenExpiresAtAfter(String authTokenHash, Instant now);
    boolean existsByEmail(String email);
}
