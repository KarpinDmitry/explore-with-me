package ru.practicum.analyzer.kafka;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.analyzer.model.EventSimilarity;
import ru.practicum.analyzer.model.EventSimilarityId;
import ru.practicum.analyzer.repository.EventSimilarityRepository;
import ru.practicum.ewm.stats.avro.EventSimilarityAvro;

import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class EventSimilarityConsumer {

    private final EventSimilarityRepository similarityRepository;

    @Transactional
    @KafkaListener(topics = "stats.events-similarity.v1",
            groupId = "${spring.kafka.consumer.group-id}-similarities",
            containerFactory = "similarityListenerFactory")
    public void consume(ConsumerRecord<Long, EventSimilarityAvro> record) {
        EventSimilarityAvro avro = record.value();
        long eA = Math.min(avro.getEventA(), avro.getEventB());
        long eB = Math.max(avro.getEventA(), avro.getEventB());

        Optional<EventSimilarity> existing = similarityRepository.findById(new EventSimilarityId(eA, eB));

        EventSimilarity es = existing.orElseGet(EventSimilarity::new);
        es.setEventA(eA);
        es.setEventB(eB);
        es.setScore(avro.getScore());
        es.setTimestamp(avro.getTimestamp().toEpochMilli());
        similarityRepository.save(es);
    }
}
