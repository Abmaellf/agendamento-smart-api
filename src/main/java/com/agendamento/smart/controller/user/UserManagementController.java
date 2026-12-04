package com.agendamento.smart.controller.user;

import com.agendamento.smart.dtos.user.CreateManagedUserRequest;
import com.agendamento.smart.dtos.user.ManagedUserResponse;
import com.agendamento.smart.dtos.user.ManagedUsersResponse;
import com.agendamento.smart.dtos.user.UpdateManagedUserRequest;
import com.agendamento.smart.dtos.user.UpdateManagedUserStatusRequest;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.service.UserManagementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class UserManagementController {
    private final UserManagementService service;

    @GetMapping
    public ManagedUsersResponse list(@AuthenticationPrincipal User principal) {
        return service.list(principal);
    }

    @PostMapping
    public ResponseEntity<ManagedUserResponse> create(
            @AuthenticationPrincipal User principal,
            @Valid @RequestBody CreateManagedUserRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(principal, request));
    }

    @PatchMapping("/{id}")
    public ManagedUserResponse update(
            @AuthenticationPrincipal User principal,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateManagedUserRequest request) {
        return service.update(principal, id, request);
    }

    @PatchMapping("/{id}/status")
    public ManagedUserResponse setStatus(
            @AuthenticationPrincipal User principal,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateManagedUserStatusRequest request) {
        return service.setStatus(principal, id, request.active());
    }
}
