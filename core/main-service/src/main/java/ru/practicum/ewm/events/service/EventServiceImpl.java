package ru.practicum.ewm.events.service;

import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.ewm.category.model.Category;
import ru.practicum.ewm.category.repository.CategoryRepository;
import ru.practicum.ewm.client.RequestClient;
import ru.practicum.ewm.client.UserClient;
import ru.practicum.ewm.events.dto.BatchStatusChangeRequest;
import ru.practicum.ewm.events.dto.CategoryDto;
import ru.practicum.ewm.events.dto.EventFullDto;
import ru.practicum.ewm.events.dto.EventRequestStatusUpdateRequest;
import ru.practicum.ewm.events.dto.EventRequestStatusUpdateResult;
import ru.practicum.ewm.events.dto.EventShortDto;
import ru.practicum.ewm.events.dto.NewEventDto;
import ru.practicum.ewm.events.dto.ParticipationRequestDto;
import ru.practicum.ewm.events.dto.UpdateEventAdminRequest;
import ru.practicum.ewm.events.dto.UpdateEventUserRequest;
import ru.practicum.ewm.events.dto.UserShortDto;
import ru.practicum.ewm.events.mapper.EventMapper;
import ru.practicum.ewm.events.model.AdminStateAction;
import ru.practicum.ewm.events.model.Event;
import ru.practicum.ewm.events.model.EventState;
import ru.practicum.ewm.events.model.PublicEventSort;
import ru.practicum.ewm.events.model.UserStateAction;
import ru.practicum.ewm.events.repository.EventRepository;
import ru.practicum.ewm.events.repository.EventSpecifications;
import ru.practicum.ewm.events.util.DateTimeUtil;
import ru.practicum.ewm.events.util.OffsetBasedPageRequest;
import ru.practicum.ewm.exception.BadRequestException;
import ru.practicum.ewm.exception.ConflictException;
import ru.practicum.ewm.exception.NotFoundException;
import ru.practicum.ewm.stats.proto.RecommendedEventProto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EventServiceImpl implements EventService {

    private final EventRepository eventRepository;
    private final CategoryRepository categoryRepository;
    private final UserClient userClient;
    private final RequestClient requestClient;
    private final StatsFacade statsFacade;

    //PUBLIC

    @Override
    public List<EventShortDto> getPublicEvents(String text,
                                               List<Long> categories,
                                               Boolean paid,
                                               String rangeStart,
                                               String rangeEnd,
                                               Boolean onlyAvailable,
                                               PublicEventSort sort,
                                               int from,
                                               int size,
                                               HttpServletRequest request) {

        LocalDateTime start = DateTimeUtil.parseNullable(rangeStart);
        LocalDateTime end = DateTimeUtil.parseNullable(rangeEnd);

        if (start == null) {
            start = LocalDateTime.now();
        }

        if (end != null && end.isBefore(start)) {
            throw new BadRequestException("Дата окончания не может быть раньше даты начала!");
        }

        Specification<Event> spec = Specification.where(EventSpecifications.stateIn(List.of(EventState.PUBLISHED)))
                .and(EventSpecifications.text(text))
                .and(EventSpecifications.categoryIn(categories))
                .and(EventSpecifications.paid(paid))
                .and(EventSpecifications.eventDateAfter(start))
                .and(EventSpecifications.eventDateBefore(end));

        if (sort == PublicEventSort.VIEWS) {
            List<Event> all = eventRepository.findAll(spec);
            List<EventShortDto> mapped = toShortDtosWithMeta(all, onlyAvailable);
            mapped.sort(
                    Comparator.comparingDouble((EventShortDto d) -> d.getRating() == null ? 0.0 : d.getRating())
                            .reversed()
            );
            return slice(mapped, from, size);
        }

        Sort dbSort = Sort.by(Sort.Direction.ASC, "eventDate");
        OffsetBasedPageRequest pageable = new OffsetBasedPageRequest(from, size, dbSort);

        List<Event> page = eventRepository.findAll(spec, pageable).getContent();
        return toShortDtosWithMeta(page, onlyAvailable);
    }

    @Override
    public EventFullDto getPublicEvent(long id, long userId) {
        Event event = eventRepository.findById(id)
                .filter(e -> e.getState() == EventState.PUBLISHED)
                .orElseThrow(() -> new NotFoundException("Событие с id=" + id + " не найдено!"));

        statsFacade.sendView(userId, id);
        return toFullDtoWithMeta(event);
    }

    @Override
    public List<EventShortDto> getRecommendations(long userId, int maxResults) {
        List<RecommendedEventProto> recommended = statsFacade.getRecommendations(userId, maxResults);
        if (recommended.isEmpty()) {
            return List.of();
        }

        List<Long> ids = recommended.stream().map(RecommendedEventProto::getEventId).toList();
        Map<Long, Float> scores = recommended.stream()
                .collect(Collectors.toMap(RecommendedEventProto::getEventId, RecommendedEventProto::getScore));

        List<Event> events = eventRepository.findAllById(ids).stream()
                .filter(e -> e.getState() == EventState.PUBLISHED)
                .toList();

        Map<Long, Long> confirmed = getConfirmedMap(events);
        Map<Long, UserShortDto> users = getUsersMap(events);

        return events.stream().map(e -> {
            EventShortDto dto = EventMapper.toShortDto(e);
            dto.setCategory(mapCategory(e.getCategory()));
            dto.setInitiator(users.getOrDefault(e.getInitiatorId(),
                    new UserShortDto(e.getInitiatorId(), "Unknown")));
            dto.setConfirmedRequests(confirmed.getOrDefault(e.getId(), 0L));
            dto.setRating((double) scores.getOrDefault(e.getId(), 0f));
            return dto;
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void likeEvent(long eventId, long userId) {
        Event event = eventRepository.findById(eventId)
                .filter(e -> e.getState() == EventState.PUBLISHED)
                .orElseThrow(() -> new NotFoundException("Событие с id=" + eventId + " не найдено!"));

        boolean hasConfirmed = requestClient.isUserParticipant(userId, eventId);
        if (!hasConfirmed) {
            throw new BadRequestException("Лайкнуть можно только посещённое мероприятие!");
        }

        statsFacade.sendLike(userId, event.getId());
    }

    //PRIVATE

    @Override
    public List<EventShortDto> getUserEvents(long userId, int from, int size) {
        ensureUserExists(userId);

        OffsetBasedPageRequest pageable = new OffsetBasedPageRequest(from, size, Sort.by("id").ascending());
        List<Event> events = eventRepository.findAll(
                (root, query, cb) -> cb.equal(root.get("initiatorId"), userId),
                pageable
        ).getContent();

        return toShortDtosWithMeta(events, null);
    }

    @Override
    @Transactional
    public EventFullDto addEvent(long userId, NewEventDto dto) {
        ensureUserExists(userId);

        Category category = categoryRepository.findById(dto.getCategory())
                .orElseThrow(() -> new NotFoundException("Категория с id=" + dto.getCategory() + " не найдена!"));

        if (dto.getEventDate().isBefore(LocalDateTime.now().plusHours(2))) {
            throw new BadRequestException("До даты события должно оставаться не менее 2 часов!");
        }

        Event e = new Event();
        e.setTitle(dto.getTitle());
        e.setAnnotation(dto.getAnnotation());
        e.setDescription(dto.getDescription());
        e.setCategory(category);
        e.setInitiatorId(userId);
        e.setLocation(EventMapper.toEmb(dto.getLocation()));
        e.setEventDate(dto.getEventDate());
        e.setPaid(dto.getPaid() != null ? dto.getPaid() : false);
        e.setParticipantLimit(dto.getParticipantLimit() != null ? dto.getParticipantLimit() : 0);
        e.setRequestModeration(dto.getRequestModeration() != null ? dto.getRequestModeration() : true);
        e.setState(EventState.PENDING);
        e.setCreatedOn(LocalDateTime.now());
        e.setPublishedOn(null);

        Event saved = eventRepository.save(e);

        EventFullDto out = toFullDtoWithMeta(saved);
        out.setRating(0.0);
        out.setConfirmedRequests(0L);
        return out;
    }

    @Override
    public EventFullDto getUserEvent(long userId, long eventId) {
        ensureUserExists(userId);

        Event e = eventRepository.findById(eventId)
                .orElseThrow(() -> new NotFoundException("Событие с id=" + eventId + " не найдено!"));

        if (!Objects.equals(e.getInitiatorId(), userId)) {
            throw new NotFoundException("Событие с id=" + eventId + " не найдено!");
        }

        return toFullDtoWithMeta(e);
    }

    @Override
    @Transactional
    public EventFullDto updateUserEvent(long userId, long eventId, UpdateEventUserRequest dto) {
        ensureUserExists(userId);

        Event e = eventRepository.findById(eventId)
                .orElseThrow(() -> new NotFoundException("Событие с id=" + eventId + " не найдено!"));

        if (!Objects.equals(e.getInitiatorId(), userId)) {
            throw new NotFoundException("Событие с id=" + eventId + " не найдено!");
        }

        if (!(e.getState() == EventState.PENDING || e.getState() == EventState.CANCELED)) {
            throw new ConflictException("Допускается изменение событий, находящихся в статусе pending или canceled.");
        }

        if (dto.getEventDate() != null && dto.getEventDate().isBefore(LocalDateTime.now().plusHours(2))) {
            throw new BadRequestException("До даты события должно оставаться не менее 2 часов");
        }

        applyUserUpdate(e, dto);

        return toFullDtoWithMeta(eventRepository.save(e));
    }

    @Override
    public List<ParticipationRequestDto> getEventParticipants(long userId, long eventId) {
        ensureUserExists(userId);

        Event e = eventRepository.findById(eventId)
                .orElseThrow(() -> new NotFoundException("Событие с id=" + eventId + " не найдено!"));

        if (!Objects.equals(e.getInitiatorId(), userId)) {
            throw new NotFoundException("Событие с id=" + eventId + " не найдено!");
        }

        return requestClient.getEventParticipants(eventId);
    }

    @Override
    @Transactional
    public EventRequestStatusUpdateResult changeRequestStatus(long userId, long eventId,
                                                              EventRequestStatusUpdateRequest dto) {
        ensureUserExists(userId);

        Event e = eventRepository.findById(eventId)
                .orElseThrow(() -> new NotFoundException("Событие с id=" + eventId + " не найдено!"));

        if (!Objects.equals(e.getInitiatorId(), userId)) {
            throw new NotFoundException("Событие с id=" + eventId + " не найдено!");
        }

        BatchStatusChangeRequest batchRequest = new BatchStatusChangeRequest();
        batchRequest.setRequestIds(dto.getRequestIds());
        batchRequest.setStatus(dto.getStatus());
        batchRequest.setParticipantLimit(e.getParticipantLimit());
        batchRequest.setRequestModeration(Boolean.TRUE.equals(e.getRequestModeration()));

        return requestClient.changeRequestStatus(eventId, batchRequest);
    }

    //ADMIN

    @Override
    public List<EventFullDto> searchAdmin(List<Long> users,
                                          List<EventState> states,
                                          List<Long> categories,
                                          String rangeStart,
                                          String rangeEnd,
                                          int from,
                                          int size) {

        LocalDateTime start = DateTimeUtil.parseNullable(rangeStart);
        LocalDateTime end = DateTimeUtil.parseNullable(rangeEnd);

        Specification<Event> spec = Specification.where(EventSpecifications.initiatorIn(users))
                .and(EventSpecifications.stateIn(states))
                .and(EventSpecifications.categoryIn(categories))
                .and(EventSpecifications.eventDateAfter(start))
                .and(EventSpecifications.eventDateBefore(end));

        OffsetBasedPageRequest pageable = new OffsetBasedPageRequest(from, size, Sort.by("id").ascending());
        List<Event> events = eventRepository.findAll(spec, pageable).getContent();

        return toFullDtosWithMeta(events);
    }

    @Override
    @Transactional
    public EventFullDto updateAdmin(long eventId, UpdateEventAdminRequest dto) {
        Event e = eventRepository.findById(eventId)
                .orElseThrow(() -> new NotFoundException("Событие с id=" + eventId + " не найдено!"));
        applyAdminUpdate(e, dto);

        if (dto.getEventDate() != null && dto.getEventDate().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("Дата события не может быть в прошлом!");
        }

        return toFullDtoWithMeta(eventRepository.save(e));
    }

    //helpers

    private void ensureUserExists(long userId) {
        if (!userClient.existsById(userId)) {
            throw new NotFoundException("Пользователь с id=" + userId + " не найден!");
        }
    }

    private void applyUserUpdate(Event e, UpdateEventUserRequest dto) {
        if (dto.getTitle() != null) e.setTitle(dto.getTitle());
        if (dto.getAnnotation() != null) e.setAnnotation(dto.getAnnotation());
        if (dto.getDescription() != null) e.setDescription(dto.getDescription());
        if (dto.getEventDate() != null) e.setEventDate(dto.getEventDate());
        if (dto.getLocation() != null) e.setLocation(EventMapper.toEmb(dto.getLocation()));
        if (dto.getPaid() != null) e.setPaid(dto.getPaid());
        if (dto.getParticipantLimit() != null) e.setParticipantLimit(dto.getParticipantLimit());
        if (dto.getRequestModeration() != null) e.setRequestModeration(dto.getRequestModeration());

        if (dto.getCategory() != null) {
            Category category = categoryRepository.findById(dto.getCategory())
                    .orElseThrow(() -> new NotFoundException("Категория с id=" + dto.getCategory() + " не найдена!"));
            e.setCategory(category);
        }

        if (dto.getStateAction() != null) {
            if (dto.getStateAction() == UserStateAction.SEND_TO_REVIEW) {
                e.setState(EventState.PENDING);
            } else if (dto.getStateAction() == UserStateAction.CANCEL_REVIEW) {
                e.setState(EventState.CANCELED);
            }
        }
    }

    private void applyAdminUpdate(Event e, UpdateEventAdminRequest dto) {
        if (dto.getTitle() != null) e.setTitle(dto.getTitle());
        if (dto.getAnnotation() != null) e.setAnnotation(dto.getAnnotation());
        if (dto.getDescription() != null) e.setDescription(dto.getDescription());
        if (dto.getEventDate() != null) e.setEventDate(dto.getEventDate());
        if (dto.getLocation() != null) e.setLocation(EventMapper.toEmb(dto.getLocation()));
        if (dto.getPaid() != null) e.setPaid(dto.getPaid());
        if (dto.getParticipantLimit() != null) e.setParticipantLimit(dto.getParticipantLimit());
        if (dto.getRequestModeration() != null) e.setRequestModeration(dto.getRequestModeration());

        if (dto.getCategory() != null) {
            Category category = categoryRepository.findById(dto.getCategory())
                    .orElseThrow(() -> new NotFoundException("Категория с id=" + dto.getCategory() + " не найдена!"));
            e.setCategory(category);
        }

        if (dto.getStateAction() != null) {
            if (dto.getStateAction() == AdminStateAction.PUBLISH_EVENT) {
                if (e.getState() != EventState.PENDING) {
                    throw new ConflictException("Статус события должен быть PENDING для его публикации!");
                }
                if (e.getEventDate().isBefore(LocalDateTime.now().plusHours(1))) {
                    throw new ConflictException("Опубликовать событие можно, только если до его даты остаётся не менее 1 часа.");
                }
                e.setState(EventState.PUBLISHED);
                e.setPublishedOn(LocalDateTime.now());
            } else if (dto.getStateAction() == AdminStateAction.REJECT_EVENT) {
                if (e.getState() == EventState.PUBLISHED) {
                    throw new ConflictException("Отклонить событие разрешается только до его публикации.");
                }
                e.setState(EventState.CANCELED);
            }
        }
    }

    private List<EventShortDto> toShortDtosWithMeta(List<Event> events, Boolean onlyAvailable) {
        if (events.isEmpty()) return List.of();

        Map<Long, Long> confirmed = getConfirmedMap(events);
        Map<Long, Double> ratings = getRatingsMap(events);
        Map<Long, UserShortDto> users = getUsersMap(events);

        return events.stream()
                .filter(e -> filterAvailable(e, onlyAvailable, confirmed))
                .map(e -> {
                    EventShortDto dto = EventMapper.toShortDto(e);
                    dto.setCategory(mapCategory(e.getCategory()));
                    dto.setInitiator(users.getOrDefault(e.getInitiatorId(),
                            new UserShortDto(e.getInitiatorId(), "Unknown")));
                    dto.setConfirmedRequests(confirmed.getOrDefault(e.getId(), 0L));
                    dto.setRating(ratings.getOrDefault(e.getId(), 0.0));
                    return dto;
                }).collect(Collectors.toList());
    }

    private List<EventFullDto> toFullDtosWithMeta(List<Event> events) {
        if (events.isEmpty()) return List.of();

        Map<Long, Long> confirmed = getConfirmedMap(events);
        Map<Long, Double> ratings = getRatingsMap(events);
        Map<Long, UserShortDto> users = getUsersMap(events);

        return events.stream().map(e -> {
            EventFullDto dto = EventMapper.toFullDto(e);
            dto.setCategory(mapCategory(e.getCategory()));
            dto.setInitiator(users.getOrDefault(e.getInitiatorId(),
                    new UserShortDto(e.getInitiatorId(), "Unknown")));
            dto.setConfirmedRequests(confirmed.getOrDefault(e.getId(), 0L));
            dto.setRating(ratings.getOrDefault(e.getId(), 0.0));
            return dto;
        }).toList();
    }

    private EventFullDto toFullDtoWithMeta(Event e) {
        Map<Long, Long> confirmed = getConfirmedMap(List.of(e));
        Map<Long, Double> ratings = getRatingsMap(List.of(e));
        UserShortDto userDto = getUsersMap(List.of(e))
                .getOrDefault(e.getInitiatorId(), new UserShortDto(e.getInitiatorId(), "Unknown"));

        EventFullDto dto = EventMapper.toFullDto(e);
        dto.setCategory(mapCategory(e.getCategory()));
        dto.setInitiator(userDto);
        dto.setConfirmedRequests(confirmed.getOrDefault(e.getId(), 0L));
        dto.setRating(ratings.getOrDefault(e.getId(), 0.0));
        return dto;
    }

    private Map<Long, Long> getConfirmedMap(List<Event> events) {
        List<Long> ids = events.stream().map(Event::getId).toList();
        return requestClient.getConfirmedCounts(ids);
    }

    private Map<Long, Double> getRatingsMap(List<Event> events) {
        List<Long> ids = events.stream().map(Event::getId).toList();
        return statsFacade.getRatings(ids);
    }

    private Map<Long, UserShortDto> getUsersMap(List<Event> events) {
        List<Long> ids = events.stream().map(Event::getInitiatorId).distinct().toList();
        List<UserShortDto> users = userClient.getUsersByIds(ids);
        return users.stream().collect(Collectors.toMap(UserShortDto::getId, u -> u));
    }

    private boolean filterAvailable(Event e, Boolean onlyAvailable, Map<Long, Long> confirmed) {
        if (!Boolean.TRUE.equals(onlyAvailable)) return true;
        if (e.getParticipantLimit() == 0) return true;
        long cnt = confirmed.getOrDefault(e.getId(), 0L);
        return cnt < e.getParticipantLimit();
    }

    private <T> List<T> slice(List<T> list, int from, int size) {
        if (from >= list.size()) return List.of();
        int to = Math.min(list.size(), from + size);
        return new ArrayList<>(list.subList(from, to));
    }

    private CategoryDto mapCategory(ru.practicum.ewm.category.model.Category c) {
        CategoryDto dto = new CategoryDto();
        dto.setId(c.getId());
        dto.setName(c.getName());
        return dto;
    }
}
