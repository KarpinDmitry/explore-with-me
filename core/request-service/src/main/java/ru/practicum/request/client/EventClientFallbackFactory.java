package ru.practicum.request.client;

import feign.FeignException;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import ru.practicum.request.dto.EventInfoDto;
import ru.practicum.request.exception.NotFoundException;
import ru.practicum.request.exception.ServiceUnavailableException;

@Component
public class EventClientFallbackFactory implements FallbackFactory<EventClient> {

    @Override
    public EventClient create(Throwable cause) {
        return new EventClient() {
            @Override
            public EventInfoDto getEventById(Long eventId) {
                if (cause instanceof FeignException.NotFound) {
                    throw new NotFoundException("Событие с id=" + eventId + " не найдено");
                }
                throw new ServiceUnavailableException("Сервис событий временно недоступен");
            }
        };
    }
}
