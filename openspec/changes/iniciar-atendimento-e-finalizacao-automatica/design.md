# Design

## Contexto

`AppointmentStatusMonitor` já executa a cada intervalo configurável e chama o
`AppointmentService` para transformar `AGENDADO` vencido em `FALTA`. O
repository possui atualização em massa condicionada ao status e ao instante
de início. O mesmo mecanismo pode finalizar atendimentos sem introduzir uma
fila ou um endpoint chamado pelo navegador.

## Decisões

### Usar `startsAt` como início da duração

O limite será calculado como `cutoff = clock.instant() - 55 minutos`. Um
appointment em `ATENDENDO` será elegível quando `startsAt <= cutoff`, incluindo
exatamente o instante de 55 minutos. O relógio injetado continua sendo a fonte
testável e `startsAt` permanece um `Instant` absoluto.

### Atualização condicional no banco

O repository terá uma operação equivalente à reconciliação de faltas, com
`WHERE status = ATENDENDO AND startsAt <= cutoff`, alterando para `FINALIZADO`,
`updatedAt = CURRENT_TIMESTAMP` e incrementando `version`. A condição impede
que uma segunda instância ou uma rodada repetida altere novamente o registro e
preserva `AGENDADO`, `FALTA`, `CANCELADO` e `FINALIZADO`.

### Uma rodada reconcilia os dois prazos

O monitor contará e atualizará faltas e finalizações na mesma execução. Os
contadores serão registrados separadamente (`candidates`/`updated` para falta
e `completionCandidates`/`completionUpdated` para conclusão), mantendo os
campos operacionais existentes para compatibilidade dos logs.

Se a etapa de finalização falhar, a exceção será registrada pelo mesmo bloco de
erro do monitor e a próxima rodada continuará possível; uma atualização já
confirmada pelo banco não será revertida por uma rodada posterior.

### Não alterar o endpoint manual

O service de `PATCH /api/appointments/{id}/status` continuará aceitando apenas
`ATENDENDO` e `CANCELADO` a partir de `AGENDADO`. `FINALIZADO` será reservado à
reconciliação automática, evitando que o frontend confirme conclusão fora da
regra temporal.

## Riscos e mitigação

- [Scheduler atrasado] → a regra continua baseada em cutoff absoluto; a
  primeira rodada posterior a 55 minutos finaliza todos os candidatos elegíveis.
- [Duas instâncias concorrentes] → `WHERE status = ATENDENDO` torna somente a
  primeira atualização efetiva.
- [Horários antigos ou nulos] → somente registros com `startsAt` que satisfazem
  o predicado temporal são atualizados; status não elegível permanece intacto.
- [Divergência entre interface e API] → o frontend usa `ATENDENDO`/`FINALIZADO`
  do contrato; “Em atendimento” é apenas apresentação.

## Plano de verificação

1. Testar antes, exatamente em e depois do limite de 55 minutos.
2. Testar preservação de estados não elegíveis e repetição da reconciliação.
3. Testar os contadores do monitor e a ausência de dados pessoais nos logs.
4. Executar a suíte Maven direcionada, `./mvnw clean verify` e a validação
   estrita da change.
