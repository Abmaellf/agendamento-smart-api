# Tasks

## 1. API de importação

- [x] 1.1 Criar parser e serviço CSV por linha com referência idempotente e isolamento por clínica; verificar testes de cabeçalho, linhas inválidas, nomes repetidos e reenvio.
- [x] 1.2 Expor endpoint ADMIN com validação de arquivo/unidade e resumo sem dados pessoais; verificar testes de permissão e contrato HTTP.
- [x] 1.3 Atualizar README dos módulos de importação no backend e verificar documentação contra o endpoint.

## 2. Frontend

- [x] 2.1 Criar mutação multipart e tipos de resumo; verificar testes do contrato do adaptador.
- [x] 2.2 Criar tela e acesso pela listagem de pacientes com unidade, CSV, estados e resultado; verificar testes RTL para ADMIN e BASIC.
- [x] 2.3 Atualizar README de pacientes/importações e verificar lint, build e testes afetados.

## 3. Integração

- [x] 3.1 Validar ambas as changes com `openspec validate importar-listagem-pacientes-csv --strict` e registrar resultados de testes backend/frontend sem enviar o CSV real.

## Evidências da entrega

- Backend: `./mvnw -q -Dtest=PatientCsvParserTest,PatientCsvImportServiceIntegrationTest,PatientCsvImportControllerIntegrationTest test` passou (4 testes, PostgreSQL descartável); após ajuste de numeração, `PatientCsvParserTest` passou novamente.
- Frontend: 4 testes direcionados passaram; `npm run lint` e `npm run build` passaram.
- `openspec validate importar-listagem-pacientes-csv --strict` passou nos dois repositórios.
- O CSV real foi inspecionado apenas para estrutura e contagem; nenhuma linha foi enviada à API ou incluída em fixture versionada.
