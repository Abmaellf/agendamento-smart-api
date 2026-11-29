package com.agendamento.smart.controller.serviceoffering;

import com.agendamento.smart.dtos.PageResponseDTO;
import com.agendamento.smart.dtos.serviceoffering.ServiceOfferingRequest;
import com.agendamento.smart.dtos.serviceoffering.ServiceOfferingResponse;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.service.ServiceOfferingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/service-offerings")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class ServiceOfferingController {

    private final ServiceOfferingService service;

    @GetMapping
    public PageResponseDTO<ServiceOfferingResponse> findAll(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Integer durationMinutes,
            @RequestParam(required = false) Integer capacity,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return service.findAll(user, name, durationMinutes, capacity, page, size);
    }

    @GetMapping("/{id}")
    public ResponseEntity<ServiceOfferingResponse> findById(
            @AuthenticationPrincipal User user,
            @PathVariable UUID id) {
        return ResponseEntity.ok(service.findById(user, id));
    }

    @PostMapping
    public ResponseEntity<ServiceOfferingResponse> create(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody ServiceOfferingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(user, request));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ServiceOfferingResponse> update(
            @AuthenticationPrincipal User user,
            @PathVariable UUID id,
            @Valid @RequestBody ServiceOfferingRequest request) {
        return ResponseEntity.ok(service.update(user, id, request));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(
            @AuthenticationPrincipal User user,
            @PathVariable UUID id) {
        service.delete(user, id);
    }
}
