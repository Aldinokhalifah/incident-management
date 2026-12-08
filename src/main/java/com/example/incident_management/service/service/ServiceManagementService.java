package com.example.incident_management.service.service;

import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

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

    public List<ServiceResponse> getAllServices() {
        List<com.example.incident_management.service.model.Service> services = serviceRepository.findAll();

        List<ServiceResponse> responses = services.stream().map(this::toResponse).collect(Collectors.toList());

        return responses;
    }

    public ServiceResponse getServiceById(UUID id) {
        com.example.incident_management.service.model.Service service = serviceRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("Service not found!"));

        return toResponse(service);
    }

    public ServiceResponse updateService(UUID id, CreateServiceRequest request) {
        com.example.incident_management.service.model.Service service = serviceRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("Service not found!"));

        Project project = projectRepository.findById(request.getProjectId())
            .orElseThrow(() -> new RuntimeException("Project not found!"));

        service.setName(request.getName());
        service.setDescription(request.getDescription());
        service.setProject(project);
        service.setUpdatedAt(LocalDateTime.now());

        var saved = serviceRepository.save(service);

        return toResponse(saved);
    }

    public void deleteService(UUID id) {
        com.example.incident_management.service.model.Service service = serviceRepository.findById(id)
            .orElseThrow(() -> new RuntimeException("Service not found!"));

        serviceRepository.delete(service);
    }
}