package com.example.incident_management.service.dto;

import java.time.LocalDateTime;
import java.util.UUID;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ServiceResponse {
    private UUID id;
    private String name;
    private String description;
    private UUID projectId;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
