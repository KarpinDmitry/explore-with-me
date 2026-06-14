package ru.practicum.analyzer.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.analyzer.model.EventSimilarity;
import ru.practicum.analyzer.model.UserInteraction;
import ru.practicum.analyzer.repository.EventSimilarityRepository;
import ru.practicum.analyzer.repository.UserInteractionRepository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RecommendationService {

    private final UserInteractionRepository interactionRepository;
    private final EventSimilarityRepository similarityRepository;

    public List<long[]> getSimilarEvents(long eventId, long userId, int maxResults) {
        List<EventSimilarity> pairs = similarityRepository.findByEventId(eventId);

        Set<Long> userInteracted = getUserInteractedSet(userId);

        return pairs.stream()
                .map(es -> {
                    long other = es.getEventA() == eventId ? es.getEventB() : es.getEventA();
                    return new long[]{other, Double.doubleToLongBits(es.getScore())};
                })
                .filter(arr -> !userInteracted.contains(arr[0]) && arr[0] != eventId)
                .sorted(Comparator.comparingDouble((long[] arr) -> Double.longBitsToDouble(arr[1])).reversed())
                .limit(maxResults)
                .collect(Collectors.toList());
    }

    public List<long[]> getRecommendationsForUser(long userId, int maxResults) {
        List<UserInteraction> history = interactionRepository
                .findByUserIdOrderByLastActionTimeDesc(userId, PageRequest.of(0, maxResults));

        if (history.isEmpty()) {
            return List.of();
        }

        Set<Long> userEventIds = history.stream().map(UserInteraction::getEventId).collect(Collectors.toSet());
        List<Long> historyIds = history.stream().map(UserInteraction::getEventId).collect(Collectors.toList());

        List<EventSimilarity> allSimilarities = similarityRepository.findByEventIds(historyIds);

        Map<Long, Double> candidateScores = new HashMap<>();
        for (EventSimilarity es : allSimilarities) {
            long other = userEventIds.contains(es.getEventA()) ? es.getEventB() : es.getEventA();
            if (userEventIds.contains(other)) {
                continue;
            }
            candidateScores.merge(other, es.getScore(), Math::max);
        }

        if (candidateScores.isEmpty()) {
            return List.of();
        }

        List<Long> candidates = new ArrayList<>(candidateScores.keySet());
        candidates.sort(Comparator.comparingDouble(candidateScores::get).reversed());
        if (candidates.size() > maxResults) {
            candidates = candidates.subList(0, maxResults);
        }

        Map<Long, Double> userWeights = history.stream()
                .collect(Collectors.toMap(UserInteraction::getEventId, UserInteraction::getWeight));

        Set<Long> historySet = new HashSet<>(historyIds);
        List<long[]> results = new ArrayList<>();

        for (Long candidateId : candidates) {
            List<EventSimilarity> neighborSims = similarityRepository.findByEventId(candidateId).stream()
                    .filter(es -> historySet.contains(es.getEventA()) || historySet.contains(es.getEventB()))
                    .collect(Collectors.toList());

            if (neighborSims.isEmpty()) {
                double rawScore = candidateScores.getOrDefault(candidateId, 0.0);
                results.add(new long[]{candidateId, Double.doubleToLongBits(rawScore)});
                continue;
            }

            double weightedSum = 0.0;
            double simSum = 0.0;
            for (EventSimilarity es : neighborSims) {
                long neighbor = historySet.contains(es.getEventA()) ? es.getEventA() : es.getEventB();
                double sim = es.getScore();
                double userWeight = userWeights.getOrDefault(neighbor, 0.0);
                weightedSum += sim * userWeight;
                simSum += sim;
            }

            double predicted = simSum == 0.0 ? 0.0 : weightedSum / simSum;
            results.add(new long[]{candidateId, Double.doubleToLongBits(predicted)});
        }

        results.sort(Comparator.comparingDouble((long[] arr) -> Double.longBitsToDouble(arr[1])).reversed());
        return results;
    }

    public List<long[]> getInteractionsCount(List<Long> eventIds) {
        if (eventIds.isEmpty()) {
            return List.of();
        }
        List<Object[]> rows = interactionRepository.sumWeightsByEventIds(eventIds);
        List<long[]> result = new ArrayList<>();
        for (Object[] row : rows) {
            long eventId = (Long) row[0];
            double sum = (Double) row[1];
            result.add(new long[]{eventId, Double.doubleToLongBits(sum)});
        }
        return result;
    }

    private Set<Long> getUserInteractedSet(long userId) {
        return interactionRepository.findByUserId(userId).stream()
                .map(UserInteraction::getEventId)
                .collect(Collectors.toSet());
    }
}
