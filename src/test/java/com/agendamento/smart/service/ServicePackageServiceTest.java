package com.agendamento.smart.service;

import com.agendamento.smart.controller.exception.DomainException;
import com.agendamento.smart.dtos.servicepackage.ServicePackageRequest;
import com.agendamento.smart.model.clinic.Clinic;
import com.agendamento.smart.model.unit.ClinicUnit;
import com.agendamento.smart.model.servicepackage.PackageWeekDay;
import com.agendamento.smart.model.servicepackage.ServicePackageDefinition;
import com.agendamento.smart.model.serviceoffering.ServiceOffering;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.model.user.UserRole;
import com.agendamento.smart.repository.ServiceOfferingRepository;
import com.agendamento.smart.repository.ClinicRepository;
import com.agendamento.smart.repository.ServicePackageRepository;
import com.agendamento.smart.repository.UnitRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.data.domain.Page;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.ArgumentCaptor;
import org.springframework.jdbc.core.JdbcTemplate;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ServicePackageServiceTest {

    @Mock private ServicePackageRepository packageRepository;
    @Mock private UnitRepository unitRepository;
    @Mock private ServiceOfferingRepository serviceRepository;
    @Mock private ServicePackageUsageService usageService;
    @Mock private UnitScopeService unitScopeService;
    @Mock private ClinicRepository clinicRepository;
    @Mock private JdbcTemplate jdbc;
    @Spy private ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
    @InjectMocks private ServicePackageService service;

    @Test
    void rejectsRepeatedWeekDaysBeforePersistingPackage() {
        User admin = admin();
        ServicePackageRequest request = new ServicePackageRequest("Pacote", null, UUID.randomUUID(), UUID.randomUUID(),
                10, new BigDecimal("400.00"), List.of(PackageWeekDay.MONDAY, PackageWeekDay.MONDAY), true);

        assertThatThrownBy(() -> service.create(admin, request))
                .isInstanceOfSatisfying(DomainException.class,
                        exception -> assertThat(exception.getCode()).isEqualTo("PACKAGE_VALIDATION_ERROR"));
        verify(packageRepository, never()).saveAndFlush(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void createsCanonicalDescriptionAndDefaultsToLockedDays() {
        User admin = admin();
        ClinicUnit source = unit(admin.getClinic(), "Matriz");
        source.setCode("001");
        ServiceOffering offering = new ServiceOffering();
        offering.setId(UUID.randomUUID());
        offering.setName("Fisioterapia");
        when(unitRepository.findByIdAndClinicId(source.getId(), admin.getClinic().getId()))
                .thenReturn(Optional.of(source));
        when(serviceRepository.findByIdAndClinicId(offering.getId(), admin.getClinic().getId()))
                .thenReturn(Optional.of(offering));
        when(packageRepository.saveAndFlush(org.mockito.ArgumentMatchers.any()))
                .thenAnswer(invocation -> invocation.getArgument(0));
        ServicePackageRequest request = new ServicePackageRequest("nome livre", "descrição livre",
                source.getId(), offering.getId(), 10, new BigDecimal("400.00"),
                List.of(PackageWeekDay.MONDAY, PackageWeekDay.FRIDAY), true);

        var result = service.create(admin, request);

        assertThat(result.description()).isEqualTo("10-FISIOTERAPIA-2-SEG E SEX-001");
        assertThat(result.name()).isEqualTo(result.description());
        assertThat(result.unitCode()).isEqualTo("001");
        assertThat(result.allowWeekDayEdit()).isFalse();
        offering.setName("Avaliação física");
        assertThat(service.create(admin, request).description())
                .isEqualTo("10-AVALIAÇÃO FÍSICA-2-SEG E SEX-001");
    }

    @Test
    void rejectsWeekendAndSessionsBelowFrequency() {
        User admin = admin();
        UUID unitId = UUID.randomUUID();
        UUID serviceId = UUID.randomUUID();
        var weekend = new ServicePackageRequest(null, null, unitId, serviceId, 10,
                new BigDecimal("10.00"), List.of(PackageWeekDay.SUNDAY), true);
        var insufficient = new ServicePackageRequest(null, null, unitId, serviceId, 1,
                new BigDecimal("10.00"), List.of(PackageWeekDay.MONDAY, PackageWeekDay.FRIDAY), true);

        assertThatThrownBy(() -> service.create(admin, weekend))
                .isInstanceOfSatisfying(DomainException.class,
                        exception -> assertThat(exception.getCode()).isEqualTo("PACKAGE_VALIDATION_ERROR"));
        assertThatThrownBy(() -> service.create(admin, insufficient))
                .isInstanceOfSatisfying(DomainException.class,
                        exception -> assertThat(exception.getCode()).isEqualTo("PACKAGE_VALIDATION_ERROR"));
        verify(packageRepository, never()).saveAndFlush(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void refusesMovingAnExistingPackageToAnotherUnit() {
        User admin = admin();
        ClinicUnit source = unit(admin.getClinic(), "Matriz");
        UUID packageId = UUID.randomUUID();
        ServicePackageDefinition definition = new ServicePackageDefinition();
        definition.setId(packageId);
        definition.setUnit(source);
        when(packageRepository.findByIdAndClinicId(packageId, admin.getClinic().getId()))
                .thenReturn(Optional.of(definition));
        ServicePackageRequest request = new ServicePackageRequest(null, null, UUID.randomUUID(),
                UUID.randomUUID(), 10, BigDecimal.TEN, List.of(PackageWeekDay.MONDAY), true);

        assertThatThrownBy(() -> service.update(admin, packageId, request))
                .isInstanceOfSatisfying(DomainException.class,
                        exception -> assertThat(exception.getCode()).isEqualTo("PACKAGE_VALIDATION_ERROR"));
        verify(packageRepository, never()).saveAndFlush(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void replicationRetriesReturnSameIdsAndRejectChangedPayload() {
        User admin = admin();
        ClinicUnit source = unit(admin.getClinic(), "Matriz");
        source.setCode("001");
        ClinicUnit target = unit(admin.getClinic(), "Filial");
        target.setCode("002");
        ServiceOffering offering = new ServiceOffering();
        offering.setId(UUID.randomUUID());
        offering.setName("Pilates");
        ServicePackageRequest request = new ServicePackageRequest(null, null, source.getId(),
                offering.getId(), 10, new BigDecimal("200.00"),
                List.of(PackageWeekDay.MONDAY, PackageWeekDay.FRIDAY), true,
                false, List.of(target.getId()));
        when(unitRepository.findAllByClinicIdAndIdIn(admin.getClinic().getId(), List.of(target.getId())))
                .thenReturn(List.of(target));
        when(unitRepository.findByIdAndClinicId(source.getId(), admin.getClinic().getId()))
                .thenReturn(Optional.of(source));
        when(serviceRepository.findByIdAndClinicId(offering.getId(), admin.getClinic().getId()))
                .thenReturn(Optional.of(offering));
        when(clinicRepository.findByIdForUpdate(admin.getClinic().getId()))
                .thenReturn(Optional.of(admin.getClinic()));
        when(packageRepository.saveAndFlush(org.mockito.ArgumentMatchers.any()))
                .thenAnswer(invocation -> {
                    ServicePackageDefinition item = invocation.getArgument(0);
                    item.setId(UUID.randomUUID());
                    return item;
                });

        var first = service.create(admin, request, "key");
        assertThat(first.replicatedPackages()).hasSize(1);
        assertThat(first.replicatedPackages().getFirst().unitCode()).isEqualTo("002");
        assertThat(first.replicatedPackages().getFirst().description()).isEqualTo("10-PILATES-2-SEG E SEX-002");
        ArgumentCaptor<String> hash = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
        verify(jdbc).update(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.eq(admin.getClinic().getId()),
                org.mockito.ArgumentMatchers.eq("key"), org.mockito.ArgumentMatchers.eq(admin.getId()),
                hash.capture(), json.capture());
        when(jdbc.queryForList(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.eq(admin.getClinic().getId()),
                org.mockito.ArgumentMatchers.eq("key")))
                .thenReturn(List.of(Map.of("created_by", admin.getId(), "payload_hash", hash.getValue(),
                        "result_json", json.getValue())));

        var repeated = service.create(admin, request, "key");
        assertThat(repeated.id()).isEqualTo(first.id());
        assertThat(repeated.replicatedPackages().getFirst().id())
                .isEqualTo(first.replicatedPackages().getFirst().id());
        ServicePackageRequest changed = new ServicePackageRequest(null, null, source.getId(),
                offering.getId(), 11, new BigDecimal("200.00"), request.weekDays(), true,
                false, request.replicateToUnitIds());
        assertThatThrownBy(() -> service.create(admin, changed, "key"))
                .isInstanceOfSatisfying(DomainException.class,
                        exception -> assertThat(exception.getCode()).isEqualTo("PACKAGE_IDEMPOTENCY_CONFLICT"));
        verify(packageRepository, org.mockito.Mockito.times(2))
                .saveAndFlush(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void refusesStatusChangeWhenFuturePackageAppointmentRelationReportsUsage() {
        User admin = admin();
        UUID packageId = UUID.randomUUID();
        ServicePackageDefinition definition = new ServicePackageDefinition();
        definition.setId(packageId);
        when(packageRepository.findByIdAndClinicId(packageId, admin.getClinic().getId())).thenReturn(Optional.of(definition));
        when(usageService.hasPackageAppointments(packageId)).thenReturn(true);

        assertThatThrownBy(() -> service.updateStatus(admin, packageId, false))
                .isInstanceOfSatisfying(DomainException.class, exception -> {
                    assertThat(exception.getCode()).isEqualTo("PACKAGE_IMMUTABLE");
                    assertThat(exception.getStatus().value()).isEqualTo(409);
                });
        verify(packageRepository, never()).saveAndFlush(definition);
    }

    @Test
    void basicListingRejectsAUnitOutsideItsSessionScope() {
        Clinic clinic = Clinic.builder().id(UUID.randomUUID()).name("Clínica").build();
        ClinicUnit ownUnit = unit(clinic, "Matriz");
        ClinicUnit foreignUnit = unit(clinic, "Filial");
        User basic = User.builder()
                .clinic(clinic)
                .clinicUnit(ownUnit)
                .role(UserRole.USER)
                .build();
        when(unitScopeService.requireSingleAllowedUnitId(basic)).thenReturn(ownUnit.getId());

        assertThatThrownBy(() -> service.findAll(
                basic, foreignUnit.getId(), null, true, null, null, 0, 10))
                .isInstanceOfSatisfying(DomainException.class,
                        exception -> assertThat(exception.getCode()).isEqualTo("TENANT_RESOURCE_NOT_FOUND"));
        verify(packageRepository, never()).findPageByClinicIdAndFilters(
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void rejectsInvalidPaginationBeforeQueryingPackages() {
        User admin = admin();

        assertThatThrownBy(() -> service.findAll(admin, null, null, null, null, null, -1, 10))
                .isInstanceOfSatisfying(DomainException.class, exception -> {
                    assertThat(exception.getCode()).isEqualTo("PACKAGE_PAGINATION_ERROR");
                    assertThat(exception.getStatus().value()).isEqualTo(400);
                });
        assertThatThrownBy(() -> service.findAll(admin, null, null, null, null, null, 0, 101))
                .isInstanceOf(DomainException.class);
        verify(packageRepository, never()).findPageByClinicIdAndFilters(
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any());
    }

    @Test
    void basicListingForcesAuthorizedUnitAndActiveFilterBeforePageQuery() {
        Clinic clinic = Clinic.builder().id(UUID.randomUUID()).name("Clínica").build();
        ClinicUnit ownUnit = unit(clinic, "Matriz");
        User basic = User.builder().clinic(clinic).clinicUnit(ownUnit).role(UserRole.USER).build();
        when(unitScopeService.requireSingleAllowedUnitId(basic)).thenReturn(ownUnit.getId());
        when(packageRepository.findEligiblePageForUnit(
                org.mockito.ArgumentMatchers.eq(clinic.getId()),
                org.mockito.ArgumentMatchers.eq(ownUnit.getId()),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.eq(PackageWeekDay.SATURDAY),
                org.mockito.ArgumentMatchers.eq(PackageWeekDay.SUNDAY),
                org.mockito.ArgumentMatchers.any()))
                .thenReturn(Page.empty());

        service.findAll(basic, null, null, false, null, " ", 0, 10);

        verify(packageRepository).findEligiblePageForUnit(
                org.mockito.ArgumentMatchers.eq(clinic.getId()),
                org.mockito.ArgumentMatchers.eq(ownUnit.getId()),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.isNull(),
                org.mockito.ArgumentMatchers.eq(PackageWeekDay.SATURDAY),
                org.mockito.ArgumentMatchers.eq(PackageWeekDay.SUNDAY),
                org.mockito.ArgumentMatchers.any());
    }

    private ClinicUnit unit(Clinic clinic, String name) {
        ClinicUnit unit = new ClinicUnit();
        unit.setId(UUID.randomUUID());
        unit.setClinic(clinic);
        unit.setTenantId(clinic.getId());
        unit.setName(name);
        unit.setTimeZone("America/Cuiaba");
        return unit;
    }

    private User admin() {
        Clinic clinic = Clinic.builder().id(UUID.randomUUID()).name("Clínica").build();
        return User.builder().id(UUID.randomUUID()).clinic(clinic).role(UserRole.ADMIN).build();
    }
}
