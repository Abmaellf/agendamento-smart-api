package com.agendamento.smart.controller.patient;

import com.agendamento.smart.dtos.PageResponseDTO;
import com.agendamento.smart.dtos.patient.PatientRequestDTO;
import com.agendamento.smart.dtos.patient.PatientResponseDTO;
import com.agendamento.smart.dtos.patient.PatientStatusRequestDTO;
import com.agendamento.smart.dtos.patient.PatientUpdateDTO;
import com.agendamento.smart.service.PatientServiceInt;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/patient")
@RequiredArgsConstructor
public class PatientController {

    private final PatientServiceInt patientService;

    @GetMapping("/list")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public ResponseEntity<PageResponseDTO<PatientResponseDTO>> findAllPatient(
            @PageableDefault(
                    size = 5,
                    sort = "code",
                    direction = Sort.Direction.ASC)
            Pageable pageable,
            @RequestParam(required = false) String name,
            @RequestParam(required = false) java.util.UUID unitId,
            @RequestParam(required = false) String status,
            Authentication authentication) {
        PageResponseDTO<PatientResponseDTO> response =
                patientService.findAllPatient(
                        pageable,
                        name,
                        unitId,
                        status,
                        authentication);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public ResponseEntity<PatientResponseDTO> findById(
            @PathVariable java.util.UUID id,
            Authentication authentication) {
        return ResponseEntity.ok(patientService.findById(id, authentication));
    }

    @PostMapping("/save")
    @PreAuthorize("hasAnyRole('ADMIN', 'USER')")
    public ResponseEntity<PatientResponseDTO> savePatient(
            @RequestBody @Valid PatientRequestDTO dto,
            Authentication authentication) {
        PatientResponseDTO response = patientService.save(dto, authentication);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PatientResponseDTO> update(
            @PathVariable java.util.UUID id,
            @RequestBody @Valid PatientUpdateDTO dto,
            Authentication authentication) {
        return ResponseEntity.ok(patientService.update(id, dto, authentication));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<PatientResponseDTO> updateStatus(
            @PathVariable java.util.UUID id,
            @RequestBody @Valid PatientStatusRequestDTO dto,
            Authentication authentication) {
        return ResponseEntity.ok(
                patientService.updateStatus(id, dto, authentication));
    }
}
