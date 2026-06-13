package ru.practicum.ewm.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import ru.practicum.ewm.events.dto.UserShortDto;

import java.util.List;

@FeignClient(name = "user-service", fallbackFactory = UserClientFallbackFactory.class)
public interface UserClient {

    @GetMapping("/internal/users/{userId}")
    UserShortDto getUserById(@PathVariable("userId") Long userId);

    @GetMapping("/internal/users/batch")
    List<UserShortDto> getUsersByIds(@RequestParam("ids") List<Long> ids);

    @GetMapping("/internal/users/{userId}/exists")
    boolean existsById(@PathVariable("userId") Long userId);
}
