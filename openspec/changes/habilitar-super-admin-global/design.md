# Design

## Context

O backend tem `ADMIN`/`USER`, vínculos obrigatórios em `USERS`, cota `Clinic.maxActiveUsers` e `UserCapacityService` com lock da clínica. A segurança termina em `anyRequest().authenticated()`, portanto o novo papel precisa de exclusões tenant explícitas.

## Goals / Non-Goals

**Goals:** papel global sem tenant, login separado, endpoints globais protegidos, migration compatível e atualização transacional da cota.

**Non-Goals:** acesso global a pacientes/agendas, cadastro global pela UI ou credenciais em migration.

## Decisions

- A migration após `V019` adicionará o papel e tornará `clinic_id`/`clinic_unit_id` nulos apenas para contas globais; os demais papéis continuarão exigindo vínculos.
- `POST /auth/platform/login` aceitará somente global ativo; `POST /auth/login` continuará para contas tenant. `/auth/me` retornará perfil global sem tenant.
- `ROLE_SUPER_ADMIN_GLOBAL` será exclusivo. Matchers globais e regras tenant impedirão o fallback autenticado de alcançar serviços com clínica nula.
- `GET /api/platform/clinics` retornará clínica, ocupação de `USER` ativos e limite. `PATCH /api/platform/clinics/{id}/settings` atualizará `maxActiveUsers` sob lock, preservando contas quando a redução ficar abaixo da ocupação.
- A mutação cookie-authenticated validará `Origin` permitido, pois produção pode usar `SameSite=None`.

## Risks / Trade-offs

- Esquema de usuário exige teste com dados existentes e rollback sem apagar contas globais.
- Rotas legadas podem escapar da família `/api`; inventário e matriz HTTP cobrirão todas as rotas tenant.

## Migration Plan

1. Aplicar migration em banco descartável.
2. Implementar modelo, autenticação, autorização e endpoints.
3. Validar provisionamento operacional e testes.
4. Publicar API antes do frontend consumidor.
