package com.lighttrace.api.audit.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

import com.lighttrace.api.audit.service.AuditResult;
import com.lighttrace.api.audit.service.AuditService;
import com.lighttrace.api.common.config.AmqpConfig;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import tools.jackson.databind.json.JsonMapper;

class AuditDeadLetterListenerTests {

	private static final String JOB_ID = "01JF3K8Z5Q9X7V2M4N6P8R0T1W";

	private final AuditService auditService = mock();

	private final AuditDeadLetterListener listener = new AuditDeadLetterListener(auditService,
			JsonMapper.builder().build());

	private static Message deadLetter(String queue, String body) {
		MessageBuilder builder = MessageBuilder.withBody(body.getBytes(StandardCharsets.UTF_8));
		if (queue != null) {
			builder.setHeader(AuditDeadLetterListener.FIRST_DEATH_QUEUE, queue)
				.setHeader(AuditDeadLetterListener.FIRST_DEATH_REASON, "rejected");
		}
		return builder.build();
	}

	private AuditResult.Failed appliedFailure() {
		ArgumentCaptor<AuditResult> result = ArgumentCaptor.forClass(AuditResult.class);
		then(auditService).should().applyResult(result.capture());
		return (AuditResult.Failed) result.getValue();
	}

	@Test
	void deadLetteredRequestFailsAuditAsMeasurementAborted() {
		listener.onMessage(deadLetter(AmqpConfig.REQUEST_QUEUE, "{\"version\":1,\"jobId\":\"" + JOB_ID + "\"}"));

		AuditResult.Failed failed = appliedFailure();
		assertThat(failed.jobId()).isEqualTo(JOB_ID);
		assertThat(failed.errorCode()).isEqualTo(AuditDeadLetterListener.MEASUREMENT_ABORTED);
	}

	@Test
	void deadLetteredResultFailsAuditAsResultRejected() {
		listener.onMessage(deadLetter(AmqpConfig.RESULT_QUEUE, "{\"version\":2,\"jobId\":\"" + JOB_ID + "\"}"));

		assertThat(appliedFailure().errorCode()).isEqualTo(AuditDeadLetterListener.RESULT_REJECTED);
	}

	@Test
	void messagesWithoutJobIdOrKnownOriginAreDropped() {
		listener.onMessage(deadLetter(AmqpConfig.RESULT_QUEUE, "not json"));
		listener.onMessage(deadLetter(AmqpConfig.REQUEST_QUEUE, "{\"jobId\":42}"));
		listener.onMessage(deadLetter(null, "{\"jobId\":\"" + JOB_ID + "\"}"));

		then(auditService).should(never()).applyResult(any());
	}

	@Test
	void serviceFailureIsNotRethrown() {
		willThrow(new IllegalStateException("db down")).given(auditService).applyResult(any());

		assertThatNoException()
			.isThrownBy(() -> listener.onMessage(deadLetter(AmqpConfig.REQUEST_QUEUE, "{\"jobId\":\"" + JOB_ID + "\"}")));
	}

}
