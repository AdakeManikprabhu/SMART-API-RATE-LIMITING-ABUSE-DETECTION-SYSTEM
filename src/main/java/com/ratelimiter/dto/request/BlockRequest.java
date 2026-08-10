package com.ratelimiter.dto.request;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BlockRequest {
    private Long userId;
    private String ipAddress;

    @Min(value = 1, message = "Duration must be at least 1 minute")
    @Builder.Default
    private int durationMinutes = 15;

    @NotBlank(message = "Reason is required")
    private String reason;
}
