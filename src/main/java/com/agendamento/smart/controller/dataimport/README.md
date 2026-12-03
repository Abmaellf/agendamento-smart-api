# Endpoint de importação

## Contrato

`POST /api/imports/patients-appointments` recebe `multipart/form-data` e exige
`ROLE_ADMIN`. A parte `file` é obrigatória; `unitId`, `serviceId` e
`sourceSystem` são parâmetros opcionais. Clínica e autoria vêm exclusivamente
do usuário autenticado.

O arquivo deve ser `.xlsx`, ter no máximo 10 MB e 10.000 linhas não vazias na
primeira aba. Os cabeçalhos mínimos são `Status`, `Data`, `Hora Início` e
`Paciente`; acentos e capitalização não afetam o reconhecimento.

Uma configuração de lote inválida responde com erro HTTP antes do primeiro
commit. Linhas válidas são confirmadas individualmente e a resposta `200`
informa linhas vistas, pacientes/appointments criados ou reutilizados,
ignorados, defaults, avisos e erros por número de linha.

## Segurança

- anônimo ou `USER`: `403`;
- unidade/serviço de outra clínica: `404 TENANT_RESOURCE_NOT_FOUND`;
- arquivo ausente, incompatível, corrompido ou acima do limite:
  `400 IMPORT_FILE_INVALID`;
- o response não contém nomes de pacientes, CPF, contatos, células brutas,
  senha, token ou entidades JPA.

Os testes de contrato estão em
`PatientAppointmentImportControllerIntegrationTest` e usam XLSX sintético.

## Importação CSV de pacientes

`POST /api/imports/patients` recebe `file` CSV e `unitId` em multipart, exige `ADMIN` e retorna `fileName`, `rowsSeen`, `patients.created/reused`, `skipped` e `errors` por linha. Arquivo inválido retorna `400 IMPORT_FILE_INVALID`; unidade fora da clínica retorna `404 TENANT_RESOURCE_NOT_FOUND`. O endpoint não devolve nomes, códigos externos ou contatos.
