# Reset e execução das migrations no Docker

Este roteiro aplica o baseline `V001__create_current_schema.sql` e as quatro
seeds de desenvolvimento da simulação não oficial. Ele é destrutivo para o
volume PostgreSQL local quando usa `docker compose down -v`.

## Regra de segurança

Use `down -v` somente depois de confirmar todos os itens:

- o diretório atual é o projeto correto;
- o banco é a simulação/base local descartável;
- não existem dados reais, compartilhados ou não exportados a preservar;
- nenhum ambiente de homologação ou produção aponta para este Compose;
- qualquer backup/exportação necessário já foi concluído.

Se algum item não for verdadeiro, pare. `down -v` remove o volume nomeado
`agendamento-smart_postgresql_data` e não converte nem recupera dados. Para uma
base persistente, abra uma mudança própria de migração de dados e rollback.

## 1. Pré-requisitos e configuração

Execute na raiz do repositório:

```bash
java -version
./mvnw -version
docker version
docker compose version
docker compose config --quiet
```

Defina um segredo local para a API. Não versione valores reais:

```bash
export JWT_SECRET='<segredo-local-longo-e-aleatorio>'
```

O Compose usa, por padrão, o banco `agendamento-smart-api`, usuário `agenda`,
senha local `agenda-local-password`, PostgreSQL no serviço `postgres` e profile
Spring `test`. Para alterar esses valores, use variáveis próprias ou `.env`
local não versionado.

Antes do reset, confira o estado e o volume sem removê-los:

```bash
docker compose ps --all
docker volume ls --filter name=agendamento-smart
docker compose config --services
```

## 2. Reset da simulação

Pare e remova contêineres, rede e o volume somente após a confirmação de
segurança acima:

```bash
docker compose down -v
```

Para preservar o banco, use somente:

```bash
docker compose down
```

Essa segunda forma remove contêineres e rede, mas preserva o volume. Não use
`flyway repair` para aceitar o histórico V001–V020: `repair` altera metadados do
Flyway e não converte schema nem dados.

## 3. Subida limpa com migrations e seeds

Construa e suba a API com PostgreSQL:

```bash
docker compose up -d --build --wait
docker compose ps
docker compose logs --tail=200 postgres
docker compose logs --tail=300 api
```

O profile `test` carrega:

```text
classpath:db/migration,classpath:db/seed/dev
```

O Flyway deve aplicar uma migration versionada (`V001`) e quatro repeatables
(`R__001` até `R__005`). O Hibernate deve concluir `ddl-auto=validate` sem erro.

Para executar a API fora do Docker mantendo apenas o banco no Compose:

```bash
docker compose up -d --wait postgres

AGENDA_URL='jdbc:postgresql://localhost:5432/agendamento-smart-api' \
AGENDA_DB_USER='agenda' \
AGENDA_DB_PASSWORD='agenda-local-password' \
JWT_SECRET="$JWT_SECRET" \
./mvnw -Ptest spring-boot:run
```

Nesse fluxo, a API usa `localhost:5432`; dentro do Compose, usa
`postgres:5432`.

## 4. Validação do schema e das seeds

Confira o histórico Flyway diretamente no PostgreSQL:

```bash
docker compose exec -T postgres psql \
  --username="${AGENDA_DB_USER:-agenda}" \
  --dbname="${AGENDA_DB_NAME:-agendamento-smart-api}" \
  --command="SELECT installed_rank, version, description, type, success FROM flyway_schema_history ORDER BY installed_rank;"
```

Confira a estrutura e as quantidades determinísticas:

```bash
docker compose exec -T postgres psql \
  --username="${AGENDA_DB_USER:-agenda}" \
  --dbname="${AGENDA_DB_NAME:-agendamento-smart-api}" <<'SQL'
SELECT table_name
FROM information_schema.tables
WHERE table_schema = 'public'
ORDER BY table_name;

SELECT 'CLINIC' AS entity, COUNT(*) FROM CLINIC
UNION ALL SELECT 'CLINIC_UNIT', COUNT(*) FROM CLINIC_UNIT
UNION ALL SELECT 'USERS', COUNT(*) FROM USERS
UNION ALL SELECT 'PATIENT', COUNT(*) FROM PATIENT
UNION ALL SELECT 'SERVICE_OFFERING', COUNT(*) FROM SERVICE_OFFERING
UNION ALL SELECT 'PROFESSIONAL', COUNT(*) FROM PROFESSIONAL
UNION ALL SELECT 'APPOINTMENT', COUNT(*) FROM APPOINTMENT
UNION ALL SELECT 'PATIENT_UNIT', COUNT(*) FROM PATIENT_UNIT;
SQL
```

A execução repetida não deve duplicar registros:

```bash
docker compose restart api
docker compose logs --tail=300 api
```

Depois do restart, as mesmas quantidades devem permanecer e não pode haver
erro de checksum, violação de FK ou erro de constraint.

Valide também o build e os testes disponíveis:

```bash
./mvnw clean verify
```

## 5. Confirmar isolamento de seeds

Homologação e produção devem apontar somente para `classpath:db/migration`:

```bash
AGENDA_FLYWAY_LOCATIONS='classpath:db/migration'
```

Não passe `classpath:db/seed/dev` para `homo` ou `prod`. Para uma validação
local do profile sem seeds, mantenha o PostgreSQL descartável e execute a API
com:

```bash
SPRING_PROFILES_ACTIVE=homo \
AGENDA_FLYWAY_LOCATIONS='classpath:db/migration' \
AGENDA_URL='jdbc:postgresql://localhost:5432/agendamento-smart-api' \
AGENDA_DB_USER='agenda' \
AGENDA_DB_PASSWORD='agenda-local-password' \
JWT_SECRET="$JWT_SECRET" \
./mvnw spring-boot:run
```

O schema deve validar, mas usuários, pacientes, catálogo, profissionais e
appointments de demonstração não devem ser inseridos automaticamente.

## 6. Troubleshooting

- **Falha no Flyway ou Hibernate:** preserve os logs completos, confira o
  histórico e o nome do banco. Não execute `flyway repair` para ocultar o erro.
- **Volume antigo ou checksum inesperado:** confirme que a base é descartável,
  execute novamente `docker compose down -v` e suba os serviços do zero.
- **Dados a preservar:** não remova o volume; pare a operação e faça backup ou
  abra um plano explícito de migração.
- **Porta 5432 ocupada:** use `AGENDA_DB_PORT=5433 docker compose up -d --wait
  postgres` e ajuste a URL JDBC para `localhost:5433`.
- **API fora da rede Docker:** dentro do Compose use `postgres:5432`; fora dele
  use `localhost` e a porta publicada.
- **Segredo ausente:** defina `JWT_SECRET` antes de iniciar a API; não coloque o
  valor em migrations, seeds ou documentação versionada.

## Resultado esperado

Uma instalação limpa deve ter o baseline atual, as cinco seeds locais em ordem
de dependência, validação JPA concluída e a API disponível em `http://localhost:8080`.
O procedimento não oficial não deve ser usado como deploy de produção.
