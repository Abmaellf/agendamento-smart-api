# Proposal

## Why

A clínica já possui contas `ADMIN` e `USER`, mas não dispõe de gestão completa das contas básicas nem de um limite verificável. O cadastro atual permite aumentar indefinidamente a quantidade de `USER` e a interface não consegue mostrar a capacidade restante.

## What Changes

- Introduzir gestão administrativa de usuários `USER` da própria clínica: listar, criar, editar login/unidade/senha inicial e ativar ou desativar sem exclusão física.
- Persistir `active` em cada usuário e `max_active_users` em cada clínica, com limite inicial de dois `USER` ativos, incluindo o atendente criado no cadastro inicial; a conta `ADMIN` não consome vaga.
- Aplicar o limite de modo atômico nos dois fluxos de criação e na reativação, com conflito explícito quando não houver vaga.
- Bloquear login, refresh e requisições autenticadas de conta desativada.
- Garantir vínculo único do `USER` à sua clínica e a uma unidade dessa clínica; mudanças de unidade que deixariam um profissional vinculado inconsistente são recusadas.
- **BREAKING** O cadastro legado passa a rejeitar criação acima da cota; sessões de contas desativadas deixam de funcionar.

## Capabilities

### New Capabilities

- `clinic-user-capacity`: cota persistida de contas básicas ativas por clínica e sua aplicação na criação e reativação.

### Modified Capabilities

- `authentication-and-users`: gestão administrativa e estado ativo de contas, incluindo efeitos sobre autenticação.

## Impact

- API: novos endpoints `/api/users`; `POST /user/register/{clinicId}` mantém contrato, mas passa a respeitar a cota.
- Banco: nova migration para `USERS.active` e `CLINIC.max_active_users`; os valores existentes são preservados, sem desativação retroativa.
- Segurança: somente o `ADMIN` da clínica gerencia `USER`; a clínica nunca é aceita do cliente como autoridade.
- Fora de escopo: identidade e endpoints de `SUPER_ADMIN_GLOBAL`, alteração pública da cota, exclusão física de contas, gestão de `ADMIN` e implementação da página global. A futura página global terá campos mockados; a API não aceitará edição da cota por um administrador da clínica.
