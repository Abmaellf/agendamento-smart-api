package com.agendamento.smart.controller.dataimport;

import com.agendamento.smart.dtos.dataimport.PatientAppointmentImportRequest;
import com.agendamento.smart.dtos.dataimport.PatientAppointmentImportResponse;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.service.dataimport.PatientAppointmentImportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/api/imports")
@RequiredArgsConstructor
public class PatientAppointmentImportController {

    private final PatientAppointmentImportService importService;

    @PostMapping(
            value = "/patients-appointments",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PatientAppointmentImportResponse> importPatientsAndAppointments(
            @RequestPart("file") MultipartFile file,
            @RequestParam(required = false) UUID unitId,
            @RequestParam(required = false) UUID serviceId,
            @RequestParam(required = false) String sourceSystem,
            @AuthenticationPrincipal User user) {
        PatientAppointmentImportRequest request = new PatientAppointmentImportRequest(
                file, unitId, serviceId, sourceSystem);
        return ResponseEntity.ok(importService.importData(request, user));
    }
}
