package ru.practicum.ewm.locations.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.practicum.ewm.client.RequestClient;
import ru.practicum.ewm.client.UserClient;
import ru.practicum.ewm.events.dto.CategoryDto;
import ru.practicum.ewm.events.dto.EventShortDto;
import ru.practicum.ewm.events.dto.UserShortDto;
import ru.practicum.ewm.events.mapper.EventMapper;
import ru.practicum.ewm.events.model.Event;
import ru.practicum.ewm.events.repository.EventRepository;
import ru.practicum.ewm.events.service.StatsFacade;
import ru.practicum.ewm.exception.NotFoundException;
import ru.practicum.ewm.locations.dto.LocationDto;
import ru.practicum.ewm.locations.dto.LocationMapper;
import ru.practicum.ewm.locations.dto.NewLocationDto;
import ru.practicum.ewm.locations.model.Location;
import ru.practicum.ewm.locations.repository.LocationRepository;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class LocationServiceImpl implements LocationService {

    private final LocationRepository locationRepository;
    private final EventRepository eventRepository;
    private final UserClient userClient;
    private final RequestClient requestClient;
    private final StatsFacade statsFacade;

    @Override
    public LocationDto create(NewLocationDto newLocationDto) {
        Location location = LocationMapper.toLocation(newLocationDto);
        locationRepository.save(location);
        return LocationMapper.toLocationDto(location);
    }

    @Override
    public List<LocationDto> getAll() {
        return locationRepository.findAll().stream().map(LocationMapper::toLocationDto).toList();
    }

    @Override
    public LocationDto get(Long id) {
        Location location = locationRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Location with id:" + id + " not found"));

        return LocationMapper.toLocationDto(location);
    }

    @Override
    public void delete(Long id) {
        if (!locationRepository.existsById(id)) {
            throw new NotFoundException("Location with id:" + id + " not found");
        }
        locationRepository.deleteById(id);
    }

    @Override
    public List<EventShortDto> getEvents(Long locId) {
        Location location = locationRepository.findById(locId)
                .orElseThrow(() -> new NotFoundException("Location with id:" + locId + " not found"));

        List<Event> events = eventRepository
                .findPublishedEventsNear(location.getLat(), location.getLon(), location.getRadiusMeters());

        if (events.isEmpty()) return List.of();

        List<Long> eventIds = events.stream().map(Event::getId).toList();
        List<Long> initiatorIds = events.stream().map(Event::getInitiatorId).distinct().toList();

        Map<Long, Long> confirmed = requestClient.getConfirmedCounts(eventIds);
        Map<Long, UserShortDto> users = userClient.getUsersByIds(initiatorIds)
                .stream().collect(Collectors.toMap(UserShortDto::getId, u -> u));

        List<String> uris = events.stream().map(e -> "/events/" + e.getId()).toList();
        Map<String, Long> uriViews = statsFacade.getViews(uris);

        return events.stream().map(e -> {
            EventShortDto dto = EventMapper.toShortDto(e);
            CategoryDto catDto = new CategoryDto();
            catDto.setId(e.getCategory().getId());
            catDto.setName(e.getCategory().getName());
            dto.setCategory(catDto);
            dto.setInitiator(users.getOrDefault(e.getInitiatorId(),
                    new UserShortDto(e.getInitiatorId(), "Unknown")));
            dto.setConfirmedRequests(confirmed.getOrDefault(e.getId(), 0L));
            dto.setViews(uriViews.getOrDefault("/events/" + e.getId(), 0L));
            return dto;
        }).toList();
    }
}
