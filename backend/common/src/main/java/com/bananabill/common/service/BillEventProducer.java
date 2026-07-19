package com.bananabill.common.service;

import com.bananabill.common.config.RabbitMQConfig;
import com.bananabill.common.event.BillCreationEvent;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class BillEventProducer {
    private static final Logger log = LoggerFactory.getLogger(BillEventProducer.class);

    private final RabbitTemplate rabbitTemplate;

    public void publishBillCreation(BillCreationEvent event) {
        log.info("Publishing bill creation event for farmer: {}", event.getRequest().getFarmerId());
        rabbitTemplate.convertAndSend(RabbitMQConfig.EXCHANGE_BILL, RabbitMQConfig.ROUTING_KEY_BILL_CREATE, event);
    }
}
