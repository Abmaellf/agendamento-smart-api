# Migrations do banco

## Objetivo do módulo

Versionar o schema PostgreSQL utilizado pela API.

## Responsabilidades principais

- Criar tabelas, chaves, índices, relacionamentos e defaults.
- Manter compatibilidade entre o modelo JPA e o banco.
- Usar tipos e restrições nativos do PostgreSQL.

## Funcionalidades existentes

- `V001`: cria `CLINIC`.
- `V002`: cria `USERS`, FK de clínica, check de papel e índice funcional único sobre `LOWER(login)`.
- `V003`: cria `PATIENT`, código único e FK restritiva de clínica.
- `V004`: cria `CLINIC_UNIT`.
- `V005`: cria `SERVICE_OFFERING`.
- `V006`: cria `PROFESSIONAL`.
- `V007`: cria a associação entre profissionais e serviços.
- `V008__create_table_scheduling.sql`: cria a estrutura de agendamentos ainda com o nome físico legado `SCHEDULING`.
- `V009`: renomeia a tabela para `APPOINTMENT`, a coluna temporal legada para `appointment_date` e os nomes físicos associados.
- `V010`: adiciona status de clínica/unidade, tipo de unidade, vínculo exclusivo do profissional com unidade/usuário, vínculo paciente-unidade e unicidades condicionais de `ADMIN` e MATRIZ.
- `V012`: cria `SERVICE_PACKAGE` e `SERVICE_PACKAGE_WEEK_DAY`, isolados por clínica, com FKs compostas para unidade, serviço e criador, preço/sessões validados e chave composta que recusa dia repetido.
- `V017`: restringe `SERVICE_OFFERING.capacity` ao intervalo de 1 a 10, abortando antes quando a massa existente contém valor fora do domínio.
- `V018`: cria `PATIENT_IMPORT_REFERENCE` e
  `APPOINTMENT_IMPORT_REFERENCE`, com unicidade por clínica/fonte, FKs compostas
  de tenant e índices para paciente/appointment; também torna `(clinic_id, id)`
  uma chave candidata de `APPOINTMENT` para a FK composta.
- `V019`: adiciona o limite de usuários ativos por clínica e o estado ativo de
  contas `USER`.
- `V020`: adiciona `SUPER_ADMIN_GLOBAL`, permite conta global sem clínica/unidade
  e mantém vínculos obrigatórios para `ADMIN` e `USER`.

`V012__create_service_packages.sql` não cria contrato de paciente, série de agendamentos ou ocorrências: esse modelo é reservado para a SPEC 02.

Os identificadores usam `UUID` nativo. `pathology` usa `jsonb`; `starts_at`, `created_at` e `updated_at` de agendamento usam `timestamptz` (`TIMESTAMP WITH TIME ZONE`). Campos que representam data/hora local sem deslocamento permanecem `TIMESTAMP WITHOUT TIME ZONE`/`TIME WITHOUT TIME ZONE`.

## Dependências internas e externas

- Internas: entidades e repositories devem permanecer compatíveis com esse schema.
- Externas: Flyway `11.14.1`, módulo `flyway-database-postgresql` e PostgreSQL 18 no ambiente validado.

## Módulos relacionados

`model/appointment`, `model/clinic`, `model/user`, `model/patient`, `repository` e `application.yaml`.

## Pontos de entrada

- Flyway executa os arquivos por versão durante a inicialização da aplicação.

## Fluxos de entrada

Startup -> conexão PostgreSQL -> histórico Flyway -> migrations pendentes em ordem -> schema validado pelo Hibernate/JPA.

`application.yaml`, `application-homo.yaml` e `application-prod.yaml` carregam apenas `classpath:db/migration`. O profile `test` e o Compose incluem `classpath:db/seed/dev` para disponibilizar as seeds repetíveis somente no ambiente local/de teste.

## Pré-verificação e upgrade para V010

Antes de aplicar V010 em uma base com dados, execute a consulta somente leitura
[`docs/sql/preflight-estrutura-clinica-matriz-vinculos.sql`](../../../../../docs/sql/preflight-estrutura-clinica-matriz-vinculos.sql).
O relatório procura:

- clínica sem unidade;
- clínica com zero ou múltiplos usuários `ADMIN`;
- clínica com mais de uma candidata a MATRIZ;
- profissional usado em appointments de mais de uma unidade.

A migration atribui `ATIVO` aos registros anteriores. Uma clínica com somente
uma unidade recebe `MATRIZ`; pacientes recebem todos os vínculos comprovados por
appointments e, quando não têm histórico, recebem a MATRIZ. Um profissional
usado em uma única unidade recebe essa unidade e um profissional sem histórico
recebe a MATRIZ.

Dados ambíguos não são resolvidos por ordem, nome ou UUID: V010 aborta antes de
tornar os campos obrigatórios. A única exceção é o mapeamento explícito da seed
de desenvolvimento, revisado no relatório de 2026-11-08:

- `60000000-0000-4000-8000-000000000001` permanece como `MATRIZ`;
- `60000000-0000-4000-8000-000000000002` é preservada como `FILIAL`;
- `30000000-0000-4000-8000-000000000001` fica vinculado à FILIAL, onde possui
  a maioria dos appointments; o appointment histórico existente na MATRIZ não é
  reescrito nem excluído;
- `30000000-0000-4000-8000-000000000002` fica vinculado à MATRIZ indicada por
  seu histórico.

Após o saneamento de uma base real, repita a pré-verificação antes de liberar a
migration. Não use alteração de V001--V009 nem `flyway repair` para contornar uma
falha de V010.

### Verificação observada

Em 2026-11-08, o upgrade V009→V010 foi executado em PostgreSQL descartável com
as versões anteriores das oito seeds. A segunda unidade e os seis appointments
foram preservados. A instalação limpa aplicou V001--V010 e nove seeds repetíveis;
o Hibernate concluiu `ddl-auto=validate`. O roteiro transacional
[`docs/sql/verify-v010-clinic-structure.sql`](../../../../../docs/sql/verify-v010-clinic-structure.sql)
confirmou a rejeição de segunda MATRIZ, segundo `ADMIN` e vínculos de
profissional/paciente com unidade de outra clínica, terminando com `ROLLBACK`.

## Arquivos críticos

- `V001__create_table_clinic.sql`.
- `V002__create_table_users.sql`.
- `V003__create_table_patient.sql`.
- `V004__create_table_clinic_unit.sql`.
- `V005__create_table_service_offering.sql`.
- `V006__create_table_professional.sql`.
- `V007__create_table_professional_service.sql`.
- `V008__create_table_scheduling.sql`.
- `V009` de rename compatível para `APPOINTMENT`.
- `V010__add_clinic_structure_and_unit_links.sql`.
- `V017__limit_service_offering_capacity.sql`.
- `V018__create_patient_appointment_import_references.sql`.
- `../seed/dev/R__001_seed_clinic.sql` até `../seed/dev/R__009_seed_patient_unit.sql` (dados opcionais de desenvolvimento).

## Regras confirmadas para evolução do módulo

- Novas migrations devem introduzir `AppointmentSeries` e `AppointmentEvent` e manter os campos de tenant/auditoria consistentes.
- O enum persistido deve migrar para `AGENDADO`, `CONFIRMADO`, `EM_ATENDIMENTO`, `CONCLUIDO`, `CANCELADO`, `FALTA` e `REMARCADO` sem perder registros existentes.
- Agendamento passa a guardar unidade, serviço, profissional opcional, início com fuso explícito, duração e preço aplicados e vínculos de remarcação/série.
- As FKs de `APPOINTMENT` devem continuar restritivas para preservar o histórico.
- A `V009` produz `pk_appointment`, `uk_appointment_clinic_idempotency`, FKs `fk_appointment_*`, checks `chk_appointment_*` e índices `idx_appointment_*`.
- Unicidades confirmadas: e-mail e CPF/CNPJ do contratante na plataforma; CPF do paciente e CPF/CREFITO do profissional por tenant.
- Migrations aplicadas permanecem imutáveis; toda correção ocorre em uma nova versão com teste de upgrade.

## Observações técnicas e débitos identificados

- A evolução do check de `APPOINTMENT.status` deve permanecer sincronizada com `AppointmentStatus`.
- Paciente não possui índice/unique de nome ou composto por clínica; a regra de duplicidade existe apenas na aplicação.
- A seed repetível `R__008_seed_scheduling.sql` conserva o nome histórico por compatibilidade; seu conteúdo opera sobre `APPOINTMENT` depois da V009.
- A clínica e os demais dados de demonstração pertencem às seeds de desenvolvimento, não às migrations de schema.
- O conjunto atual de migrations constrói um schema PostgreSQL novo; não converte o banco, o histórico Flyway, os dados nem o volume MySQL anterior. Preservação de dados exige exportação, transformação e importação explícitas.
- Não use `flyway repair` cegamente para aceitar checksums do histórico anterior: o comando só ajusta metadados e não converte schema ou dados. Confirme o banco alvo e o histórico esperado antes de qualquer reparo.
- Depois que as migrations PostgreSQL forem aplicadas em um ambiente, seus nomes e conteúdos devem permanecer imutáveis; correções futuras devem entrar em uma nova versão e ser testadas tanto em banco vazio quanto em upgrade.
- Novos campos/enum persistentes devem ser adicionados somente por nova migration; migrations aplicadas não devem ser editadas.
