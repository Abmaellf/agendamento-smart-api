# Proposal

## Why

A API já persiste a contratação e os atendimentos, mas sua leitura atual devolve apenas a prévia original e IDs, sem status atual, e não oferece histórico paginado por paciente. O módulo de pacientes precisa consultar esse histórico sem reconstruí-lo no navegador.

## What Changes

- Expor `GET /api/package-contracts?patientId=&page=&size=` com snapshot histórico, ordenação estável pela criação da contratação e metadados de paginação.
- Expor `GET /api/package-contracts/{id}` com snapshot e todos os atendimentos vinculados, incluindo status atual, sequência e data/hora.
- Aplicar clínica e unidade do principal nas duas leituras, sem expor contratação ou paciente fora do escopo.
- Preservar `GET /api/package-appointments/{id}` e os contratos de confirmação existentes. Fora do escopo: alteração de contratação, reposição, financeiro e migration.

## Capabilities

### New Capabilities

- `package-contract-history`: leitura autorizada do histórico de contratações por paciente e dos atendimentos de cada contratação.

### Modified Capabilities

Nenhuma.

## Impact

API Java: controller, service, repository, DTOs, testes e README do módulo de agendamento por pacote. Sem alteração da criação manual, da persistência ou das permissões de mutação.
