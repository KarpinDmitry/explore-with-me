package ru.practicum.request.controller;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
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

    @GetMapping("/participant")
    public boolean isUserParticipant(@RequestParam long userId, @RequestParam long eventId) {
        return requestService.isUserParticipant(userId, eventId);
    }
}
