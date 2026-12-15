# Proposal

## Why

O repositório acumulou 20 migrations incrementais e 9 seeds repetíveis durante
uma simulação de produção que ainda não foi oficializada. Esse histórico é útil
para evolução incremental, mas aumenta o custo de reconstruir uma base limpa e
mantém etapas intermediárias (como `SCHEDULING` → `APPOINTMENT`) que não são
necessárias para o primeiro baseline oficial.

Como a base simulada será descartada, este é o momento seguro para consolidar o
estado efetivo atual, reduzir arquivos e deixar explícito o procedimento de
reset do PostgreSQL/Docker. A mudança não autoriza apagar ou reescrever dados de
um ambiente real.

## What Changes

- **BREAKING**: substituir o conjunto `V001`–`V020` por um baseline versionado
  menor, equivalente ao schema efetivo atual, sem executar os passos históricos
  intermediários.
- Preservar no baseline as tabelas, colunas, constraints, índices, FKs, checks,
  tipos/status e regras de tenant atualmente exigidos pela aplicação.
- Consolidar as 9 seeds de desenvolvimento em poucos arquivos repetíveis,
  agrupados por domínio e ordenados pelas dependências entre clínica, usuários,
  unidades, pacientes, catálogo, profissionais e appointments.
- Manter as seeds fora do conjunto de migrations de produção e habilitá-las
  somente pelo profile `test`/local.
- Ajustar a documentação de banco, profiles e Compose para o novo baseline e
  publicar um runbook com pré-condições, backup/checagem, reset destrutivo
  somente para ambiente descartável, inicialização, validação e troubleshooting.
- Fixar no procedimento a distinção entre `docker compose down` (preserva
  volume) e `docker compose down -v` (remove o volume do projeto), sem usar o
  segundo em homologação ou produção.

## Capabilities

### New Capabilities

- `database-schema-and-bootstrap`: baseline Flyway do schema atual, seeds de
  desenvolvimento repetíveis e ciclo seguro de reset/inicialização local.

### Modified Capabilities

<!-- No existing capability changes its HTTP or domain contract. -->

## Impact

Afeta `src/main/resources/db/migration`, `src/main/resources/db/seed/dev`, os
YAMLs de profile Flyway, `docker-compose.yml`, os READMEs de banco e o novo
runbook operacional. A aplicação continuará usando PostgreSQL/Flyway e os
mesmos nomes de tabelas e contratos de domínio; não há mudança planejada em
endpoints.

O reset invalida qualquer banco que dependa do histórico antigo ou contenha
dados que não tenham sido exportados. A mudança deve ser aplicada somente na
simulação/base descartável até que exista um plano separado e aprovado de
migração de dados para um ambiente oficial.
