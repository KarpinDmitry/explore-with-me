package ru.practicum.ewm.events.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import ru.practicum.ewm.stats.proto.ActionTypeProto;
import ru.practicum.ewm.stats.proto.RecommendedEventProto;
import ru.practicum.stats.client.AnalyzerGrpcClient;
import ru.practicum.stats.client.CollectorGrpcClient;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class StatsFacade {

    private final CollectorGrpcClient collectorClient;
    private final AnalyzerGrpcClient analyzerClient;

    public void sendView(long userId, long eventId) {
        collectorClient.sendUserAction(userId, eventId, ActionTypeProto.ACTION_VIEW);
    }

    public void sendLike(long userId, long eventId) {
        collectorClient.sendUserAction(userId, eventId, ActionTypeProto.ACTION_LIKE);
    }

    public void sendRegister(long userId, long eventId) {
        collectorClient.sendUserAction(userId, eventId, ActionTypeProto.ACTION_REGISTER);
    }

    public Map<Long, Double> getRatings(List<Long> eventIds) {
        if (eventIds == null || eventIds.isEmpty()) {
            return Map.of();
        }
        List<RecommendedEventProto> counts = analyzerClient.getInteractionsCount(eventIds);
        Map<Long, Double> result = new HashMap<>();
        for (RecommendedEventProto proto : counts) {
            result.put(proto.getEventId(), (double) proto.getScore());
        }
        return result;
    }

    public List<RecommendedEventProto> getRecommendations(long userId, int maxResults) {
        return analyzerClient.getRecommendationsForUser(userId, maxResults)
                .toList();
    }
}
