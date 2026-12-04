# Proposal

## Why

A API ainda não reconhece `SUPER_ADMIN_GLOBAL`, exige vínculo de toda conta a clínica/unidade e permite que o fallback de autenticação alcance endpoints tenant. A plataforma precisa de uma identidade global isolada para consultar clínicas e alterar o limite de usuários básicos.

## What Changes

- Adicionar o papel `SUPER_ADMIN_GLOBAL` e permitir conta sem clínica ou unidade.
- Criar login global, perfil sem tenant e provisionamento operacional seguro.
- Restringir endpoints globais ao papel global e negar esse papel em endpoints tenant.
- Expor consulta e alteração do limite de `USER` ativos por clínica.
- Adicionar migration posterior a `V019`, sem credenciais fixas.

## Capabilities

### New Capabilities

- `platform-global-access`: identidade, login e fronteiras de autorização globais.
- `platform-clinic-settings`: consulta e alteração segura da cota de `USER` ativos.

### Modified Capabilities

- `basic-user-management`: a cota já existente passa a aceitar alterações globais e preserva contas acima da nova cota.

## Impact

Afeta modelo `UserRole`/`User`, autenticação, segurança, perfil, migration Flyway, endpoints `/api/platform/**` e testes HTTP. O primeiro global será criado por procedimento administrativo com segredo fornecido em execução.
