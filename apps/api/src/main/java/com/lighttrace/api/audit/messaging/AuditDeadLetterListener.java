package com.lighttrace.api.audit.messaging;

import com.lighttrace.api.audit.service.AuditResult;
import com.lighttrace.api.audit.service.AuditService;
import com.lighttrace.api.common.config.AmqpConfig;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageListener;
import org.springframework.amqp.rabbit.annotation.RabbitListenerConfigurer;
import org.springframework.amqp.rabbit.config.SimpleRabbitListenerEndpoint;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistrar;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * audit.dlq를 받아, 처리하지 못한 메시지의 측정을 FAILED로 바꾼다. 측정 실패 자체는 worker가 재시도한 뒤 FAILED 결과로
 * 돌려주므로, 여기 오는 것은 형식이 잘못됐거나 worker·api가 처리 도중 계속 죽은 메시지다.
 *
 * <p>
 * DLQ 메시지는 형식을 믿을 수 없으므로 스키마로 검증하지 않고 jobId만 꺼낸다. 어떤 경우에도 예외를 밖으로 던지지 않고
 * ack해서 DLQ에서 다시 반복되지 않게 한다. 버리는 메시지는 본문 일부를 로그에 남긴다.
 *
 * <p>
 * {@code @RabbitListener}는 메서드를 부르기 전에 본문을 메시지 변환기(Jackson)로 바꾸려 해서, JSON이 아니거나 타입 헤더가
 * 붙은 메시지는 여기까지 오지 못하고 버려진다. 그래서 변환기를 거치지 않는 {@link MessageListener}로 등록한다.
 */
@Component
class AuditDeadLetterListener implements MessageListener, RabbitListenerConfigurer {

	private static final Logger log = LoggerFactory.getLogger(AuditDeadLetterListener.class);

	/** 브로커가 dead-letter할 때 붙이는 헤더: 처음 거부된 큐와 이유(rejected, delivery_limit 등) */
	static final String FIRST_DEATH_QUEUE = "x-first-death-queue";

	static final String FIRST_DEATH_REASON = "x-first-death-reason";

	static final String MEASUREMENT_ABORTED = "MEASUREMENT_ABORTED";

	static final String RESULT_REJECTED = "RESULT_REJECTED";

	private static final int LOGGED_BODY_LENGTH = 500;

	private final AuditService auditService;

	private final JsonMapper jsonMapper;

	AuditDeadLetterListener(AuditService auditService, JsonMapper jsonMapper) {
		this.auditService = auditService;
		this.jsonMapper = jsonMapper;
	}

	@Override
	public void configureRabbitListeners(RabbitListenerEndpointRegistrar registrar) {
		SimpleRabbitListenerEndpoint endpoint = new SimpleRabbitListenerEndpoint();
		endpoint.setId("auditDeadLetterListener");
		endpoint.setQueueNames(AmqpConfig.DEAD_LETTER_QUEUE);
		endpoint.setMessageListener(this);
		registrar.registerEndpoint(endpoint);
	}

	@Override
	public void onMessage(Message message) {
		String queue = message.getMessageProperties().getHeader(FIRST_DEATH_QUEUE);
		String reason = message.getMessageProperties().getHeader(FIRST_DEATH_REASON);
		String body = new String(message.getBody(), StandardCharsets.UTF_8);
		try {
			String jobId = jobId(body);
			AuditResult.Failed failed = jobId == null ? null : failure(queue, jobId);
			if (failed == null) {
				log.warn("audit.dlq 메시지를 버립니다 (queue={}, reason={}): {}", queue, reason, abbreviate(body));
				return;
			}
			log.warn("{}에서 처리하지 못한 메시지의 측정을 FAILED로 바꿉니다 (reason={}): {}", queue, reason, jobId);
			auditService.applyResult(failed);
		}
		catch (RuntimeException e) {
			log.error("audit.dlq 메시지 처리에 실패해 버립니다 (queue={}, reason={}): {}", queue, reason,
					abbreviate(body), e);
		}
	}

	private String jobId(String body) {
		JsonNode jobId;
		try {
			jobId = jsonMapper.readTree(body).path("jobId");
		}
		catch (RuntimeException e) {
			return null;
		}
		return jobId.isString() ? jobId.asString() : null;
	}

	private static AuditResult.Failed failure(String queue, String jobId) {
		if (AmqpConfig.REQUEST_QUEUE.equals(queue)) {
			return new AuditResult.Failed(jobId, MEASUREMENT_ABORTED, "측정 작업을 처리하지 못했습니다. 다시 요청해 주세요",
					Instant.now());
		}
		if (AmqpConfig.RESULT_QUEUE.equals(queue)) {
			return new AuditResult.Failed(jobId, RESULT_REJECTED, "측정 결과를 처리하지 못했습니다. 다시 요청해 주세요",
					Instant.now());
		}
		return null;
	}

	private static String abbreviate(String body) {
		return body.length() <= LOGGED_BODY_LENGTH ? body : body.substring(0, LOGGED_BODY_LENGTH) + "...";
	}

}
