package com.agendamento.smart.service;

import org.springframework.stereotype.Service;
import lombok.RequiredArgsConstructor;
import com.agendamento.smart.repository.PackageAppointmentContractRepository;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ServicePackageUsageService {
    private final PackageAppointmentContractRepository contracts;

    public boolean hasPackageAppointments(UUID servicePackageId) {
        return contracts.existsByPackageDefinitionId(servicePackageId);
    }
}
