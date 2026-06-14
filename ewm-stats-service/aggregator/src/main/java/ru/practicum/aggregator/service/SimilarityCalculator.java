package ru.practicum.aggregator.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ru.practicum.ewm.stats.avro.ActionTypeAvro;
import ru.practicum.ewm.stats.avro.EventSimilarityAvro;
import ru.practicum.ewm.stats.avro.UserActionAvro;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Component
public class SimilarityCalculator {

    private static final double WEIGHT_VIEW = 0.4;
    private static final double WEIGHT_REGISTER = 0.8;
    private static final double WEIGHT_LIKE = 1.0;

    private final Map<Long, Map<Long, Double>> eventUserWeights = new HashMap<>();
    private final Map<Long, Double> eventWeightSums = new HashMap<>();
    private final Map<Long, Map<Long, Double>> minWeightSums = new HashMap<>();
    private final Map<Long, Set<Long>> userEvents = new HashMap<>();

    public List<EventSimilarityAvro> update(UserActionAvro action) {
        long userId = action.getUserId();
        long eventId = action.getEventId();
        double newWeight = actionWeight(action.getActionType());

        double oldWeight = eventUserWeights
                .computeIfAbsent(eventId, k -> new HashMap<>())
                .getOrDefault(userId, 0.0);

        if (newWeight <= oldWeight) {
            return List.of();
        }

        eventUserWeights.get(eventId).put(userId, newWeight);

        double oldEventSum = eventWeightSums.getOrDefault(eventId, 0.0);
        eventWeightSums.put(eventId, oldEventSum + (newWeight - oldWeight));

        Set<Long> interactedEvents = userEvents.computeIfAbsent(userId, k -> new HashSet<>());
        List<EventSimilarityAvro> results = new ArrayList<>();

        for (long otherEventId : interactedEvents) {
            if (otherEventId == eventId) {
                continue;
            }
            double otherWeight = eventUserWeights
                    .computeIfAbsent(otherEventId, k -> new HashMap<>())
                    .getOrDefault(userId, 0.0);

            if (otherWeight == 0.0) {
                continue;
            }

            double oldContrib = Math.min(oldWeight, otherWeight);
            double newContrib = Math.min(newWeight, otherWeight);
            double oldSmin = getMinWeightSum(eventId, otherEventId);
            double newSmin = oldSmin + (newContrib - oldContrib);
            putMinWeightSum(eventId, otherEventId, newSmin);

            double sA = eventWeightSums.getOrDefault(eventId, 0.0);
            double sB = eventWeightSums.getOrDefault(otherEventId, 0.0);
            double denom = Math.sqrt(sA) * Math.sqrt(sB);
            double score = denom == 0.0 ? 0.0 : newSmin / denom;

            long eA = Math.min(eventId, otherEventId);
            long eB = Math.max(eventId, otherEventId);

            results.add(EventSimilarityAvro.newBuilder()
                    .setEventA(eA)
                    .setEventB(eB)
                    .setScore(score)
                    .setTimestamp(action.getTimestamp())
                    .build());
        }

        interactedEvents.add(eventId);
        return results;
    }

    private double getMinWeightSum(long eventA, long eventB) {
        long first = Math.min(eventA, eventB);
        long second = Math.max(eventA, eventB);
        return minWeightSums
                .computeIfAbsent(first, k -> new HashMap<>())
                .getOrDefault(second, 0.0);
    }

    private void putMinWeightSum(long eventA, long eventB, double sum) {
        long first = Math.min(eventA, eventB);
        long second = Math.max(eventA, eventB);
        minWeightSums
                .computeIfAbsent(first, k -> new HashMap<>())
                .put(second, sum);
    }

    private double actionWeight(ActionTypeAvro type) {
        return switch (type) {
            case LIKE -> WEIGHT_LIKE;
            case REGISTER -> WEIGHT_REGISTER;
            default -> WEIGHT_VIEW;
        };
    }
}
