package ru.practicum.request.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.request.client.EventClient;
import ru.practicum.request.client.UserClient;
import ru.practicum.request.dto.BatchStatusChangeRequest;
import ru.practicum.request.dto.EventInfoDto;
import ru.practicum.request.dto.EventRequestStatusUpdateResult;
import ru.practicum.request.dto.ParticipationRequestDto;
import ru.practicum.request.exception.ConflictException;
import ru.practicum.request.exception.NotFoundException;
import ru.practicum.request.mapper.RequestMapper;
import ru.practicum.request.model.ParticipationRequest;
import ru.practicum.request.model.RequestStatus;
import ru.practicum.request.model.RequestUpdateStatus;
import ru.practicum.request.repository.ParticipationRequestRepository;
import ru.practicum.stats.client.CollectorGrpcClient;
import ru.practicum.ewm.stats.proto.ActionTypeProto;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class RequestServiceImpl implements RequestService {

    private final ParticipationRequestRepository requestRepository;
    private final EventClient eventClient;
    private final UserClient userClient;
    private final CollectorGrpcClient collectorClient;

    @Override
    @Transactional
    public ParticipationRequestDto addParticipationRequest(long userId, long eventId) {
        if (!userClient.existsById(userId)) {
            throw new NotFoundException("Пользователь с id=" + userId + " не найден");
        }

        EventInfoDto event = eventClient.getEventById(eventId);

        if (Objects.equals(event.getInitiatorId(), userId)) {
            throw new ConflictException("Инициатор мероприятия не может выступать в роли участника!");
        }

        if (!"PUBLISHED".equals(event.getState())) {
            throw new ConflictException("Подача запросов допускается только для опубликованных событий.");
        }

        if (requestRepository.existsByEventIdAndRequesterId(eventId, userId)) {
            throw new ConflictException("Запрос на участие уже был отправлен.");
        }

        if (event.getParticipantLimit() > 0) {
            long confirmed = requestRepository.countByEventIdAndStatus(eventId, RequestStatus.CONFIRMED);
            if (confirmed >= event.getParticipantLimit()) {
                throw new ConflictException("Превышен лимит по числу участников!");
            }
        }

        ParticipationRequest pr = new ParticipationRequest();
        pr.setCreated(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));
        pr.setEventId(eventId);
        pr.setRequesterId(userId);

        if (event.getParticipantLimit() == 0 || !event.isRequestModeration()) {
            pr.setStatus(RequestStatus.CONFIRMED);
        } else {
            pr.setStatus(RequestStatus.PENDING);
        }

        ParticipationRequest saved = requestRepository.save(pr);

        collectorClient.sendUserAction(userId, eventId, ActionTypeProto.ACTION_REGISTER);

        return RequestMapper.toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ParticipationRequestDto> getUserRequests(long userId) {
        if (!userClient.existsById(userId)) {
            throw new NotFoundException("Пользователь с id=" + userId + " не найден");
        }
        return requestRepository.findAllByRequesterIdOrderByIdAsc(userId)
                .stream()
                .map(RequestMapper::toDto)
                .toList();
    }

    @Override
    @Transactional
    public ParticipationRequestDto cancelRequest(long userId, long requestId) {
        if (!userClient.existsById(userId)) {
            throw new NotFoundException("Пользователь с id=" + userId + " не найден");
        }

        ParticipationRequest pr = requestRepository.findByIdAndRequesterId(requestId, userId)
                .orElseThrow(() -> new NotFoundException("Запрос с id=" + requestId + " не найден"));

        pr.setStatus(RequestStatus.CANCELED);
        return RequestMapper.toDto(requestRepository.save(pr));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ParticipationRequestDto> getEventParticipants(long eventId) {
        return requestRepository.findAllByEventIdOrderByIdAsc(eventId)
                .stream()
                .map(RequestMapper::toDto)
                .toList();
    }

    @Override
    @Transactional
    public EventRequestStatusUpdateResult changeRequestStatus(long eventId, BatchStatusChangeRequest dto) {
        List<ParticipationRequest> requests = requestRepository.findAllByIdIn(dto.getRequestIds());
        if (requests.size() != dto.getRequestIds().size()) {
            throw new NotFoundException("Не все запросы были найдены.");
        }

        for (ParticipationRequest r : requests) {
            if (!Objects.equals(r.getEventId(), eventId)) {
                throw new ConflictException("Запрос не принадлежит указанному событию!");
            }
            if (r.getStatus() != RequestStatus.PENDING) {
                throw new ConflictException("Изменение статуса допускается только для запросов в статусе PENDING!");
            }
        }

        EventRequestStatusUpdateResult result = new EventRequestStatusUpdateResult();

        if (dto.getParticipantLimit() == 0 || !dto.isRequestModeration()) {
            for (ParticipationRequest r : requests) {
                if (dto.getStatus() == RequestUpdateStatus.CONFIRMED) {
                    r.setStatus(RequestStatus.CONFIRMED);
                    result.getConfirmedRequests().add(RequestMapper.toDto(r));
                } else {
                    r.setStatus(RequestStatus.REJECTED);
                    result.getRejectedRequests().add(RequestMapper.toDto(r));
                }
            }
            requestRepository.saveAll(requests);
            return result;
        }

        long confirmed = requestRepository.countByEventIdAndStatus(eventId, RequestStatus.CONFIRMED);
        int limit = dto.getParticipantLimit();

        if (dto.getStatus() == RequestUpdateStatus.CONFIRMED) {
            for (ParticipationRequest r : requests) {
                if (confirmed >= limit) {
                    throw new ConflictException("Превышено допустимое количество участников!");
                }
                r.setStatus(RequestStatus.CONFIRMED);
                confirmed++;
                result.getConfirmedRequests().add(RequestMapper.toDto(r));
            }
            requestRepository.saveAll(requests);

            if (confirmed >= limit) {
                List<ParticipationRequest> pending = requestRepository
                        .findAllByEventIdAndStatus(eventId, RequestStatus.PENDING);
                for (ParticipationRequest p : pending) {
                    p.setStatus(RequestStatus.REJECTED);
                }
                requestRepository.saveAll(pending);
            }
            return result;
        }

        for (ParticipationRequest r : requests) {
            r.setStatus(RequestStatus.REJECTED);
            result.getRejectedRequests().add(RequestMapper.toDto(r));
        }
        requestRepository.saveAll(requests);
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Long> getConfirmedCounts(List<Long> eventIds) {
        if (eventIds == null || eventIds.isEmpty()) {
            return Map.of();
        }
        List<Object[]> rows = requestRepository.countByEventIdsAndStatus(eventIds, RequestStatus.CONFIRMED);
        Map<Long, Long> result = new HashMap<>();
        for (Object[] row : rows) {
            Long evId = (Long) row[0];
            Long cnt = (Long) row[1];
            result.put(evId, cnt);
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isUserParticipant(long userId, long eventId) {
        return requestRepository.existsByEventIdAndRequesterIdAndStatus(eventId, userId, RequestStatus.CONFIRMED);
    }
}
