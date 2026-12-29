package com.despacha.infrastructure.config;

import com.despacha.application.port.in.ConfirmOrder;
import com.despacha.application.port.in.PublishPendingEvents;
import com.despacha.application.port.out.EventPublisher;
import com.despacha.application.port.out.OutboxRepository;
import com.despacha.application.service.PublishPendingEventsService;
import com.despacha.infrastructure.in.messaging.ApiResultsListener;
import com.despacha.infrastructure.in.scheduler.OutboxScheduler;
import com.despacha.infrastructure.out.messaging.SqsEventPublisher;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import tools.jackson.databind.json.JsonMapper;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.http.urlconnection.UrlConnectionHttpClient;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;

/**
 * Mensajería local. Sin DESPACHA_EVENTS_ENDPOINT no se publica ni se consume, y los eventos esperan
 * en el outbox.
 */
@Configuration
@ConditionalOnProperty("despacha.events.endpoint")
@EnableScheduling
class MessagingConfig {

    @Bean
    SqsClient sqsClient(org.springframework.core.env.Environment env) {
        // ElasticMQ no valida las credenciales, pero el SDK exige unas.
        return SqsClient.builder()
                .endpointOverride(URI.create(env.getRequiredProperty("despacha.events.endpoint")))
                .region(Region.US_EAST_1)
                .credentialsProvider(
                        StaticCredentialsProvider.create(AwsBasicCredentials.create("local", "local")))
                .httpClient(UrlConnectionHttpClient.create())
                .overrideConfiguration(c -> c.apiCallTimeout(Duration.ofSeconds(5)))
                .build();
    }

    @Bean
    EventPublisher eventPublisher(SqsClient sqs) {
        return new SqsEventPublisher(sqs);
    }

    @Bean
    PublishPendingEvents publishPendingEvents(OutboxRepository outbox, EventPublisher publisher) {
        return new PublishPendingEventsService(outbox, publisher, Clock.systemUTC());
    }

    @Bean
    ApiResultsListener apiResultsListener(SqsClient sqs, ConfirmOrder confirmOrder, JsonMapper json) {
        return new ApiResultsListener(sqs, confirmOrder, json);
    }

    @Bean
    OutboxScheduler outboxScheduler(PublishPendingEvents publishPendingEvents) {
        return new OutboxScheduler(publishPendingEvents);
    }
}
