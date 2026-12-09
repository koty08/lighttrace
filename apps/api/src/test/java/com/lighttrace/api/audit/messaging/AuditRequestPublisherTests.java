package com.lighttrace.api.audit.messaging;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

import com.lighttrace.api.audit.service.AuditRequestedEvent;
import com.lighttrace.api.audit.service.AuditService;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpIOException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

class AuditRequestPublisherTests {

	private static final AuditRequestedEvent EVENT = new AuditRequestedEvent("01JF3K8Z5Q9X7V2M4N6P8R0T1W",
			"https://example.com", List.of("accessibility"), Instant.parse("2026-12-08T09:00:00Z"));

	private final RabbitTemplate rabbitTemplate = mock();

	private final AuditService auditService = mock();

	private final AuditRequestPublisher publisher = new AuditRequestPublisher(rabbitTemplate, auditService);

	@Test
	void publishFailureFailsAudit() {
		given(rabbitTemplate.invoke(any())).willThrow(new AmqpIOException(new java.io.IOException("broker down")));

		publisher.publish(EVENT);

		then(auditService).should().failPublish(EVENT.jobId());
	}

	@Test
	void successfulPublishLeavesAuditPending() {
		publisher.publish(EVENT);

		then(rabbitTemplate).should().invoke(any());
		then(auditService).should(never()).failPublish(any());
	}

}
