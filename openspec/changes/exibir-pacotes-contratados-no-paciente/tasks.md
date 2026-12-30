# Tasks

## 1. Leitura paginada

- [x] 1.1 Implementar consulta paginada por paciente e unidade autorizada, com ordenação `createdAt DESC, id DESC` e metadados completos; verificar testes de serviço/repositório para duas páginas, empate, vazio, ADMIN, USER e paciente externo.
- [x] 1.2 Expor `GET /api/package-contracts` com validação de parâmetros e DTO do snapshot persistido; verificar teste de contrato HTTP para paginação, descrição histórica e recusas de escopo.

## 2. Detalhe de atendimentos

- [x] 2.1 Implementar leitura por ID com snapshot e atendimentos em sequência original, data/hora e status atuais; verificar testes para status atualizado, reagendamento e contratação de outra clínica/unidade.
- [x] 2.2 Expor `GET /api/package-contracts/{id}` sem alterar o endpoint legado de confirmação; verificar teste HTTP dos dois contratos.

## 3. Documentação e integração

- [x] 3.1 Atualizar README do controller com campos, paginação, autorização, erros e limite de sequência histórica; verificar revisão contra os testes HTTP.
- [x] 3.2 Executar testes afetados, `./mvnw test` e `openspec validate exibir-pacotes-contratados-no-paciente --strict`; registrar falhas reais antes de concluir.

## Verificação (30/12/2026)

- Os testes focados `PackageContractHistoryServiceTest` e `PackageContractControllerIntegrationTest` passaram após o ajuste final de escopo. O teste HTTP cobre paginação, empate de criação, vazio, separação entre pacientes da mesma clínica, descrição histórica após alteração/inativação do pacote, ADMIN, USER, clínica externa, status atual e o endpoint legado.
- `./mvnw test` executou 127 testes: 125 aprovados e 2 falhas em `ServicePackageControllerIntegrationTest`. Ambas esperam nomes administrativos divergentes dos gerados pelo código existente; os arquivos dessa feature não foram alterados nesta change.
- `openspec validate exibir-pacotes-contratados-no-paciente --strict` passou.
