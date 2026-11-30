# Tasks

## 1. Reconciliação de conclusão

- [x] 1.1 Confirmar que `ATENDENDO` e `FINALIZADO` já estão no enum e nas
  constraints do banco; manter a change sem migration e registrar a evidência.
  - Evidência: `AppointmentStatus.java`, `V008__create_table_scheduling.sql` e
    `V014__add_appointment_no_show_status.sql` já contêm os dois valores.
- [x] 1.2 Adicionar ao repository a contagem e a atualização condicional de
  `ATENDENDO` para `FINALIZADO` usando `startsAt <= now - 55 minutos`, com
  `updatedAt` e `version`; cobrir limite e idempotência.
  - Evidência: `AppointmentRepository.markElapsedAttendanceAsCompleted` usa
    predicado condicional, atualiza timestamp/versão e os testes de integração
    cobrem o limite e a repetição.
- [x] 1.3 Expor no service os métodos de contagem/reconciliação e integrar a
  regra ao `Clock` injetado; preservar a reconciliação de `FALTA` e os estados
  não elegíveis.
  - Evidência: `AppointmentService` calcula o cutoff com `Clock` e mantém os
    métodos existentes de falta.

## 2. Monitor e contrato

- [x] 2.1 Executar a reconciliação de conclusão na rodada agendada existente,
  mantendo o comando manual limitado a `ATENDENDO`/`CANCELADO`.
- [x] 2.2 Registrar contadores separados de falta e conclusão sem IDs,
  pacientes, tokens ou payloads; cobrir rodada bem-sucedida e falha recuperável.
- [x] 2.3 Atualizar READMEs do modelo/controller/service com a duração fixa de
  55 minutos, o status canônico e a ausência de endpoint manual de conclusão.
  - Evidência: READMEs de `model/appointment`, `controller/appointment`,
    `service/appointment` e `docs/API_APPOINTMENTS.md` foram atualizados.

## 3. Verificação integrada

- [x] 3.1 Executar testes direcionados de appointments e scheduler, incluindo
  antes/exatamente/depois de 55 minutos, preservação de estados e repetição.
- [x] 3.2 Executar `./mvnw clean verify` e `openspec validate
  iniciar-atendimento-e-finalizacao-automatica --strict`; registrar falhas
  preexistentes ou bloqueios de ambiente separadamente.
  - Evidência: `AppointmentStatusMonitorTest` passou, a integração de status
    passou com 22 testes e `./mvnw clean verify` passou com 106 testes; a
    validação estrita da change também passou.
