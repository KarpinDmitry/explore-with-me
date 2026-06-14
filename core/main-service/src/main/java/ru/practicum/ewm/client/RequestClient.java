package ru.practicum.ewm.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import ru.practicum.ewm.events.dto.BatchStatusChangeRequest;
import ru.practicum.ewm.events.dto.EventRequestStatusUpdateResult;
import ru.practicum.ewm.events.dto.ParticipationRequestDto;

import java.util.List;
import java.util.Map;

@FeignClient(name = "request-service", fallbackFactory = RequestClientFallbackFactory.class)
public interface RequestClient {

    @GetMapping("/internal/requests/events/{eventId}")
    List<ParticipationRequestDto> getEventParticipants(@PathVariable("eventId") Long eventId);

    @PostMapping("/internal/requests/events/{eventId}/change-status")
    EventRequestStatusUpdateResult changeRequestStatus(@PathVariable("eventId") Long eventId,
                                                       @RequestBody BatchStatusChangeRequest dto);

    @GetMapping("/internal/requests/confirmed-counts")
    Map<Long, Long> getConfirmedCounts(@RequestParam("eventIds") List<Long> eventIds);

    @GetMapping("/internal/requests/participant")
    boolean isUserParticipant(@RequestParam("userId") Long userId, @RequestParam("eventId") Long eventId);
}
