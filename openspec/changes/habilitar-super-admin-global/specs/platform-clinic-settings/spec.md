# Spec Delta

## Purpose

Define a consulta e alteração persistida do limite de `USER` ativos por clínica pelo administrador global.

## ADDED Requirements

### Requirement: O administrador global consulta cotas
`GET /api/platform/clinics` MUST retornar clínicas identificáveis, `activeCount` de `USER` ativos e `maxActiveUsers`.

#### Scenario: Consulta autorizada
- **WHEN** uma sessão global consulta clínicas
- **THEN** a API MUST retornar ocupação e limite sem dados de pacientes ou agenda

### Requirement: O administrador global altera uma cota
`PATCH /api/platform/clinics/{clinicId}/settings` MUST validar inteiro positivo, persistir o limite e retornar o valor efetivo.

#### Scenario: Atualização válida
- **WHEN** uma sessão global envia limite válido para clínica existente
- **THEN** a API MUST persistir e retornar a configuração

#### Scenario: Atualização inválida ou sem autorização
- **WHEN** o limite é inválido, a clínica não existe ou a sessão não é global
- **THEN** a API MUST rejeitar sem alterar qualquer cota

### Requirement: A atualização preserva contas e concorrência
A API MUST contar somente `USER` ativos, preservar contas ao reduzir abaixo da ocupação e serializar atualização com criação/reativação.

#### Scenario: Redução abaixo da ocupação
- **WHEN** o novo limite fica abaixo de `activeCount`
- **THEN** contas existentes MUST permanecer ativas e novas vagas MUST ficar bloqueadas
