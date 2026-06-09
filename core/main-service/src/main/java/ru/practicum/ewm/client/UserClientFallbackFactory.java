package ru.practicum.ewm.client;

import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import ru.practicum.ewm.events.dto.UserShortDto;
import ru.practicum.ewm.exception.NotFoundException;

import java.util.List;

@Component
@Slf4j
public class UserClientFallbackFactory implements FallbackFactory<UserClient> {

    @Override
    public UserClient create(Throwable cause) {
        return new UserClient() {

            @Override
            public UserShortDto getUserById(Long userId) {
                if (cause instanceof FeignException.NotFound) {
                    throw new NotFoundException("Пользователь с id=" + userId + " не найден");
                }
                log.warn("user-service недоступен (getUserById {}): {}", userId, cause.getMessage());
                return new UserShortDto(userId, "Unknown");
            }

            @Override
            public List<UserShortDto> getUsersByIds(List<Long> ids) {
                log.warn("user-service недоступен (getUsersByIds): {}", cause.getMessage());
                return ids.stream().map(id -> new UserShortDto(id, "Unknown")).toList();
            }

            @Override
            public boolean existsById(Long userId) {
                if (cause instanceof FeignException.NotFound) {
                    return false;
                }
                log.warn("user-service недоступен (existsById {}): {}", userId, cause.getMessage());
                return true;
            }
        };
    }
}
