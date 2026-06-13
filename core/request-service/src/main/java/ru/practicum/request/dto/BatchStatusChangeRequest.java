package ru.practicum.request.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import ru.practicum.request.model.RequestUpdateStatus;

import java.util.List;

@Data
public class BatchStatusChangeRequest {

    @NotEmpty
    private List<Long> requestIds;

    @NotNull
    private RequestUpdateStatus status;

    private int participantLimit;

    private boolean requestModeration;
}
