package ru.practicum.analyzer.kafka;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.analyzer.model.UserInteraction;
import ru.practicum.analyzer.model.UserInteractionId;
import ru.practicum.analyzer.repository.UserInteractionRepository;
import ru.practicum.ewm.stats.avro.ActionTypeAvro;
import ru.practicum.ewm.stats.avro.UserActionAvro;

import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class UserActionConsumer {

    private static final double WEIGHT_VIEW = 0.4;
    private static final double WEIGHT_REGISTER = 0.8;
    private static final double WEIGHT_LIKE = 1.0;

    private final UserInteractionRepository interactionRepository;

    @Transactional
    @KafkaListener(topics = "stats.user-actions.v1",
            groupId = "${spring.kafka.consumer.group-id}-user-actions",
            containerFactory = "userActionListenerFactory")
    public void consume(ConsumerRecord<Long, UserActionAvro> record) {
        UserActionAvro action = record.value();
        double newWeight = actionWeight(action.getActionType());

        Optional<UserInteraction> existing = interactionRepository
                .findByUserIdAndEventId(action.getUserId(), action.getEventId());

        if (existing.isPresent()) {
            UserInteraction ui = existing.get();
            if (newWeight > ui.getWeight()) {
                ui.setWeight(newWeight);
                ui.setLastActionTime(action.getTimestamp().toEpochMilli());
                interactionRepository.save(ui);
            }
        } else {
            UserInteraction ui = new UserInteraction();
            ui.setUserId(action.getUserId());
            ui.setEventId(action.getEventId());
            ui.setWeight(newWeight);
            ui.setLastActionTime(action.getTimestamp().toEpochMilli());
            interactionRepository.save(ui);
        }
    }

    private double actionWeight(ActionTypeAvro type) {
        return switch (type) {
            case LIKE -> WEIGHT_LIKE;
            case REGISTER -> WEIGHT_REGISTER;
            default -> WEIGHT_VIEW;
        };
    }
}
