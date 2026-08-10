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
public class RateLimitConfigDto {

    @NotBlank(message = "Role is required")
    private String role;

    @Min(value = 1, message = "Requests limit must be at least 1")
    private long requests;

    @Min(value = 1, message = "Window seconds must be at least 1")
    private long windowSeconds;
}
