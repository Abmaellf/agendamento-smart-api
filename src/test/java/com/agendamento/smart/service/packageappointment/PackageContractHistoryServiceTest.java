package com.agendamento.smart.service.packageappointment;

import com.agendamento.smart.controller.exception.DomainException;
import com.agendamento.smart.model.appointment.Appointment;
import com.agendamento.smart.model.appointment.AppointmentStatus;
import com.agendamento.smart.model.clinic.Clinic;
import com.agendamento.smart.model.packageappointment.PackageAppointmentContract;
import com.agendamento.smart.model.patient.Patient;
import com.agendamento.smart.model.serviceoffering.ServiceOffering;
import com.agendamento.smart.model.servicepackage.ServicePackageDefinition;
import com.agendamento.smart.model.unit.ClinicUnit;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.model.user.UserRole;
import com.agendamento.smart.repository.AppointmentRepository;
import com.agendamento.smart.repository.PackageAppointmentContractRepository;
import com.agendamento.smart.repository.PatientRepository;
import com.agendamento.smart.service.UnitScopeService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PackageContractHistoryServiceTest {
    @Mock private PackageAppointmentContractRepository contractRepository;
    @Mock private AppointmentRepository appointmentRepository;
    @Mock private PatientRepository patientRepository;
    @Mock private UnitScopeService unitScopeService;
    @InjectMocks private PackageContractHistoryService service;

    @Test
    void listUsesAuthorizedPatientAndStableDatabasePagination() {
        Fixture fixture = fixture();
        when(unitScopeService.allowedUnits(fixture.user)).thenReturn(List.of(fixture.unit));
        when(patientRepository.findByIdAndClinicIdWithUnits(fixture.patient.getId(), fixture.clinic.getId()))
                .thenReturn(Optional.of(fixture.patient));
        when(contractRepository.findByClinicIdAndPatientIdAndUnitIdIn(
                eq(fixture.clinic.getId()), eq(fixture.patient.getId()), eq(Set.of(fixture.unit.getId())), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(fixture.contract)));

        var page = service.findAll(fixture.user, fixture.patient.getId(), 1, 5);

        assertThat(page.content()).hasSize(1);
        assertThat(page.content().getFirst().description()).isEqualTo("10-PILATES-2-SEG E SEX-001");
        assertThat(page.content().getFirst().totalSessions()).isEqualTo(10);
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(contractRepository).findByClinicIdAndPatientIdAndUnitIdIn(
                eq(fixture.clinic.getId()), eq(fixture.patient.getId()), eq(Set.of(fixture.unit.getId())), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(1);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(5);
        assertThat(pageable.getValue().getSort().toString()).isEqualTo("createdAt: DESC,id: DESC");
    }

    @Test
    void listRejectsPatientOutsideTheClinicBeforeReadingContracts() {
        Fixture fixture = fixture();
        when(unitScopeService.allowedUnits(fixture.user)).thenReturn(List.of(fixture.unit));
        when(patientRepository.findByIdAndClinicIdWithUnits(fixture.patient.getId(), fixture.clinic.getId()))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.findAll(fixture.user, fixture.patient.getId(), 0, 5))
                .isInstanceOfSatisfying(DomainException.class,
                        error -> assertThat(error.getCode()).isEqualTo("TENANT_RESOURCE_NOT_FOUND"));
        verify(contractRepository, never()).findByClinicIdAndPatientIdAndUnitIdIn(any(), any(), any(), any());
    }

    @Test
    void detailUsesCurrentStatusesAndOriginalSequenceAfterReschedule() {
        Fixture fixture = fixture();
        var first = appointment(fixture, 1, "2026-12-29T15:00:00Z", AppointmentStatus.FINALIZADO);
        var second = appointment(fixture, 2, "2026-12-28T15:00:00Z", AppointmentStatus.CANCELADO);
        when(contractRepository.findByIdAndClinicId(fixture.contract.getId(), fixture.clinic.getId()))
                .thenReturn(Optional.of(fixture.contract));
        when(unitScopeService.allowedUnits(fixture.user)).thenReturn(List.of(fixture.unit));
        when(patientRepository.findByIdAndClinicIdWithUnits(fixture.patient.getId(), fixture.clinic.getId()))
                .thenReturn(Optional.of(fixture.patient));
        when(appointmentRepository.findAllByPackageContractIdOrderByStartsAtAsc(fixture.contract.getId()))
                .thenReturn(List.of(second, first));

        var detail = service.findById(fixture.user, fixture.contract.getId());

        assertThat(detail.appointments()).extracting(item -> item.sequence()).containsExactly(1, 2);
        assertThat(detail.appointments()).extracting(item -> item.status())
                .containsExactly(AppointmentStatus.FINALIZADO, AppointmentStatus.CANCELADO);
        assertThat(detail.appointments().getFirst().date().toString()).isEqualTo("2026-12-29");
        assertThat(detail.contract().description()).isEqualTo("10-PILATES-2-SEG E SEX-001");
    }

    @Test
    void detailKeepsHistoricalContractVisibleWhenPatientMovesBetweenAuthorizedUnits() {
        Fixture fixture = fixture();
        ClinicUnit newUnit = new ClinicUnit();
        newUnit.setId(UUID.randomUUID());
        newUnit.setClinic(fixture.clinic);
        fixture.patient.setUnits(new LinkedHashSet<>(Set.of(newUnit)));
        when(contractRepository.findByIdAndClinicId(fixture.contract.getId(), fixture.clinic.getId()))
                .thenReturn(Optional.of(fixture.contract));
        when(unitScopeService.allowedUnits(fixture.user)).thenReturn(List.of(fixture.unit, newUnit));
        when(patientRepository.findByIdAndClinicIdWithUnits(fixture.patient.getId(), fixture.clinic.getId()))
                .thenReturn(Optional.of(fixture.patient));
        when(appointmentRepository.findAllByPackageContractIdOrderByStartsAtAsc(fixture.contract.getId()))
                .thenReturn(List.of());

        var detail = service.findById(fixture.user, fixture.contract.getId());

        assertThat(detail.contract().id()).isEqualTo(fixture.contract.getId());
        assertThat(detail.appointments()).isEmpty();
    }

    @Test
    void detailRejectsAContractFromAnotherUnit() {
        Fixture fixture = fixture();
        ClinicUnit anotherUnit = new ClinicUnit();
        anotherUnit.setId(UUID.randomUUID());
        anotherUnit.setClinic(fixture.clinic);
        fixture.contract.setUnit(anotherUnit);
        when(contractRepository.findByIdAndClinicId(fixture.contract.getId(), fixture.clinic.getId()))
                .thenReturn(Optional.of(fixture.contract));
        when(unitScopeService.allowedUnits(fixture.user)).thenReturn(List.of(fixture.unit));
        when(patientRepository.findByIdAndClinicIdWithUnits(fixture.patient.getId(), fixture.clinic.getId()))
                .thenReturn(Optional.of(fixture.patient));

        assertThatThrownBy(() -> service.findById(fixture.user, fixture.contract.getId()))
                .isInstanceOfSatisfying(DomainException.class,
                        error -> assertThat(error.getCode()).isEqualTo("TENANT_RESOURCE_NOT_FOUND"));
        verify(appointmentRepository, never()).findAllByPackageContractIdOrderByStartsAtAsc(any());
    }

    private Fixture fixture() {
        Clinic clinic = Clinic.builder().id(UUID.randomUUID()).name("Clínica").build();
        ClinicUnit unit = new ClinicUnit();
        unit.setId(UUID.randomUUID());
        unit.setClinic(clinic);
        unit.setName("Matriz");
        unit.setTimeZone("America/Cuiaba");
        User user = User.builder().id(UUID.randomUUID()).clinic(clinic).clinicUnit(unit).role(UserRole.USER).build();
        Patient patient = new Patient();
        patient.setId(UUID.randomUUID());
        patient.setClinic(clinic);
        patient.setUnits(new LinkedHashSet<>(Set.of(unit)));
        ServiceOffering service = new ServiceOffering();
        service.setId(UUID.randomUUID());
        ServicePackageDefinition definition = new ServicePackageDefinition();
        definition.setId(UUID.randomUUID());
        PackageAppointmentContract contract = new PackageAppointmentContract();
        contract.setId(UUID.randomUUID());
        contract.setClinic(clinic);
        contract.setPatient(patient);
        contract.setUnit(unit);
        contract.setService(service);
        contract.setPackageDefinition(definition);
        contract.setCreatedAt(Instant.parse("2026-12-27T12:00:00Z"));
        contract.setSourceDescription("10-PILATES-2-SEG E SEX-001");
        contract.setTotalSessions(10);
        contract.setTotalPrice(new BigDecimal("450.00"));
        return new Fixture(clinic, unit, user, patient, contract);
    }

    private Appointment appointment(Fixture fixture, int sequence, String startsAt, AppointmentStatus status) {
        Appointment appointment = new Appointment();
        appointment.setId(UUID.randomUUID());
        appointment.setPackageContract(fixture.contract);
        appointment.setIdempotencyKey("pkg:" + fixture.contract.getId() + ":" + sequence);
        appointment.setStartsAt(Instant.parse(startsAt));
        appointment.setStatus(status);
        return appointment;
    }

    private record Fixture(Clinic clinic, ClinicUnit unit, User user, Patient patient,
                           PackageAppointmentContract contract) {}
}
