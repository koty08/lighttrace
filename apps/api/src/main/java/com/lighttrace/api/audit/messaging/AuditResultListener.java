package com.lighttrace.api.audit.messaging;

import com.lighttrace.api.audit.service.AuditService;
import com.lighttrace.api.common.config.AmqpConfig;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * audit.result를 받아 저장한다. 처리 중 예외가 나면 메시지는 다시 큐에 넣지 않는다
 * (spring.rabbitmq.listener.simple.default-requeue-rejected=false).
 */
@Component
class AuditResultListener {

	private final AuditService auditService;

	AuditResultListener(AuditService auditService) {
		this.auditService = auditService;
	}

	@RabbitListener(queues = AmqpConfig.RESULT_QUEUE)
	void onResult(AuditResultMessage message) {
		auditService.applyResult(message.toAuditResult());
	}

}
