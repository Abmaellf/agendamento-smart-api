# Tasks

## 1. Consolidar o schema em um baseline

- [x] 1.1 Inventariar o estado efetivo de `V001`–`V020` e comparar tabelas, colunas, enums/status, constraints, índices, FKs e checks com as entidades/configuração atuais; verificar a matriz de cobertura registrada em um artefato de revisão antes de remover arquivos.
- [x] 1.2 Criar `V001__create_current_schema.sql` em ordem de dependência, preservando o contrato final de clínica/unidade, usuários, pacientes, profissionais, serviços, appointments, pacotes, sessões, importações e autenticação; verificar que o SQL é aceito em PostgreSQL vazio.
- [x] 1.3 Remover os arquivos históricos V001–V020 do classpath ativo e atualizar o README de migrations para explicar o baseline, a quebra deliberada do histórico da simulação e a regra de novas versões futuras; verificar que não restam versões antigas descobertas pelo Flyway.

## 2. Reduzir e ordenar as seeds de desenvolvimento

- [x] 2.1 Consolidar clínica/unidades em um primeiro seed e usuários/pacientes em um segundo, mantendo IDs, credenciais locais documentadas, `ON CONFLICT` e vínculos de tenant; verificar execução em base vazia e segunda execução sem duplicidade.
- [x] 2.2 Consolidar serviços, profissionais e vínculos profissional-serviço em um terceiro seed; verificar que todas as FKs e constraints de clínica/unidade são satisfeitas.
- [x] 2.3 Consolidar appointments e vínculos paciente-unidade derivados em um quarto seed, preservando datas relativas, idempotency keys e status atuais; verificar que os appointments são criados somente depois dos recursos dependentes.
- [x] 2.4 Remover os nove arquivos de seed anteriores e atualizar os READMEs de recursos e banco com a nova sequência e a advertência de uso exclusivo em `test`; verificar que `homo`/`prod` continuam sem o caminho de seeds.

## 3. Atualizar operação, Docker e configuração

- [x] 3.1 Revisar `application*.yaml`, `docker-compose.yml` e documentação de profiles para confirmar que `test` carrega migrations + seeds e `homo`/`prod` carregam somente migrations; verificar `docker compose config --quiet` e inspeção dos locais Flyway resolvidos.
- [x] 3.2 Criar `docs/RESET_E_EXECUCAO_MIGRATIONS_DOCKER.md` com pré-requisitos, confirmação de ambiente descartável, backup/exportação, `docker compose down` versus `down -v`, subida limpa, logs, histórico Flyway, validação JPA/API, reexecução idempotente e troubleshooting; verificar cada comando em uma base local descartável ou marcar explicitamente o que exige Docker/segredo local.
- [x] 3.3 Atualizar README principal e documentação de banco para apontar para o runbook e deixar explícito que a simulação não é produção, que o volume removido não é recuperável pelo Compose e que `flyway repair` não converte dados; verificar ausência de instrução que permita reset destrutivo em ambiente persistente.

## 4. Validar a instalação consolidada

- [x] 4.1 Recriar a base descartável com o procedimento documentado e iniciar API/PostgreSQL com `test`; verificar logs de sucesso do Flyway/Hibernate, existência das tabelas e presença de uma única cópia dos dados determinísticos.
- [x] 4.2 Reiniciar a API sem remover o volume e verificar que migrations/seeds repetíveis terminam sem duplicidade, erro de checksum ou violação de FK.
- [x] 4.3 Executar `./mvnw clean verify` e os testes de integração disponíveis com PostgreSQL; verificar que o build passa e que nenhuma falha é ocultada por `flyway repair`.
- [x] 4.4 Executar uma verificação com profile sem seeds e consultar o histórico/tabelas para confirmar que `homo`/`prod` não inserem dados de demonstração; verificar o cenário de isolamento de seeds da spec.

## Workflow follow-up

- Validar a change com `openspec validate consolidar-migrations-e-seeds --strict`.
- Sincronizar a capability para `openspec/specs/` somente após a implementação e as verificações observadas.
- Arquivar a change concluída preservando os arquivos históricos no diretório de archive/commit conforme o fluxo do projeto.
