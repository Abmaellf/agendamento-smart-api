# Design

## Context

Ver proposal.md e specs/package-contract-history/spec.md. O contrato persiste snapshot, criação e vínculo de cada atendimento. `GET /api/package-appointments/{id}` devolve atualmente a resposta de confirmação: prévia original e IDs, sem status atualizado. A criação usa uma chave idempotente `pkg:<contractId>:<sequence>` em cada atendimento gerado.

## Goals / Non-Goals

**Goals:** paginação no banco, leitura do snapshot persistido e status atual de cada atendimento, isolamento por clínica/unidade.

**Non-Goals:** alterar a confirmação existente, migrar dados ou calcular saldo financeiro.

## Decisions

### Recurso de leitura separado

Adicionar `GET /api/package-contracts` e `GET /api/package-contracts/{id}` sem mudar a resposta de confirmação já consumida. O novo DTO de lista contém identificadores, `createdAt`, `sourceDescription`, serviço, unidade e `totalSessions`; o DTO de detalhe acrescenta os atendimentos. Alternativa de ampliar o endpoint existente foi rejeitada para não mudar consumidores da resposta de confirmação.

### Consulta paginada e escopo

Validar `patientId` contra clínica e unidades da sessão. O repositório filtra por clínica, paciente e unidades permitidas com `Pageable` e ordena `createdAt DESC, id DESC`, inclusive no banco. O detalhe valida clínica e unidade antes de ler atendimentos. O limite de página segue o padrão dos catálogos. Alternativa de carregar toda a coleção e paginar em memória foi rejeitada por custo e inconsistência dos totais.

### Sequência original e status atual

A sequência original é recuperada da chave idempotente persistida em cada atendimento gerado pela contratação. A ordenação não depende de `startsAt`, que pode mudar. Data, hora e status vêm do atendimento persistido no momento da consulta; a descrição e a quantidade vêm do snapshot. Alternativa de usar a prévia original perderia mudanças posteriores. A chave já existe nos contratos gerados por esta API, evitando migration nesta change.

## Risks / Trade-offs

- [Contrato antigo sem chave `pkg:<id>:<sequence>`] → detectar o dado inconsistente e falhar a leitura do detalhe, sem inventar uma sequência histórica; registrar o limite na documentação.
- [Mudança simultânea de status durante leitura] → a transação de leitura fornece uma visão consistente por solicitação; nova consulta atualiza o estado.
- [Pacientes com vínculos de unidade alterados] → validar o escopo atual do paciente e da contratação em cada leitura.

## Migration Plan

Publicar os dois endpoints de leitura antes de habilitar a UI. O rollback remove a UI e os novos endpoints sem afetar contratações persistidas. Não há migration de dados.
