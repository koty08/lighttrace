package com.lighttrace.api.audit.messaging;

import com.lighttrace.api.audit.service.AuditRequestedEvent;
import com.lighttrace.api.audit.service.AuditService;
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
 * 브로커 확인(publisher confirm)까지 받아야 발행에 성공한 것으로 보고, 실패하면 측정을 FAILED로 바꾼다.
 */
@Component
class AuditRequestPublisher {

	private static final Logger log = LoggerFactory.getLogger(AuditRequestPublisher.class);

	static final long CONFIRM_TIMEOUT_MILLIS = 5_000;

	private final RabbitTemplate rabbitTemplate;

	private final AuditService auditService;

	AuditRequestPublisher(RabbitTemplate rabbitTemplate, AuditService auditService) {
		this.rabbitTemplate = rabbitTemplate;
		this.auditService = auditService;
	}

	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	void publish(AuditRequestedEvent event) {
		AuditRequestMessage message = AuditRequestMessage.of(event.jobId(), event.url(), event.categories(),
				event.requestedAt());
		try {
			// 같은 채널에서 발행하고 확인을 기다려야 하므로 invoke로 묶는다
			rabbitTemplate.invoke(ops -> {
				ops.convertAndSend(AmqpConfig.EXCHANGE, AmqpConfig.REQUEST_QUEUE, message);
				ops.waitForConfirmsOrDie(CONFIRM_TIMEOUT_MILLIS);
				return null;
			});
		}
		catch (AmqpException e) {
			log.error("audit.request 발행에 실패해 측정을 FAILED로 바꿉니다: {}", event.jobId(), e);
			auditService.failPublish(event.jobId());
		}
	}

}
