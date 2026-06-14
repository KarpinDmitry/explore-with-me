package ru.practicum.aggregator.kafka;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import ru.practicum.aggregator.service.SimilarityCalculator;
import ru.practicum.ewm.stats.avro.EventSimilarityAvro;
import ru.practicum.ewm.stats.avro.UserActionAvro;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserActionConsumer {

    private final SimilarityCalculator calculator;
    private final EventSimilarityProducer producer;

    @KafkaListener(topics = "stats.user-actions.v1", groupId = "${spring.kafka.consumer.group-id}")
    public void consume(ConsumerRecord<Long, UserActionAvro> record) {
        UserActionAvro action = record.value();
        log.debug("Aggregator received action: userId={}, eventId={}",
                action.getUserId(), action.getEventId());

        List<EventSimilarityAvro> similarities = calculator.update(action);
        for (EventSimilarityAvro similarity : similarities) {
            producer.send(similarity);
        }
    }
}
