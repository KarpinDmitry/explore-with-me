package ru.practicum.aggregator.kafka;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;
import ru.practicum.ewm.stats.avro.EventSimilarityAvro;

@Slf4j
@Component
@RequiredArgsConstructor
public class EventSimilarityProducer {

    private static final String TOPIC = "stats.events-similarity.v1";

    private final KafkaTemplate<Long, EventSimilarityAvro> kafkaTemplate;

    public void send(EventSimilarityAvro similarity) {
        log.debug("Sending similarity: eventA={}, eventB={}, score={}",
                similarity.getEventA(), similarity.getEventB(), similarity.getScore());
        kafkaTemplate.send(new ProducerRecord<>(TOPIC, similarity.getEventA(), similarity));
    }
}
