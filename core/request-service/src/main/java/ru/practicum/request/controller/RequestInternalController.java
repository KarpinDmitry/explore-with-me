package ru.practicum.request.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import ru.practicum.request.dto.BatchStatusChangeRequest;
import ru.practicum.request.dto.EventRequestStatusUpdateResult;
import ru.practicum.request.dto.ParticipationRequestDto;
import ru.practicum.request.service.RequestService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/internal/requests")
@RequiredArgsConstructor
public class RequestInternalController {

    private final RequestService requestService;

    @GetMapping("/events/{eventId}")
    public List<ParticipationRequestDto> getEventParticipants(@PathVariable long eventId) {
        return requestService.getEventParticipants(eventId);
    }

    @PostMapping("/events/{eventId}/change-status")
    public EventRequestStatusUpdateResult changeRequestStatus(@PathVariable long eventId,
                                                              @Valid @RequestBody BatchStatusChangeRequest dto) {
        return requestService.changeRequestStatus(eventId, dto);
    }

    @GetMapping("/confirmed-counts")
    public Map<Long, Long> getConfirmedCounts(@RequestParam List<Long> eventIds) {
        return requestService.getConfirmedCounts(eventIds);
    }
}
