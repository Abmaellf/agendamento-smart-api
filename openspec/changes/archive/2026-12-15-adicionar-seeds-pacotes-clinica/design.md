# Design

## Context

As quatro seeds atuais são repetíveis e organizadas por dependência: clínica e
unidades, usuários e pacientes, catálogo e profissionais, e appointments. O
schema já possui `SERVICE_PACKAGE` e `SERVICE_PACKAGE_WEEK_DAY`; portanto, a
mudança é somente de dados e deve ser executada depois de usuários e catálogo.

## Goals / Non-Goals

**Goals:**

- Disponibilizar um registro de pacote para cada unidade existente.
- Usar UUIDs fixos e `ON CONFLICT DO NOTHING` para tornar a execução repetível.
- Manter as FKs compostas por clínica coerentes e a frequência derivável dos dias.

**Non-Goals:**

- Alterar tabelas, entidades, endpoints ou regras de autorização.
- Criar contratos de pacote, appointments adicionais, pacientes ou profissionais.
- Executar a seed em ambientes de homologação ou produção.

## Decisions

- Criar `R__005_seed_service_packages.sql`, pois ele depende dos registros de
  `R__001`, `R__002` e `R__003`; o prefixo mantém a ordem funcional atual.
- Inserir dois pacotes com nomes determinísticos (`Pilates Segunda e Sexta -
  Unidade Centro` e `Pilates Segunda e Sexta - Unidade Parque do Lago`), ambos
  usando o serviço Pilates, 1 sessão, `200.00`, ativos e dias `MONDAY`/`FRIDAY`.
- Inserir os dias após os pacotes com `ON CONFLICT DO NOTHING`, aproveitando a
  chave primária `(service_package_id, week_day)` para impedir duplicidade.
- Usar o administrador fixo como `created_by` e o `tenant_id` fixo da clínica,
  evitando consultas frágeis por nome e mantendo a seed determinística.

## Risks / Trade-offs

- [UUIDs ou nomes do catálogo podem mudar] → manter os IDs no mesmo conjunto de
  seeds e validar as FKs em uma base PostgreSQL limpa.
- [A frequência exibida pode divergir de telas antigas que assumem um dia] → a
  seed segue o contrato atual, que deriva frequência pela quantidade de dias.

## Migration Plan

1. Colocar a seed no classpath de desenvolvimento/teste após a seed de catálogo.
2. Executar `./mvnw clean verify` e, quando disponível, o bootstrap PostgreSQL
   descartável para conferir linhas e FKs.
3. Em rollback, remover o arquivo da localização de seeds e reaplicar em uma base
   descartável; não remover dados de uma base compartilhada.
