package ru.practicum.ewm.events.dto;

import lombok.Data;
import ru.practicum.ewm.events.model.RequestUpdateStatus;

import java.util.List;

@Data
public class BatchStatusChangeRequest {
    private List<Long> requestIds;
    private RequestUpdateStatus status;
    private int participantLimit;
    private boolean requestModeration;
}
