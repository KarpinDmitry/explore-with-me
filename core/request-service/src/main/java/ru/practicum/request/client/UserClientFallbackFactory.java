package ru.practicum.request.client;

import feign.FeignException;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import ru.practicum.request.exception.NotFoundException;
import ru.practicum.request.exception.ServiceUnavailableException;

@Component
public class UserClientFallbackFactory implements FallbackFactory<UserClient> {

    @Override
    public UserClient create(Throwable cause) {
        return new UserClient() {
            @Override
            public boolean existsById(Long userId) {
                if (cause instanceof FeignException.NotFound) {
                    throw new NotFoundException("Пользователь с id=" + userId + " не найден");
                }
                throw new ServiceUnavailableException("Сервис пользователей временно недоступен");
            }
        };
    }
}
