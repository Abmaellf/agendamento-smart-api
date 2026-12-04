package com.agendamento.smart.controller.platform;

import com.agendamento.smart.dtos.platform.PlatformClinicResponse;
import com.agendamento.smart.dtos.platform.UpdatePlatformClinicSettingsRequest;
import com.agendamento.smart.service.PlatformClinicSettingsService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api/platform/clinics")
@RequiredArgsConstructor
@PreAuthorize("hasRole('SUPER_ADMIN_GLOBAL')")
public class PlatformClinicSettingsController {
    private static final Set<String> ALLOWED_ORIGINS = Set.of(
            "https://agendamentos-smart.vercel.app", "https://compromiz.com.br",
            "http://localhost:3000", "http://localhost:5173");

    private final PlatformClinicSettingsService service;

    @GetMapping
    public List<PlatformClinicResponse> list(@RequestParam(required = false) String search) {
        return service.list(search);
    }

    @PatchMapping("/{clinicId}/settings")
    public PlatformClinicResponse update(
            @PathVariable UUID clinicId,
            @Valid @RequestBody UpdatePlatformClinicSettingsRequest request,
            HttpServletRequest servletRequest) {
        String origin = servletRequest.getHeader("Origin");
        if (origin == null || !ALLOWED_ORIGINS.contains(origin)) {
            throw new org.springframework.security.access.AccessDeniedException("Origem não autorizada");
        }
        return service.update(clinicId, request.maxActiveUsers());
    }
}
