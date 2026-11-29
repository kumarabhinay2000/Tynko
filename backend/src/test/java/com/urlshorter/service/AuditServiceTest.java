package com.urlshorter.service;

import com.urlshorter.dto.PagedAuditResponse;
import com.urlshorter.model.AppUser;
import com.urlshorter.model.AuditLog;
import com.urlshorter.repository.AuditLogRepository;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuditServiceTest {

    @Test
    void recordsTruncatedAuditEventsIncrementsCounterAndListsForUser() {
        AuditLogRepository repository = mock(AuditLogRepository.class);
        SimpleMeterRegistry meterRegistry = new SimpleMeterRegistry();
        AuditService service = new AuditService(repository, meterRegistry);

        String longDetails = "x".repeat(600);
        service.record("URL_CREATE", "SUCCESS", 7L, "alice", "SHORT_URL", "abc123", "10.1.2.3", longDetails);

        ArgumentCaptor<AuditLog> captor = ArgumentCaptor.forClass(AuditLog.class);
        verify(repository).save(captor.capture());
        AuditLog saved = captor.getValue();
        assertThat(saved.getEventType()).isEqualTo("URL_CREATE");
        assertThat(saved.getActorId()).isEqualTo(7L);
        assertThat(saved.getIpAddress()).isEqualTo("10.1.2.3");
        assertThat(saved.getDetails()).hasSize(500);
        assertThat(meterRegistry.counter("urlshorter.audit.events", "event", "URL_CREATE", "outcome", "SUCCESS")
                .count()).isEqualTo(1.0);

        AppUser alice = new AppUser("alice", "alice@example.com", "hashed", "USER");
        ReflectionTestUtils.setField(alice, "id", 7L);
        when(repository.findAllByActorIdOrderByCreatedAtDescIdDesc(7L, PageRequest.of(0, 50)))
                .thenReturn(new PageImpl<>(List.of(saved)));
        when(repository.findDistinctEventTypesByActorId(7L))
                .thenReturn(List.of("URL_CREATE"));

        PagedAuditResponse page = service.getRecentForUser(alice, -1, 500);
        assertThat(page.content()).hasSize(1);
        assertThat(page.content().get(0).eventType()).isEqualTo("URL_CREATE");
        assertThat(page.availableEventTypes()).containsExactly("URL_CREATE");
    }

    @Test
    void swallowsPersistenceExceptionsSoBusinessFlowDoesNotBreak() {
        AuditLogRepository repository = mock(AuditLogRepository.class);
        when(repository.save(any(AuditLog.class))).thenThrow(new RuntimeException("DB unavailable"));
        AuditService service = new AuditService(repository, new SimpleMeterRegistry());

        assertThatCode(() -> service.record("AUTH_LOGIN", "FAILURE", null, "carol",
                "USER", "carol", "127.0.0.1", "Invalid credentials"))
                .doesNotThrowAnyException();
    }
}
