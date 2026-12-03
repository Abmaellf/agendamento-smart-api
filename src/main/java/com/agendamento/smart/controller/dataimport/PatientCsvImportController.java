package com.agendamento.smart.controller.dataimport;

import com.agendamento.smart.dtos.dataimport.PatientCsvImportResponse;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.service.dataimport.PatientCsvImportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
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
public class PatientCsvImportController {
    private final PatientCsvImportService service;

    @PostMapping(value = "/patients", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public PatientCsvImportResponse importPatients(@RequestPart("file") MultipartFile file,
            @RequestParam UUID unitId, @AuthenticationPrincipal User user) {
        return service.importData(file, unitId, user);
    }
}
