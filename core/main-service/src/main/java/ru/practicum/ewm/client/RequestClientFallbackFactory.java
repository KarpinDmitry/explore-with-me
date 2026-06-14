package ru.practicum.ewm.client;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import ru.practicum.ewm.events.dto.BatchStatusChangeRequest;
import ru.practicum.ewm.events.dto.EventRequestStatusUpdateResult;
import ru.practicum.ewm.events.dto.ParticipationRequestDto;

import java.util.List;
import java.util.Map;

@Component
@Slf4j
public class RequestClientFallbackFactory implements FallbackFactory<RequestClient> {

    @Override
    public RequestClient create(Throwable cause) {
        return new RequestClient() {

            @Override
            public List<ParticipationRequestDto> getEventParticipants(Long eventId) {
                log.warn("request-service недоступен (getEventParticipants {}): {}", eventId, cause.getMessage());
                return List.of();
            }

            @Override
            public EventRequestStatusUpdateResult changeRequestStatus(Long eventId,
                                                                      BatchStatusChangeRequest dto) {
                log.warn("request-service недоступен (changeRequestStatus {}): {}", eventId, cause.getMessage());
                return new EventRequestStatusUpdateResult();
            }

            @Override
            public Map<Long, Long> getConfirmedCounts(List<Long> eventIds) {
                log.warn("request-service недоступен (getConfirmedCounts): {}", cause.getMessage());
                return Map.of();
            }

            @Override
            public boolean isUserParticipant(Long userId, Long eventId) {
                log.warn("request-service недоступен (isUserParticipant): {}", cause.getMessage());
                return false;
            }
        };
    }
}
