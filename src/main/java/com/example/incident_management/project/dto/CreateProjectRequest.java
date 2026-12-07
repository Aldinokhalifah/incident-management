package com.example.incident_management.project.dto;

import lombok.NoArgsConstructor;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data @NoArgsConstructor
public class CreateProjectRequest {
    @NotBlank(message="Name is required")
    @Size(max = 256, message = "Name must not exceed 256 characters")
    private String name;

    @NotBlank(message="Description is required")
    private String description;
}
