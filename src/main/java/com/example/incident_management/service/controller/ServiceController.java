package com.example.incident_management.service.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.example.incident_management.common.dto.ApiResponse;
import com.example.incident_management.service.dto.CreateServiceRequest;
import com.example.incident_management.service.dto.ServiceResponse;
import com.example.incident_management.service.service.ServiceManagementService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/services")
@RequiredArgsConstructor
public class ServiceController {
    private final ServiceManagementService serviceManagementService;

    @PostMapping
    public ResponseEntity<ApiResponse<ServiceResponse>> createService(@Valid @RequestBody CreateServiceRequest request) {
        ServiceResponse service = serviceManagementService.createService(request);

        return ResponseEntity.status(HttpStatus.CREATED).body(
            ApiResponse.<ServiceResponse>builder()
                        .success(true)
                        .message("Service created successfully!")
                        .data(service)
                        .build()
        );
    }

    @GetMapping
    public ResponseEntity<ApiResponse<List<ServiceResponse>>> getAllServices() {
        List<ServiceResponse> services = serviceManagementService.getAllServices();

        return ResponseEntity.ok(
                ApiResponse.<List<ServiceResponse>>builder()
                        .success(true)
                        .message("Services retrieved successfully!")
                        .data(services)
                        .build()
        );
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ServiceResponse>> getServiceById(@PathVariable UUID id) {
        ServiceResponse service = serviceManagementService.getServiceById(id);

        return ResponseEntity.ok(
                ApiResponse.<ServiceResponse>builder()
                        .success(true)
                        .message("Service retrieved successfully!")
                        .data(service)
                        .build()
        );
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<ServiceResponse>> updateService(
            @PathVariable UUID id,
            @Valid @RequestBody CreateServiceRequest request
    ) {
        ServiceResponse service = serviceManagementService.updateService(id, request);

        return ResponseEntity.ok(
                ApiResponse.<ServiceResponse>builder()
                        .success(true)
                        .message("Service updated successfully!")
                        .data(service)
                        .build()
        );
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> deleteService(@PathVariable UUID id) {
        serviceManagementService.deleteService(id);

        return ResponseEntity.ok(
                ApiResponse.<Void>builder()
                        .success(true)
                        .message("Service deleted successfully!")
                        .build()
        );
    }
}
