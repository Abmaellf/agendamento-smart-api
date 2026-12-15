# Migrations do banco

## Baseline atual

O diretório contém o baseline `V001__create_current_schema.sql`. Ele cria o
estado efetivo atual do PostgreSQL em uma base vazia, sem reproduzir os passos
históricos `SCHEDULING` → `APPOINTMENT`, backfills ou versões V001–V020.

O baseline inclui clínica/unidade, usuários locais e globais, pacientes,
serviços, profissionais, appointments, pacotes, sessões de autenticação e
referências de importação, incluindo as constraints, FKs compostas, checks,
índices e trigger de vínculo paciente-unidade usados pela aplicação.

Confira a matriz de cobertura em
[`docs/DB_BASELINE_COVERAGE.md`](../../../../../docs/DB_BASELINE_COVERAGE.md).

## Regras de evolução

- O baseline substitui o histórico da simulação não oficial e não oferece
  upgrade automático de uma base que já tenha V001–V020 aplicado.
- Migrations futuras devem usar uma nova versão (`V002`, `V003`, ...) e nunca
  editar o baseline depois de aplicado em um ambiente oficial.
- O Flyway permanece com `baseline-on-migrate=false` e `out-of-order=false`.
- Teste toda nova versão em PostgreSQL vazio e em uma base de upgrade
  explicitamente suportada.
- Migração de dados legados ou de uma base persistente é uma mudança separada;
  não use `flyway repair` para converter schema, dados ou checksums de outro
  histórico.

## Execução por ambiente

`application.yaml`, `application-homo.yaml` e `application-prod.yaml` usam
`classpath:db/migration`. O profile `test` também usa
`classpath:db/seed/dev`, exclusivamente para dados locais e descartáveis.

O procedimento de reset e execução está em
[`docs/RESET_E_EXECUCAO_MIGRATIONS_DOCKER.md`](../../../../../docs/RESET_E_EXECUCAO_MIGRATIONS_DOCKER.md).
