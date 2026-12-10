package com.lighttrace.api.common.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/**
 * RabbitMQ 토폴로지. 큐·exchange 선언은 이 클래스에서만 한다 (worker와 docker-compose는 선언하지 않는다).
 *
 * <pre>
 * exchange "audit" (direct)
 *   ├─ routing key "audit.request" → queue "audit.request"  (api 발행, worker 소비)
 *   └─ routing key "audit.result"  → queue "audit.result"   (worker 발행, api 소비)
 * exchange "audit.dlx" (direct)
 *   └─ routing key "audit.request", "audit.result" → queue "audit.dlq"  (api 소비)
 * </pre>
 *
 * 세 큐 모두 quorum queue다. audit.request·audit.result에서 거부된(requeue=false) 메시지와 전달 횟수 제한을 넘긴
 * 메시지는 원래 routing key를 단 채 audit.dlx를 거쳐 audit.dlq로 간다. 큐 종류나 인자를 바꾸면 같은 이름의 기존 큐와
 * 충돌하므로 로컬 큐를 지우고 다시 만들어야 한다.
 */
@Configuration(proxyBeanMethods = false)
public class AmqpConfig {

	public static final String EXCHANGE = "audit";
	public static final String REQUEST_QUEUE = "audit.request";
	public static final String RESULT_QUEUE = "audit.result";

	public static final String DEAD_LETTER_EXCHANGE = "audit.dlx";
	public static final String DEAD_LETTER_QUEUE = "audit.dlq";

	/**
	 * 확인(ack) 없이 되돌아온 전달을 몇 번까지 다시 주는지. 2면 세 번째 전달까지 실패했을 때 audit.dlq로 간다. 측정 실패의
	 * 재시도는 worker가 작업 안에서 하므로, 이 제한은 소비자가 죽거나 발행에 실패해 같은 메시지가 계속 되돌아오는 경우를 끊는
	 * 장치다.
	 */
	public static final int DELIVERY_LIMIT = 2;

	@Bean
	DirectExchange auditExchange() {
		return ExchangeBuilder.directExchange(EXCHANGE).durable(true).build();
	}

	@Bean
	Queue auditRequestQueue() {
		return workQueue(REQUEST_QUEUE);
	}

	@Bean
	Queue auditResultQueue() {
		return workQueue(RESULT_QUEUE);
	}

	@Bean
	Binding auditRequestBinding(Queue auditRequestQueue, DirectExchange auditExchange) {
		return BindingBuilder.bind(auditRequestQueue).to(auditExchange).with(REQUEST_QUEUE);
	}

	@Bean
	Binding auditResultBinding(Queue auditResultQueue, DirectExchange auditExchange) {
		return BindingBuilder.bind(auditResultQueue).to(auditExchange).with(RESULT_QUEUE);
	}

	@Bean
	DirectExchange auditDeadLetterExchange() {
		return ExchangeBuilder.directExchange(DEAD_LETTER_EXCHANGE).durable(true).build();
	}

	@Bean
	Queue auditDeadLetterQueue() {
		return QueueBuilder.durable(DEAD_LETTER_QUEUE).quorum().build();
	}

	@Bean
	Binding auditRequestDeadLetterBinding(Queue auditDeadLetterQueue, DirectExchange auditDeadLetterExchange) {
		return BindingBuilder.bind(auditDeadLetterQueue).to(auditDeadLetterExchange).with(REQUEST_QUEUE);
	}

	@Bean
	Binding auditResultDeadLetterBinding(Queue auditDeadLetterQueue, DirectExchange auditDeadLetterExchange) {
		return BindingBuilder.bind(auditDeadLetterQueue).to(auditDeadLetterExchange).with(RESULT_QUEUE);
	}

	private static Queue workQueue(String name) {
		return QueueBuilder.durable(name)
			.quorum()
			.deliveryLimit(DELIVERY_LIMIT)
			.deadLetterExchange(DEAD_LETTER_EXCHANGE)
			.build();
	}

	/** 메시지 본문은 JSON이다. 형식은 packages/schema를 따른다 */
	@Bean
	MessageConverter amqpMessageConverter(JsonMapper jsonMapper) {
		return new JacksonJsonMessageConverter(jsonMapper);
	}

}
