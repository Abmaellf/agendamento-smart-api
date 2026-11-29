package com.agendamento.smart.service.dataimport;

import java.math.BigDecimal;

public final class PatientAppointmentImportDefaults {

    public static final String SOURCE_SYSTEM = "ZENFISIO";
    public static final String SERVICE_NAME = "Atendimento importado";
    public static final int DURATION_MINUTES = 55;
    public static final BigDecimal PRICE = new BigDecimal("0.00");
    public static final int CAPACITY = 10;

    private PatientAppointmentImportDefaults() {
    }
}
