package ru.practicum.request.service;

import ru.practicum.request.dto.BatchStatusChangeRequest;
import ru.practicum.request.dto.EventRequestStatusUpdateResult;
import ru.practicum.request.dto.ParticipationRequestDto;

import java.util.List;
import java.util.Map;

public interface RequestService {

    ParticipationRequestDto addParticipationRequest(long userId, long eventId);

    List<ParticipationRequestDto> getUserRequests(long userId);

    ParticipationRequestDto cancelRequest(long userId, long requestId);

    List<ParticipationRequestDto> getEventParticipants(long eventId);

    EventRequestStatusUpdateResult changeRequestStatus(long eventId, BatchStatusChangeRequest dto);

    Map<Long, Long> getConfirmedCounts(List<Long> eventIds);

    boolean isUserParticipant(long userId, long eventId);
}
