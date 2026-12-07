package com.example.incident_management.service.service;

import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

import com.example.incident_management.project.model.Project;
import com.example.incident_management.project.repository.ProjectRepository;
import com.example.incident_management.service.dto.ServiceResponse;
import com.example.incident_management.service.dto.CreateServiceRequest;
import com.example.incident_management.service.repository.ServiceRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ServiceManagementService {

    private final ServiceRepository serviceRepository;
    private final ProjectRepository projectRepository;

    private ServiceResponse toResponse(
        com.example.incident_management.service.model.Service service
    ) {
        return ServiceResponse.builder()
            .id(service.getId())
            .name(service.getName())
            .description(service.getDescription())
            .projectId(service.getProject().getId())
            .createdAt(service.getCreatedAt())
            .updatedAt(service.getUpdatedAt())
            .build();
    }

    public ServiceResponse createService(CreateServiceRequest request) {
        LocalDateTime now = LocalDateTime.now();

        Project project = projectRepository.findById(request.getProjectId())
            .orElseThrow(() -> new RuntimeException("Project not found!"));

        com.example.incident_management.service.model.Service service =
            new com.example.incident_management.service.model.Service();

        service.setName(request.getName());
        service.setDescription(request.getDescription());
        service.setProject(project);
        service.setCreatedAt(now);
        service.setUpdatedAt(now);

        var saved = serviceRepository.save(service);

        return toResponse(saved);
    }
}