package com.glaps12.ecommerce.service;

import com.glaps12.ecommerce.dao.UserRepository;
import com.glaps12.ecommerce.entity.User;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthTokenServiceTests {

    @Test
    void issuedTokensAreRandomAndOnlyTheirHashIsStored() {
        UserRepository repository = mock(UserRepository.class);
        AuthTokenService service = new AuthTokenService(repository, Duration.ofHours(1));
        User user = new User();

        AuthTokenService.IssuedToken first = service.issueToken(user);
        String firstHash = user.getAuthTokenHash();
        AuthTokenService.IssuedToken second = service.issueToken(user);

        assertThat(first.value()).isNotBlank().isNotEqualTo(second.value());
        assertThat(firstHash).hasSize(64).isNotEqualTo(first.value());
        assertThat(first.expiresAt()).isAfter(Instant.now());
        verify(repository, times(2)).save(user);
    }

    @Test
    void blankTokensAreRejectedWithoutDatabaseLookup() {
        UserRepository repository = mock(UserRepository.class);
        AuthTokenService service = new AuthTokenService(repository, Duration.ofHours(1));

        assertThat(service.authenticate(" ")).isEmpty();
        verify(repository, never()).findByAuthTokenHashAndAuthTokenExpiresAtAfter(any(), any());
    }

    @Test
    void validTokenLookupUsesAHash() {
        UserRepository repository = mock(UserRepository.class);
        AuthTokenService service = new AuthTokenService(repository, Duration.ofHours(1));
        User user = new User();
        when(repository.findByAuthTokenHashAndAuthTokenExpiresAtAfter(any(), any()))
                .thenReturn(Optional.of(user));

        assertThat(service.authenticate("raw-secret-token")).contains(user);
        verify(repository).findByAuthTokenHashAndAuthTokenExpiresAtAfter(
                org.mockito.ArgumentMatchers.argThat(hash ->
                        hash.length() == 64 && !hash.equals("raw-secret-token")),
                any());
    }
}
