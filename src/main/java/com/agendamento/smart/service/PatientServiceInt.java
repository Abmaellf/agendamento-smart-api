package com.agendamento.smart.service;

import com.agendamento.smart.dtos.PageResponseDTO;
import com.agendamento.smart.dtos.patient.PatientRequestDTO;
import com.agendamento.smart.dtos.patient.PatientResponseDTO;
import com.agendamento.smart.dtos.patient.PatientStatusRequestDTO;
import com.agendamento.smart.dtos.patient.PatientUpdateDTO;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

import java.util.UUID;

public interface PatientServiceInt {

    PageResponseDTO<PatientResponseDTO> findAllPatient(
            Pageable pageable,
            String name,
            UUID unitId,
            String status,
            Authentication authentication);

    PatientResponseDTO findById(UUID id, Authentication authentication);

    PatientResponseDTO save(
            PatientRequestDTO dto,
            Authentication authentication);

    PatientResponseDTO update(
            UUID id,
            PatientUpdateDTO dto,
            Authentication authentication);

    PatientResponseDTO updateStatus(
            UUID id,
            PatientStatusRequestDTO dto,
            Authentication authentication);
}
