package com.lighttrace.api.audit.messaging;

import com.lighttrace.api.audit.service.AuditRequestedEvent;
import com.lighttrace.api.common.config.AmqpConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 측정 요청이 커밋된 뒤 audit.request로 발행한다. 커밋 후에 발행하므로 결과가 DB 행보다 먼저 도착하지 않는다.
 * 발행에 실패하면 측정은 PENDING으로 남는다 (재발행은 3단계에서 다룬다).
 */
@Component
class AuditRequestPublisher {

	private static final Logger log = LoggerFactory.getLogger(AuditRequestPublisher.class);

	private final RabbitTemplate rabbitTemplate;

	AuditRequestPublisher(RabbitTemplate rabbitTemplate) {
		this.rabbitTemplate = rabbitTemplate;
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void publish(AuditRequestedEvent event) {
		AuditRequestMessage message = AuditRequestMessage.of(event.jobId(), event.url(), event.categories(),
				event.requestedAt());
		try {
			rabbitTemplate.convertAndSend(AmqpConfig.EXCHANGE, AmqpConfig.REQUEST_QUEUE, message);
		}
		catch (AmqpException e) {
			log.error("audit.request 발행에 실패했습니다. 측정이 PENDING으로 남습니다: {}", event.jobId(), e);
		}
	}

}
