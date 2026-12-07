package com.example.incident_management.service.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateServiceRequest {
    @NotBlank(message="Name is required")
    @Size(max = 256, message = "Name must not exceed 256 characters")
    private String name;

    @NotBlank(message="Description is required")
    private String description;

    @NotNull
    private UUID projectId;

}
