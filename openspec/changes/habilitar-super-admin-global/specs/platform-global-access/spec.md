# Spec Delta

## Purpose

Define a identidade global e a fronteira de autorização entre a plataforma e as clínicas.

## ADDED Requirements

### Requirement: A API reconhece uma conta global sem tenant
A API MUST reconhecer `SUPER_ADMIN_GLOBAL` e permitir que essa conta não tenha clínica ou unidade.

#### Scenario: Perfil global
- **WHEN** uma sessão global consulta o perfil
- **THEN** a resposta MUST informar o papel global sem tenant ou unidade

### Requirement: O login global é separado
A API MUST aceitar `POST /auth/platform/login` somente para conta global ativa e MUST rejeitar contas tenant.

#### Scenario: Login global válido
- **WHEN** uma conta global ativa envia credenciais válidas
- **THEN** a API MUST emitir sessão

#### Scenario: Login tenant na plataforma
- **WHEN** `ADMIN` ou `USER` envia credenciais para o login global
- **THEN** a API MUST negar sem emitir sessão global

### Requirement: As famílias de endpoints são isoladas
A API MUST autorizar `/api/platform/**` somente a `SUPER_ADMIN_GLOBAL` e MUST negar o papel global nos endpoints tenant.

#### Scenario: Global acessa endpoint tenant
- **WHEN** uma sessão global chama uma operação de clínica
- **THEN** a API MUST responder acesso negado sem acessar serviço tenant

#### Scenario: Tenant acessa endpoint global
- **WHEN** `ADMIN` ou `USER` chama `/api/platform/**`
- **THEN** a API MUST responder acesso negado
