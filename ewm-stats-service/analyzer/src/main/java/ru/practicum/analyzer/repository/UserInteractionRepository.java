package ru.practicum.analyzer.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.practicum.analyzer.model.UserInteraction;
import ru.practicum.analyzer.model.UserInteractionId;

import java.util.List;
import java.util.Optional;

public interface UserInteractionRepository extends JpaRepository<UserInteraction, UserInteractionId> {

    List<UserInteraction> findByUserIdOrderByLastActionTimeDesc(Long userId, Pageable pageable);

    List<UserInteraction> findByUserId(Long userId);

    Optional<UserInteraction> findByUserIdAndEventId(Long userId, Long eventId);

    @Query("SELECT ui.eventId, SUM(ui.weight) FROM UserInteraction ui WHERE ui.eventId IN :eventIds GROUP BY ui.eventId")
    List<Object[]> sumWeightsByEventIds(@Param("eventIds") List<Long> eventIds);
}
