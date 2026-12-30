package com.agendamento.smart.dtos.packageappointment;

import java.util.List;

public record PackageContractDetailResponse(
        PackageContractSummaryResponse contract,
        List<PackageContractSessionResponse> appointments) {}
