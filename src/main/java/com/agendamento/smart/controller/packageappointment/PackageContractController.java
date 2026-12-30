package com.agendamento.smart.controller.packageappointment;

import com.agendamento.smart.dtos.PageResponseDTO;
import com.agendamento.smart.dtos.packageappointment.PackageContractDetailResponse;
import com.agendamento.smart.dtos.packageappointment.PackageContractSummaryResponse;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.service.packageappointment.PackageContractHistoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/package-contracts")
@RequiredArgsConstructor
public class PackageContractController {
    private final PackageContractHistoryService service;

    @GetMapping
    public PageResponseDTO<PackageContractSummaryResponse> findAll(
            @AuthenticationPrincipal User user,
            @RequestParam UUID patientId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return service.findAll(user, patientId, page, size);
    }

    @GetMapping("/{id}")
    public PackageContractDetailResponse findById(
            @AuthenticationPrincipal User user,
            @PathVariable UUID id) {
        return service.findById(user, id);
    }
}
