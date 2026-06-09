package ru.practicum.request.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import ru.practicum.request.dto.EventInfoDto;

@FeignClient(name = "main-service", fallbackFactory = EventClientFallbackFactory.class)
public interface EventClient {

    @GetMapping("/internal/events/{eventId}")
    EventInfoDto getEventById(@PathVariable("eventId") Long eventId);
}
