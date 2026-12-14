package com.mousamart.notificationservice.messaging;

import com.google.gson.Gson;

import com.mousamart.notificationservice.dto.NotificationEvent;

import com.mousamart.notificationservice.service.NotificationService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.amqp.core.Message;

import org.springframework.amqp.rabbit.annotation.RabbitListener;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

@Component
public class NotificationEventListener {

    private static final Logger log =
            LoggerFactory.getLogger(NotificationEventListener.class);

    private final Gson gson = new Gson();

    private final NotificationService notificationService;

    public NotificationEventListener(
            NotificationService notificationService
    ) {
        this.notificationService = notificationService;
    }

    @RabbitListener(
            queues = "notification.events.queue",
            containerFactory = "rabbitListenerContainerFactory"
    )
    public void handleEvent(Message message) {

        String payload = new String(
                message.getBody(),
                StandardCharsets.UTF_8
        );

        NotificationEvent event =
                gson.fromJson(payload, NotificationEvent.class);

        log.info(
                "Received notification event. eventId={}, eventType={}",
                event.eventId(),
                event.eventType()
        );

        notificationService.processEvent(event);

        log.info(
                "Notification event processed successfully. eventId={}",
                event.eventId()
        );
    }
}