# Implementação da change 'iniciar-atendimento-e-finalizacao-automatica' — back-end

## 1. Identificação do documento

| Campo | Valor |
| --- | --- |
| Repositório | api-agendamento-smart-api/agendamento-smart-api |
| Camada | API Spring Boot/Java, persistência JPA e monitor agendado |
| Change | iniciar-atendimento-e-finalizacao-automatica |
| Data do registro | 30/11/2026 |
| Status | Implementação concluída e validada |
| Regra central | ATENDENDO -> FINALIZADO quando startsAt + 55 minutos <= agora |
| Migration | Não criada; os dois valores já existiam no enum e na constraint |

Este documento registra a implementação completa da mudança posterior de status.
Ele descreve o que foi alterado no repository, service, monitor, testes e
documentação, além do que permaneceu intencionalmente igual no endpoint HTTP.

A regra de negócio é autoritativa no back-end:

1. o front-end inicia o atendimento com ATENDENDO;
2. a API valida a transição e persiste o status;
3. o monitor periódico calcula o limite absoluto;
4. o repository altera somente registros ainda ATENDENDO;
5. o status passa para FINALIZADO;
6. consultas posteriores retornam FINALIZADO;
7. o front-end apresenta FINALIZADO como Atendida.

O back-end não cria EM_ATENDIMENTO. Em atendimento é o rótulo de apresentação
do front-end para o valor técnico ATENDENDO.

## 2. Escopo

### Incluído

- Constante de duração fixa de 55 minutos no AppointmentService.
- Cálculo do cutoff a partir de um Clock injetado.
- Contagem de candidatos à finalização.
- Atualização condicional ATENDENDO -> FINALIZADO.
- Atualização de updatedAt e incremento de version na mesma operação.
- Execução da reconciliação na rodada existente do monitor.
- Contadores separados para faltas e finalizações.
- Logs operacionais sem paciente, token, payload ou ID pessoal.
- Preservação dos estados AGENDADO, FALTA, CANCELADO e FINALIZADO.
- Proteção contra repetição da rodada e concorrência.
- Rejeição de FINALIZADO como comando manual.
- Testes de fronteira temporal, idempotência, preservação e log.
- Atualização dos READMEs de model, controller, service e documentação de API.

### Não incluído

- Não foi criado enum EM_ATENDIMENTO.
- Não foi criada migration.
- Não foi criado endpoint manual de conclusão.
- Não foi criada fila, evento, auditoria ou notificação.
- Não foi alterado o intervalo padrão do scheduler.
- Não foi alterada a regra de FALTA após dez minutos.
- Não foi alterada a duração cadastrada do serviço.
- Não foi alterada a duração do agendamento por pacote.
- Não foi criado timer no navegador.
- Não foi feito deploy.

## 3. Estado técnico e estado visual

| Camada | Antes | Depois |
| --- | --- | --- |
| Enum Java | Já continha ATENDENDO e FINALIZADO. | Continua igual. |
| Constraint SQL | Já aceitava ATENDENDO e FINALIZADO. | Continua igual; nenhuma migration. |
| PATCH manual | Aceitava ATENDENDO ou CANCELADO. | Continua aceitando somente esses comandos. |
| Monitor | Reconciliava somente AGENDADO vencido para FALTA. | Reconciliará também ATENDENDO vencido para FINALIZADO. |
| Duração | Não havia regra automática para conclusão. | Regra fixa de 55 minutos desde startsAt. |
| Logs | candidates e updated para faltas. | candidates/updated e completionCandidates/completionUpdated. |
| Front-end | Rótulo anterior do status em andamento. | ATENDENDO é apresentado como Em atendimento. |
| Conclusão | Atendimento iniciado permanecia em andamento. | API retorna FINALIZADO após a próxima rodada elegível. |

## 4. Linha do tempo do fluxo

~~~text
T0: startsAt
    status = AGENDADO

T1: ação manual no modal
    PATCH /api/appointments/{id}/status
    body = { "status": "ATENDENDO" }

T2: resposta confirmada
    status persistido = ATENDENDO
    front-end exibe Em atendimento

T0 + 55 minutos
    cutoff = now - 55 minutos
    startsAt <= cutoff
    status ATENDENDO é elegível

Próxima rodada do monitor
    repository atualiza ATENDENDO -> FINALIZADO
    updatedAt = CURRENT_TIMESTAMP
    version = version + 1

Consulta posterior
    response.status = FINALIZADO
    front-end exibe Atendida
~~~

A conclusão ocorre na próxima execução do monitor após o limite, não
necessariamente no exato segundo em que completam 55 minutos. O intervalo
padrão existente é de 60 segundos e continua configurável.

## 5. Artefatos OpenSpec

A implementação foi guiada por:

- openspec/changes/iniciar-atendimento-e-finalizacao-automatica/proposal.md;
- openspec/changes/iniciar-atendimento-e-finalizacao-automatica/design.md;
- openspec/changes/iniciar-atendimento-e-finalizacao-automatica/specs/appointments/spec.md;
- openspec/changes/iniciar-atendimento-e-finalizacao-automatica/tasks.md.

Requisitos principais:

- concluir quando startsAt + 55 minutos <= agora;
- manter ATENDENDO antes do limite;
- ignorar estados não elegíveis;
- atualizar somente registros ainda ATENDENDO;
- permitir repetição sem nova transição efetiva;
- registrar contadores sem dados pessoais;
- manter FINALIZADO fora dos comandos manuais.

Validação executada:

~~~bash
openspec validate iniciar-atendimento-e-finalizacao-automatica --strict
~~~

Resultado registrado: change válida.

## 6. Evidência de que não há migration

### 6.1 Enum anterior e atual

O enum já era:

~~~java
package com.agendamento.smart.model.appointment;

public enum AppointmentStatus {
    AGENDADO,
    ATENDENDO,
    CANCELADO,
    FALTA,
    FINALIZADO
}
~~~

Como era:

- ATENDENDO já representava o atendimento iniciado;
- FINALIZADO já representava o atendimento concluído;
- não havia necessidade de alterar o tipo Java.

Como está:

- o enum permanece exatamente igual;
- apenas a rotina automática passou a usar FINALIZADO;
- o front-end traduz ATENDENDO para Em atendimento e FINALIZADO para Atendida.

### 6.2 Constraint persistida

A migration existente V014 já contém:

~~~sql
ALTER TABLE APPOINTMENT
    DROP CONSTRAINT chk_appointment_status;

ALTER TABLE APPOINTMENT
    ADD CONSTRAINT chk_appointment_status
        CHECK (status IN (
            'AGENDADO',
            'ATENDENDO',
            'CANCELADO',
            'FALTA',
            'FINALIZADO'
        ));

CREATE INDEX idx_appointment_status_start
    ON APPOINTMENT (status, starts_at);
~~~

O índice status/start é compatível com a busca dos candidatos por status e
instante. Como a transição usa valores já aceitos, criar outra migration seria
desnecessário e arriscaria alterar a história do schema.

## 7. Implementação passo a passo no back-end

### 7.1 Preservar o endpoint manual

O controller continua expondo:

~~~java
@PatchMapping("/{id}/status")
public ResponseEntity<AppointmentResponse> updateStatus(
        @PathVariable UUID id,
        @Valid @RequestBody AppointmentStatusRequest request,
        @AuthenticationPrincipal User user) {
    return ResponseEntity.ok(service.updateStatus(id, request.status(), user));
}
~~~

O DTO continua:

~~~java
public record AppointmentStatusRequest(
        @NotNull AppointmentStatus status) {
}
~~~

Como era:

- o endpoint recebia o enum inteiro no DTO;
- o service permitia somente ATENDENDO ou CANCELADO como comandos manuais;
- FINALIZADO não era permitido pelo PATCH.

Como está:

- o controller e o DTO continuam iguais;
- FINALIZADO continua reservado ao monitor;
- o front continua enviando ATENDENDO para iniciar;
- a conclusão automática não depende de request do navegador.

Essa escolha impede que um cliente declare manualmente que o atendimento
terminou antes dos 55 minutos.

### 7.2 Validar a transição manual no service

O método de status manual permanece restritivo:

~~~java
@Transactional(noRollbackFor = AppointmentNoShowDeadlineException.class)
public AppointmentResponse updateStatus(
        UUID id,
        AppointmentStatus requestedStatus,
        User user) {
    if (requestedStatus != AppointmentStatus.ATENDENDO
            && requestedStatus != AppointmentStatus.CANCELADO) {
        throw invalidStatusTransition();
    }

    Appointment appointment = appointmentRepository
            .findByIdAndClinicIdForUpdate(
                    id, user.getClinic().getId())
            .orElseThrow(DomainException::tenantResourceNotFound);

    requireUserUnit(user, appointment.getUnit().getId());
    requireClinicReadable(appointment.getClinic());
    requireUnitReadable(appointment.getUnit());

    if (appointment.getStatus() != AppointmentStatus.AGENDADO) {
        throw invalidStatusTransition();
    }

    if (isNoShowDue(appointment, clock.instant())) {
        appointment.setStatus(AppointmentStatus.FALTA);
        appointmentRepository.saveAndFlush(appointment);
        throw new AppointmentNoShowDeadlineException();
    }

    appointment.setStatus(requestedStatus);
    return toResponse(appointmentRepository.saveAndFlush(appointment));
}
~~~

O método confirma:

1. somente ATENDENDO e CANCELADO são comandos manuais;
2. o appointment é buscado dentro da clínica do usuário;
3. a unidade do usuário é validada;
4. clínica e unidade precisam estar legíveis;
5. somente AGENDADO pode receber o comando;
6. a regra de no-show é aplicada antes de iniciar;
7. ATENDENDO é persistido somente após todas as validações;
8. FINALIZADO não pode ser enviado pelo cliente.

### 7.3 Estado anterior do monitor

Antes da change, o monitor fazia apenas:

~~~java
try {
    long candidates =
            appointmentService.countOverdueAppointments(startedAt);
    int updated =
            appointmentService.reconcileOverdueAppointments(startedAt);

    log.info(
            "appointment_status_monitor runId={} startedAt={} "
                    + "durationMs={} candidates={} updated={}",
            runId,
            startedAt,
            (System.nanoTime() - startedNanos) / 1_000_000,
            candidates,
            updated);
} catch (Exception exception) {
    log.error(
            "appointment_status_monitor runId={} startedAt={} "
                    + "durationMs={} errorType={}",
            runId,
            startedAt,
            (System.nanoTime() - startedNanos) / 1_000_000,
            exception.getClass().getSimpleName());
}
~~~

Esse fluxo marcava AGENDADO vencido como FALTA, mas não tinha uma segunda
reconciliação para atendimentos já iniciados.

### 7.4 Estado atual do monitor

A rodada existente agora executa as duas reconciliações:

~~~java
try {
    long candidates =
            appointmentService.countOverdueAppointments(startedAt);
    int updated =
            appointmentService.reconcileOverdueAppointments(startedAt);

    long completionCandidates =
            appointmentService.countCompletedAppointments(startedAt);
    int completionUpdated =
            appointmentService.reconcileCompletedAppointments(startedAt);

    log.info(
            "appointment_status_monitor runId={} startedAt={} "
                    + "durationMs={} candidates={} updated={} "
                    + "completionCandidates={} completionUpdated={}",
            runId,
            startedAt,
            (System.nanoTime() - startedNanos) / 1_000_000,
            candidates,
            updated,
            completionCandidates,
            completionUpdated);
} catch (Exception exception) {
    log.error(
            "appointment_status_monitor runId={} startedAt={} "
                    + "durationMs={} errorType={}",
            runId,
            startedAt,
            (System.nanoTime() - startedNanos) / 1_000_000,
            exception.getClass().getSimpleName());
}
~~~

A ordem é deliberada:

1. conta candidatos à FALTA;
2. atualiza candidatos à FALTA;
3. conta candidatos à conclusão;
4. atualiza candidatos à conclusão;
5. registra contadores separados.

A mesma rodada continua tratando os dois prazos, sem criar outro scheduler.

### 7.5 Configuração do monitor

O componente permanece condicionado à propriedade:

~~~java
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(
        name = "appointments.status-monitor.enabled",
        havingValue = "true",
        matchIfMissing = true)
public class AppointmentStatusMonitor {
~~~

O scheduler permanece:

~~~java
@Scheduled(
        fixedDelayString = "${appointments.status-monitor.fixed-delay-ms:60000}",
        initialDelayString = "${appointments.status-monitor.initial-delay-ms:10000}")
public void reconcileOverdueAppointments() {
    ...
}
~~~

Parâmetros:

| Propriedade | Padrão | Efeito |
| --- | --- | --- |
| appointments.status-monitor.enabled | true, se ausente | Liga/desliga o monitor. |
| appointments.status-monitor.initial-delay-ms | 10000 | Espera inicial de 10 segundos. |
| appointments.status-monitor.fixed-delay-ms | 60000 | Espera 60 segundos após o término de cada rodada. |

A aplicação precisa manter scheduling habilitado:

~~~java
@SpringBootApplication
@EnableJpaAuditing
@EnableScheduling
public class AgendaSmartApplication {
    ...
}
~~~

O Clock da aplicação continua em UTC:

~~~java
@Bean
public Clock appointmentClock() {
    return Clock.systemUTC();
}
~~~

Isso faz com que a regra temporal seja calculada com um instante absoluto e
permite substituir o relógio nos testes.

### 7.6 Nova duração no AppointmentService

#### Código anterior

~~~java
private static final Duration NO_SHOW_GRACE_PERIOD =
        Duration.ofMinutes(10);
~~~

O service tinha somente o prazo de no-show.

#### Código atual

~~~java
private static final Duration NO_SHOW_GRACE_PERIOD =
        Duration.ofMinutes(10);
private static final Duration ATTENDANCE_DURATION =
        Duration.ofMinutes(55);
~~~

A constante evita espalhar o número 55 por queries, testes e métodos. A regra
fica explícita e pode ser alterada por uma nova decisão de domínio, caso um
futuro requisito torne a duração configurável.

### 7.7 Novos métodos de reconciliação

Foram adicionados:

~~~java
@Transactional
public int reconcileCompletedAppointments(Instant now) {
    return appointmentRepository.markElapsedAttendanceAsCompleted(
            AppointmentStatus.ATENDENDO,
            AppointmentStatus.FINALIZADO,
            attendanceCutoff(now));
}

@Transactional(readOnly = true)
public long countCompletedAppointments(Instant now) {
    return appointmentRepository.countByStatusAndStartsAtLessThanEqual(
            AppointmentStatus.ATENDENDO,
            attendanceCutoff(now));
}
~~~

Esses métodos recebem now como parâmetro em vez de consultar diretamente o
relógio. O monitor passa o mesmo instante capturado no início da rodada para a
contagem e a atualização. Isso garante que ambas as operações usem o mesmo
cutoff lógico.

O cálculo é isolado:

~~~java
private Instant attendanceCutoff(Instant now) {
    return now.minus(ATTENDANCE_DURATION);
}
~~~

Para now = 08:00, o cutoff é 07:05. Um registro ATENDENDO com startsAt em
07:05 é elegível; um registro em 07:05:01 ainda não é.

## 8. Implementação no repository

### 8.1 Query anterior para faltas

O repository já possuía uma atualização em massa condicional:

~~~java
@Modifying
@Query("""
        update Appointment appointment
           set appointment.status = :targetStatus,
               appointment.updatedAt = CURRENT_TIMESTAMP,
               appointment.version = appointment.version + 1
         where appointment.status = :currentStatus
           and appointment.startsAt <= :cutoff
        """)
int markOverdueAsNoShow(
        @Param("currentStatus") AppointmentStatus currentStatus,
        @Param("targetStatus") AppointmentStatus targetStatus,
        @Param("cutoff") Instant cutoff);
~~~

Essa operação era usada com:

~~~text
AppointmentStatus.AGENDADO
AppointmentStatus.FALTA
cutoff = now - 10 minutos
~~~

### 8.2 Query atual para conclusão

A nova operação segue o mesmo padrão:

~~~java
@Modifying
@Query("""
        update Appointment appointment
           set appointment.status = :targetStatus,
               appointment.updatedAt = CURRENT_TIMESTAMP,
               appointment.version = appointment.version + 1
         where appointment.status = :currentStatus
           and appointment.startsAt <= :cutoff
        """)
int markElapsedAttendanceAsCompleted(
        @Param("currentStatus") AppointmentStatus currentStatus,
        @Param("targetStatus") AppointmentStatus targetStatus,
        @Param("cutoff") Instant cutoff);
~~~

A chamada usa:

~~~text
AppointmentStatus.ATENDENDO
AppointmentStatus.FINALIZADO
cutoff = now - 55 minutos
~~~

### 8.3 Explicação da atualização condicional

A query faz quatro coisas em uma operação:

1. seleciona somente status igual a currentStatus;
2. seleciona somente startsAt menor ou igual ao cutoff;
3. grava targetStatus;
4. atualiza updatedAt e incrementa version.

A condição de status é a proteção de idempotência. Quando a primeira rodada
troca ATENDENDO por FINALIZADO, uma segunda rodada já não encontra o registro
com currentStatus=ATENDENDO.

A operação não lista pacientes, não carrega entidades individualmente e não
faz chamadas por appointment. Isso reduz o custo da reconciliação e evita
expor dados pessoais em logs.

### 8.4 Estados preservados

A query não altera:

- AGENDADO;
- FALTA;
- CANCELADO;
- FINALIZADO;
- qualquer status futuro que não seja explicitamente passado como
  currentStatus.

A chamada de produção fixa currentStatus em ATENDENDO e targetStatus em
FINALIZADO. Portanto, o monitor não transforma um agendamento aguardando em
atendido, não desfaz uma falta e não reabre uma conclusão.

## 9. Fronteira temporal de 55 minutos

A regra implementada é:

~~~text
elegível se startsAt <= now - 55 minutos
não elegível se startsAt > now - 55 minutos
~~~

Tabela de exemplos usando now = 08:00:

| startsAt | Tempo transcorrido | Resultado |
| --- | ---: | --- |
| 07:04:59 | 55 min e 1 s | Finaliza. |
| 07:05:00 | exatamente 55 min | Finaliza. |
| 07:05:01 | 54 min e 59 s | Permanece ATENDENDO. |
| 07:30:00 | 30 min | Permanece ATENDENDO. |

A inclusão do instante exato usa <=, conforme a especificação. O teste de
fronteira verifica tanto o limite quanto o segundo imediatamente anterior ao
limite.

## 10. Concorrência e idempotência

O monitor pode ser executado por mais de uma thread ou instância. A atualização
condicional torna a transição segura:

~~~text
Rodada A lê/atualiza WHERE status = ATENDENDO
Rodada B tenta a mesma atualização
Banco já vê status = FINALIZADO
Rodada B atualiza 0 linhas
Estado final único = FINALIZADO
~~~

Características:

- não há duplicação de status;
- não há criação de novo appointment;
- não há incremento repetido em uma segunda transição efetiva;
- updatedAt e version só mudam na atualização que realmente ocorreu;
- uma rodada repetida mantém FINALIZADO.

A contagem de candidatos é observacional e pode não ser igual ao total
atualizado em uma disputa concorrente. Isso é esperado: entre count e update
outra instância pode concluir um registro. O contador completionUpdated
representa o número efetivamente alterado pela própria operação.

## 11. Logs operacionais

### 11.1 Como era

O monitor registrava apenas o resultado da reconciliação de faltas:

~~~text
appointment_status_monitor
  candidates=<candidatos a FALTA>
  updated=<registros alterados para FALTA>
~~~

Esse formato não permitia distinguir se uma rodada havia processado
finalizações de atendimentos iniciados.

### 11.2 Como está

A mensagem de sucesso agora contém dois pares independentes de contadores:

~~~text
appointment_status_monitor
  runId=<id técnico da rodada>
  startedAt=<instante da rodada>
  durationMs=<tempo de execução>
  candidates=<candidatos a FALTA>
  updated=<registros alterados para FALTA>
  completionCandidates=<candidatos a FINALIZADO>
  completionUpdated=<registros alterados para FINALIZADO>
~~~

Interpretação:

| Campo | Significado |
| --- | --- |
| candidates | Quantidade observada com status AGENDADO e horário vencido para a regra de no-show. |
| updated | Quantidade efetivamente alterada de AGENDADO para FALTA. |
| completionCandidates | Quantidade observada com status ATENDENDO e startsAt dentro do cutoff de 55 minutos. |
| completionUpdated | Quantidade efetivamente alterada de ATENDENDO para FINALIZADO. |
| runId | Identificador técnico da rodada; não é identificador de paciente. |
| startedAt | Instante capturado pelo Clock da aplicação. |
| durationMs | Duração da execução do monitor. |

O código atual é:

~~~java
log.info(
        "appointment_status_monitor runId={} startedAt={} durationMs={} "
                + "candidates={} updated={} completionCandidates={} "
                + "completionUpdated={}",
        runId,
        startedAt,
        (System.nanoTime() - startedNanos) / 1_000_000,
        candidates,
        updated,
        completionCandidates,
        completionUpdated);
~~~

O log de falha continua registrando apenas o tipo da exceção:

~~~java
log.error(
        "appointment_status_monitor runId={} startedAt={} durationMs={} errorType={}",
        runId,
        startedAt,
        (System.nanoTime() - startedNanos) / 1_000_000,
        exception.getClass().getSimpleName());
~~~

Não são incluídos nome, telefone, e-mail, conteúdo do payload, dados
clínicos, token ou appointmentId. Essa decisão permite monitorar a saúde da
rotina sem transformar o log operacional em uma réplica de dados pessoais.

## 12. Contrato HTTP e segurança da transição

### 12.1 Endpoint preservado

O endpoint não mudou de rota, método ou formato:

~~~http
PATCH /api/appointments/{id}/status
Content-Type: application/json
Authorization: Bearer <token>

{
  "status": "ATENDENDO"
}
~~~

O controller permanece:

~~~java
@PatchMapping("/{id}/status")
public ResponseEntity<AppointmentResponse> updateStatus(
        @PathVariable UUID id,
        @Valid @RequestBody AppointmentStatusRequest request,
        @AuthenticationPrincipal User user) {
    return ResponseEntity.ok(service.updateStatus(id, request.status(), user));
}
~~~

Como era:

- o front enviava ATENDENDO para iniciar;
- o controller delegava ao service;
- o service autorizava o comando de acordo com clínica e unidade;
- o response retornava o novo status.

Como está:

- o mesmo fluxo ainda inicia com ATENDENDO;
- a resposta confirmada ainda é a fonte de verdade para o front;
- a conclusão automática é realizada pelo monitor;
- não existe chamada HTTP do navegador para marcar FINALIZADO;
- o endpoint manual não aceita FINALIZADO.

### 12.2 Comando manual permitido e comando reservado

O DTO continua usando o enum completo:

~~~java
public record AppointmentStatusRequest(@NotNull AppointmentStatus status) {
}
~~~

O motivo para o DTO não criar um enum separado é manter o contrato de
serialização já existente. A restrição de comando acontece no service, antes
da consulta e atualização do appointment:

~~~java
if (requestedStatus != AppointmentStatus.ATENDENDO
        && requestedStatus != AppointmentStatus.CANCELADO) {
    throw invalidStatusTransition();
}
~~~

Assim, uma tentativa manual de:

~~~http
PATCH /api/appointments/{id}/status

{
  "status": "FINALIZADO"
}
~~~

recebe 409 Conflict com o código de domínio
APPOINTMENT_STATUS_TRANSITION_INVALID, sem alterar o registro. O cliente
não consegue antecipar a finalização automática e também não consegue usar
o endpoint para reabrir um appointment já concluído.

### 12.3 Validações que continuam obrigatórias

A nova rotina não remove as proteções existentes do comando manual:

1. autenticação do usuário;
2. localização do appointment dentro da clínica do usuário;
3. validação da unidade do usuário;
4. leitura permitida para clínica e unidade;
5. appointment ainda em AGENDADO;
6. verificação do prazo de no-show antes do início;
7. persistência somente após as validações;
8. retorno do registro atualizado.

O monitor tem outra responsabilidade: ele processa candidatos de forma
global, usando a operação condicional do repository, e não expõe um endpoint
privilegiado para o navegador.

## 13. Persistência e estratégia de banco

### 13.1 O que não mudou

O enum, a constraint e o índice necessários já existiam antes da change:

~~~sql
CHECK (status IN (
    'AGENDADO',
    'ATENDENDO',
    'CANCELADO',
    'FALTA',
    'FINALIZADO'
))

CREATE INDEX idx_appointment_status_start
    ON APPOINTMENT (status, starts_at)
~~~

Portanto:

- nenhuma migration nova foi criada;
- nenhum registro existente foi reescrito por migration;
- nenhum valor EM_ATENDIMENTO foi introduzido;
- o schema continua compatível com os dados já persistidos.

### 13.2 O que foi adicionado no repository

Antes, o repository possuía a atualização em lote da regra de no-show:

~~~java
@Modifying
@Query("""
        update Appointment appointment
           set appointment.status = :targetStatus,
               appointment.updatedAt = CURRENT_TIMESTAMP,
               appointment.version = appointment.version + 1
         where appointment.status = :currentStatus
           and appointment.startsAt <= :cutoff
        """)
int markOverdueAsNoShow(
        @Param("currentStatus") AppointmentStatus currentStatus,
        @Param("targetStatus") AppointmentStatus targetStatus,
        @Param("cutoff") Instant cutoff);
~~~

Como está, existe uma operação com nome semântico próprio para finalização:

~~~java
@Modifying
@Query("""
        update Appointment appointment
           set appointment.status = :targetStatus,
               appointment.updatedAt = CURRENT_TIMESTAMP,
               appointment.version = appointment.version + 1
         where appointment.status = :currentStatus
           and appointment.startsAt <= :cutoff
        """)
int markElapsedAttendanceAsCompleted(
        @Param("currentStatus") AppointmentStatus currentStatus,
        @Param("targetStatus") AppointmentStatus targetStatus,
        @Param("cutoff") Instant cutoff);
~~~

O SQL/JPQL é deliberadamente restritivo:

- currentStatus é enviado como ATENDENDO;
- targetStatus é enviado como FINALIZADO;
- startsAt <= cutoff aplica a fronteira inclusiva;
- somente linhas ainda ATENDENDO podem ser alteradas;
- updatedAt é atualizado na mesma operação;
- version é incrementado na mesma operação;
- a quantidade retornada pelo banco é a quantidade realmente alterada.

O método não recebe clínica, paciente ou unidade porque o monitor precisa
reconciliar todos os appointments elegíveis no contexto da aplicação. A
autorização de consulta manual permanece separada e continua restrita ao
tenant do usuário.

## 14. Implementação dos testes

### 14.1 Teste de comando manual FINALIZADO

Foi adicionado o cenário
rejectsFinalizedStatusAsManualCommandAndKeepsAppointmentWaiting.

Fluxo coberto:

1. cria um appointment inicialmente AGENDADO;
2. envia PATCH /api/appointments/{id}/status com FINALIZADO;
3. verifica HTTP 409;
4. verifica APPOINTMENT_STATUS_TRANSITION_INVALID;
5. consulta o banco;
6. confirma que o status continuou AGENDADO.

Esse teste protege a separação entre comando de usuário e transição do
monitor.

### 14.2 Teste do limite exato de 55 minutos

Foi adicionado o cenário
monitorFinalizesStartedAppointmentAtTheFiftyFiveMinuteBoundary.

Trecho representativo:

~~~java
stored.setStatus(AppointmentStatus.ATENDENDO);
stored.setStartsAt(TEST_NOW.minus(55, ChronoUnit.MINUTES));
appointmentRepository.saveAndFlush(stored);

appointmentStatusMonitor.reconcileOverdueAppointments();

assertThat(appointmentRepository.findById(appointment.id())
        .orElseThrow()
        .getStatus())
        .isEqualTo(AppointmentStatus.FINALIZADO);
~~~

Depois da primeira rodada, o teste executa o monitor novamente e verifica que
o estado continua FINALIZADO. Isso cobre a idempotência funcional.

### 14.3 Teste antes do limite

O cenário doesNotFinalizeStartedAppointmentBeforeFiftyFiveMinutes posiciona
o início um segundo antes do limite de elegibilidade:

~~~java
stored.setStatus(AppointmentStatus.ATENDENDO);
stored.setStartsAt(
        TEST_NOW.minus(55, ChronoUnit.MINUTES).plusSeconds(1));
appointmentRepository.saveAndFlush(stored);

appointmentService.reconcileCompletedAppointments(TEST_NOW);

assertThat(appointmentRepository.findById(appointment.id())
        .orElseThrow()
        .getStatus())
        .isEqualTo(AppointmentStatus.ATENDENDO);
~~~

Esse teste impede que a regra use menor que no lugar de menor ou igual ou que
arredonde o instante de maneira indevida.

### 14.4 Teste do monitor e dos contadores

O teste unitário AppointmentStatusMonitorTest mocka:

~~~java
when(appointmentService.countOverdueAppointments(NOW)).thenReturn(3L);
when(appointmentService.reconcileOverdueAppointments(NOW)).thenReturn(3);
when(appointmentService.countCompletedAppointments(NOW)).thenReturn(2L);
when(appointmentService.reconcileCompletedAppointments(NOW)).thenReturn(2);
~~~

E verifica os quatro contadores:

~~~java
assertThat(output.getOut())
        .contains("candidates=3")
        .contains("updated=3")
        .contains("completionCandidates=2")
        .contains("completionUpdated=2")
        .doesNotContain("appointmentId");
~~~

Também existe um cenário de exceção que confirma que:

- o tipo da falha é registrado;
- a exceção não deixa o scheduler permanentemente interrompido;
- uma próxima execução pode voltar a processar;
- não há dados pessoais no log.

### 14.5 Matriz de comportamento

| Situação | Resultado esperado |
| --- | --- |
| AGENDADO, horário ainda não vencido | Permanece AGENDADO. |
| AGENDADO, dez minutos ou mais após startsAt | Regra existente marca FALTA. |
| AGENDADO, comando manual ATENDENDO | Permanece o fluxo de início existente. |
| ATENDENDO, menos de 55 minutos | Permanece ATENDENDO. |
| ATENDENDO, exatamente 55 minutos | Passa para FINALIZADO. |
| ATENDENDO, mais de 55 minutos | Passa para FINALIZADO. |
| FINALIZADO, rodada repetida | Permanece FINALIZADO. |
| CANCELADO, rodada de conclusão | Permanece CANCELADO. |
| FALTA, rodada de conclusão | Permanece FALTA. |
| PATCH manual com FINALIZADO | 409, sem alteração. |

## 15. Atualização da documentação técnica

Além do código e dos testes, a implementação atualizou a documentação
próxima aos módulos:

| Arquivo | Atualização |
| --- | --- |
| src/main/java/com/agendamento/smart/model/appointment/README.md | Explica os valores ATENDENDO e FINALIZADO, incluindo a distinção entre valor persistido e rótulo visual. |
| src/main/java/com/agendamento/smart/controller/appointment/README.md | Documenta o PATCH de status, os comandos manuais e a reserva de FINALIZADO para o monitor. |
| src/main/java/com/agendamento/smart/service/appointment/README.md | Documenta o cutoff de 55 minutos, as reconciliações e a idempotência. |
| docs/API_APPOINTMENTS.md | Atualiza o contrato público, exemplos de status e comportamento de finalização. |

O princípio documentado em todos os pontos é o mesmo:

~~~text
ATENDENDO = valor técnico persistido durante o atendimento
Em atendimento = rótulo usado pelo front-end
FINALIZADO = valor técnico persistido após 55 minutos
Atendida = rótulo usado pelo front-end
~~~

Essa consistência evita que uma tela, endpoint ou README introduza
um terceiro valor sem suporte no banco.

## 16. Arquivos da implementação

### 16.1 Arquivos alterados

~~~text
src/main/java/com/agendamento/smart/repository/AppointmentRepository.java
src/main/java/com/agendamento/smart/service/appointment/AppointmentService.java
src/main/java/com/agendamento/smart/service/appointment/AppointmentStatusMonitor.java
src/test/java/com/agendamento/smart/controller/appointment/AppointmentReadStatusIntegrationTest.java
src/test/java/com/agendamento/smart/service/appointment/AppointmentStatusMonitorTest.java
src/main/java/com/agendamento/smart/model/appointment/README.md
src/main/java/com/agendamento/smart/controller/appointment/README.md
src/main/java/com/agendamento/smart/service/appointment/README.md
docs/API_APPOINTMENTS.md
~~~

### 16.2 Arquivos intencionalmente não alterados

~~~text
src/main/java/com/agendamento/smart/model/appointment/AppointmentStatus.java
src/main/java/com/agendamento/smart/controller/appointment/AppointmentController.java
src/main/java/com/agendamento/smart/dtos/appointment/AppointmentStatusRequest.java
src/main/resources/db/migration/V014__add_appointment_no_show_status.sql
~~~

Esses arquivos já continham os valores e o contrato necessários. Manter os
arquivos sem diff é parte da implementação: a mudança foi no comportamento do
monitor, não no modelo de dados ou no contrato de entrada.

## 17. Verificação executada

### 17.1 Testes automatizados

Foram executadas as verificações registradas na change:

~~~bash
./mvnw -Dtest=AppointmentReadStatusIntegrationTest test
./mvnw -Dtest=AppointmentStatusMonitorTest test
./mvnw clean verify
~~~

Resultado registrado:

- os testes de integração de leitura/status passaram;
- os testes unitários do monitor passaram;
- a suíte completa terminou com 106 testes aprovados;
- não houve falha de compilação, contrato ou persistência nos cenários
  cobertos.

### 17.2 Validação OpenSpec

~~~bash
openspec validate iniciar-atendimento-e-finalizacao-automatica --strict
~~~

Resultado: change válida, com as tarefas de back-end concluídas.

### 17.3 O que a verificação não afirma

Os testes não prometem que a alteração ocorre no exato segundo dos 55
minutos. O scheduler tem um intervalo de execução. A garantia implementada é
que:

- nenhum atendimento elegível fica fora da próxima rodada saudável;
- um atendimento antes do limite não é finalizado;
- uma rodada repetida não muda novamente o registro;
- uma indisponibilidade momentânea pode ser compensada na rodada seguinte.

## 18. Como reproduzir o fluxo em ambiente de desenvolvimento

### Passo 1 — iniciar a aplicação

Verifique se o monitor está habilitado. As propriedades atuais possuem estes
valores padrão:

~~~properties
appointments.status-monitor.enabled=true
appointments.status-monitor.fixed-delay-ms=60000
appointments.status-monitor.initial-delay-ms=10000
~~~

Se a aplicação não receber configuração diferente, a primeira rodada ocorre
após o atraso inicial e as seguintes usam o atraso fixo.

### Passo 2 — iniciar um appointment

Use o fluxo existente:

~~~http
PATCH /api/appointments/{id}/status
Content-Type: application/json

{
  "status": "ATENDENDO"
}
~~~

Confira na resposta que o status retornado é ATENDENDO. A mudança visual para
Em atendimento é responsabilidade do front-end, não do payload da API.

### Passo 3 — aguardar a elegibilidade

O registro só se torna candidato quando:

~~~text
startsAt + 55 minutos <= instante da rodada
~~~

A execução da rodada pode ser observada nos logs sem expor o appointment:

~~~text
completionCandidates=1 completionUpdated=1
~~~

### Passo 4 — consultar novamente

~~~http
GET /api/appointments/{id}
Authorization: Bearer <token>
~~~

Depois da rodada de reconciliação, a resposta deve conter:

~~~json
{
  "status": "FINALIZADO"
}
~~~

Não se deve testar a regra alterando diretamente o status no banco em um
ambiente compartilhado. Para testes determinísticos, use os cenários com
Clock fixo e dados isolados presentes na suíte de integração.

## 19. Operação, recuperação e rollback

### 19.1 Recuperação após indisponibilidade

Se a aplicação ficar fora do ar por alguns minutos, a regra não depende de
eventos perdidos. Ao voltar:

1. o monitor captura o instante atual;
2. calcula now - 55 minutos;
3. encontra todos os ATENDENDO cujo startsAt já passou do limite;
4. finaliza os elegíveis em lote;
5. ignora os que já foram alterados por outra rodada.

Isso torna a rotina adequada para recuperação após uma pausa curta do
scheduler.

### 19.2 Desabilitar temporariamente o monitor

A propriedade existente permite desligar a execução:

~~~properties
appointments.status-monitor.enabled=false
~~~

Com o monitor desligado, nenhum registro ATENDENDO será finalizado
automaticamente durante o período. Ao habilitar novamente, a próxima rodada
faz a reconciliação retroativa pelo cutoff.

### 19.3 Rollback da aplicação

Se for necessário voltar a versão da aplicação:

- não é necessário reverter migration, porque nenhuma foi criada;
- registros já FINALIZADOS permanecem FINALIZADOS;
- a versão anterior pode deixar de processar novas finalizações enquanto
  estiver em execução;
- não se deve converter FINALIZADO para ATENDENDO automaticamente;
- não se deve executar atualização destrutiva em massa para desfazer a
  change.

O rollback de código não é rollback de dados. A decisão de reabrir um
atendimento, caso exista requisito de negócio, deve ser uma mudança explícita
e separada, com autorização e auditoria próprias.

### 19.4 Cuidados de observabilidade

Em produção, acompanhe:

- frequência das mensagens appointment_status_monitor;
- crescimento de completionCandidates;
- diferença entre completionCandidates e completionUpdated;
- ocorrência de errorType;
- duração da rodada em durationMs;
- quantidade de atendimentos ATENDENDO antigos.

Uma diferença temporária entre candidatos e atualizados pode ocorrer por
concorrência. Uma diferença persistente ou erro repetido indica problema de
infraestrutura, conexão com banco ou transação e deve ser investigada.

## 20. Conclusão

A change posterior de status foi implementada no back-end sem quebrar o
contrato existente:

- o início continua sendo manual e usa ATENDENDO;
- o valor FINALIZADO já existente passou a ser usado automaticamente;
- a finalização ocorre a partir de 55 minutos do startsAt;
- a fronteira de 55 minutos é inclusiva;
- o monitor continua periódico e configurável;
- a atualização é condicional, em lote e idempotente;
- updatedAt e version acompanham a alteração;
- os estados FALTA, CANCELADO e FINALIZADO são preservados;
- FINALIZADO não pode ser forçado pelo PATCH manual;
- os logs separam no-show de conclusão sem dados pessoais;
- não há enum novo, migration, endpoint ou timer no navegador;
- a suíte de testes cobre autorização, limite temporal, repetição,
  concorrência e observabilidade.

O front-end pode, portanto, tratar ATENDENDO como Em atendimento e
FINALIZADO como Atendida, enquanto o back-end permanece responsável por
validar e concluir o ciclo de vida.
