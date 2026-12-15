# Recursos de banco de dados

## Objetivo do módulo

Agrupar os recursos Flyway do schema PostgreSQL e os dados de demonstração
locais carregados separadamente.

## Estrutura atual

- `db/migration/V001__create_current_schema.sql`: baseline único do schema
  efetivo atual.
- `db/seed/dev/R__001_seed_clinic_and_units.sql`: clínica e unidades.
- `db/seed/dev/R__002_seed_users_and_patients.sql`: contas locais e pacientes.
- `db/seed/dev/R__003_seed_catalog_and_professionals.sql`: catálogo e equipe.
- `db/seed/dev/R__004_seed_appointments_and_patient_units.sql`: appointments e
  vínculos paciente-unidade.
- `db/seed/dev/R__005_seed_service_packages.sql`: pacotes de Pilates para as
  duas unidades.

As cinco seeds são repetíveis, têm IDs determinísticos e são habilitadas
somente pelo profile `test` ou por uma sobrescrita explícita de
`AGENDA_FLYWAY_LOCATIONS`. `homo` e `prod` usam somente migrations.

## Fluxo de inicialização

Startup -> datasource PostgreSQL -> baseline Flyway -> seeds opcionais de
desenvolvimento -> validação do schema pelo Hibernate/JPA.

O PostgreSQL e o volume Docker não convertem automaticamente o antigo banco
MySQL nem um histórico Flyway anterior. O reset do volume é permitido somente
para a simulação/base descartável e está documentado em
[`docs/RESET_E_EXECUCAO_MIGRATIONS_DOCKER.md`](../../../../../docs/RESET_E_EXECUCAO_MIGRATIONS_DOCKER.md).

## Regras

- Dados de demonstração não podem ser carregados em homologação ou produção.
- Constraints, índices, FKs e checks são parte do contrato do schema.
- O histórico de appointment é restritivo e não deve ser removido por cascade.
- Migrations aplicadas não devem ser editadas; corrija comportamento em uma
  nova versão.
