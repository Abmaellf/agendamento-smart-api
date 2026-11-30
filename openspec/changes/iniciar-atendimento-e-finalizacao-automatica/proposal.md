# Proposal

## Why

A API já permite iniciar um agendamento em `ATENDENDO` e o monitor já trata
`AGENDADO` sem confirmação como `FALTA`, mas um atendimento iniciado permanece
em andamento indefinidamente. A agenda precisa concluir automaticamente o
atendimento depois dos 55 minutos definidos para a sessão.

## What Changes

- Adicionar ao monitor periódico a reconciliação de appointments em
  `ATENDENDO` cujo `startsAt + 55 minutos` já foi atingido.
- Alterar somente esses registros de `ATENDENDO` para `FINALIZADO` por uma
  atualização condicional e idempotente.
- Manter `ATENDENDO` como valor canônico da API/banco; o frontend apresenta o
  mesmo estado com o rótulo `Em atendimento`.
- Registrar no log operacional os contadores da reconciliação de faltas e da
  finalização automática, sem dados pessoais.
- Cobrir a fronteira temporal, concorrência/idempotência, preservação dos
  demais estados e execução do scheduler com testes.

Não será criada migration: `ATENDENDO` e `FINALIZADO` já fazem parte do enum e
das constraints persistidas.

## Capabilities

### Modified Capabilities

- `appointments`: completar automaticamente atendimentos iniciados após a
  duração fixa de 55 minutos.

## Impact

- Backend: repository, service, monitor agendado, documentação de appointments
  e testes unitários/integrados.
- Contratos HTTP: nenhum endpoint ou payload novo. O `PATCH` continua aceitando
  somente os comandos manuais já existentes (`ATENDENDO` e `CANCELADO`), e as
  consultas passam a retornar `FINALIZADO` após a reconciliação.
- Dados: nenhuma nova coluna ou migration; a atualização mantém `updatedAt` e
  incrementa a versão pelo mesmo padrão do monitor de faltas.
- Operação: a finalização ocorre na próxima execução do monitor, cujo
  intervalo permanece configurável pela propriedade existente.

## Fora de escopo

- Criar `EM_ATENDIMENTO` como novo valor persistido ou renomear `ATENDENDO`.
- Endpoint de conclusão manual, auto-início de agendamento ou alteração da
  janela de 10 minutos para `FALTA`.
- Duração configurável por serviço/pacote; esta regra usa 55 minutos conforme
  solicitado.
- Auditoria de eventos, notificações ou deploy da API.
