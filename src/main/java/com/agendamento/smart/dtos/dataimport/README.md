# DTOs da importação

## Entrada

`PatientAppointmentImportRequest` agrupa o `MultipartFile` e os parâmetros
opcionais `unitId`, `serviceId` e `sourceSystem`. Ele é montado pelo controller;
nenhum `clinicId` ou `tenantId` enviado pelo cliente é aceito como autoridade.

## Saída

`PatientAppointmentImportResponse` expõe somente:

- nome do arquivo e namespace da fonte;
- número de linhas vistas e ignoradas;
- contadores de pacientes e appointments criados/reutilizados;
- IDs e valores dos defaults usados;
- issues com `row`, `code` e mensagem curta.

`ImportIssueCodes` centraliza códigos próprios do parser/importador. Códigos de
conflito da agenda (`PATIENT_APPOINTMENT_CONFLICT`,
`PROFESSIONAL_APPOINTMENT_CONFLICT` e `SERVICE_CAPACITY_EXCEEDED`) são
preservados; `PATIENT_REFERENCE_NAME_MISMATCH` impede a reutilização silenciosa
de um ID de origem para outro nome. DTOs não retornam entidades JPA nem dados
pessoais das células.
