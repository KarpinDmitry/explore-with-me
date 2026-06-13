package ru.practicum.ewm.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.*;
import ru.practicum.ewm.events.dto.EventRequestStatusUpdateResult;
import ru.practicum.ewm.events.dto.ParticipationRequestDto;
import ru.practicum.ewm.events.dto.BatchStatusChangeRequest;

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
}
