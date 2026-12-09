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
 * </pre>
 */
@Configuration(proxyBeanMethods = false)
public class AmqpConfig {

	public static final String EXCHANGE = "audit";
	public static final String REQUEST_QUEUE = "audit.request";
	public static final String RESULT_QUEUE = "audit.result";

	@Bean
	DirectExchange auditExchange() {
		return ExchangeBuilder.directExchange(EXCHANGE).durable(true).build();
	}

	@Bean
	Queue auditRequestQueue() {
		return QueueBuilder.durable(REQUEST_QUEUE).build();
	}

	@Bean
	Queue auditResultQueue() {
		return QueueBuilder.durable(RESULT_QUEUE).build();
	}

	@Bean
	Binding auditRequestBinding(Queue auditRequestQueue, DirectExchange auditExchange) {
		return BindingBuilder.bind(auditRequestQueue).to(auditExchange).with(REQUEST_QUEUE);
	}

	@Bean
	Binding auditResultBinding(Queue auditResultQueue, DirectExchange auditExchange) {
		return BindingBuilder.bind(auditResultQueue).to(auditExchange).with(RESULT_QUEUE);
	}

	/** 메시지 본문은 JSON이다. 형식은 packages/schema를 따른다 */
	@Bean
	MessageConverter amqpMessageConverter(JsonMapper jsonMapper) {
		return new JacksonJsonMessageConverter(jsonMapper);
	}

}
