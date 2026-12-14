package com.project.userauthservice.service;

import com.project.userauthservice.events.UserRegistered;
import com.project.userauthservice.model.User;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserEventPublisher {
    private static final Logger log = LoggerFactory.getLogger(UserEventPublisher.class);
    private final KafkaTemplate<String, UserRegistered> kafkaTemplate;

    public void userRegistered(User user) {
        UserRegistered event = new UserRegistered(
                UUID.randomUUID().toString(), Instant.now(), user.getId(), user.getEmail());

        // The key is the user id: all events of one user go to one partition, in order.
        kafkaTemplate.send("user.registered", String.valueOf(user.getId()), event)
                .whenComplete((result, error) -> {
                    if (error != null) {
                        log.warn("Could not send user.registered for user {}", user.getId(), error);
                        return;
                    }

                    log.info("Sent user.registered for user {} to partition {} at offset {}",
                            user.getId(),
                            result.getRecordMetadata().partition(),
                            result.getRecordMetadata().offset());
                });
    }
}