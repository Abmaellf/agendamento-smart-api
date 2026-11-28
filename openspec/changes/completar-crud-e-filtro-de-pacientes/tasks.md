# Tasks

## 1. Situação persistida e contrato de resposta

- [x] 1.1 Reconciliar a change com `restringir-buscas-por-unidade-para-basics` e `relacionar-usuarios-unidades-clinicas`, confirmando a política vigente de `ADMIN`/`USER` e verificando `openspec status` das dependências.
- [x] 1.2 Criar migration Flyway para `PATIENT.active` não nulo com default `true`, atualizar a entidade e verificar em teste de integração que registros legados permanecem ativos e nenhum vínculo é removido.
- [x] 1.3 Atualizar DTO/mapper e documentação de paciente para retornar `status` derivado como `ATIVO` ou `INATIVO`, mantendo `EM_ATENDIMENTO` fora do contrato; verificar testes de serialização e compatibilidade do cadastro.

## 2. Listagem paginada, unidade e situação

- [x] 2.1 Estender `GET /patient/list` com `unitId` e `status`, validar valores e preservar `name`, paginação e envelope; verificar parâmetros omitidos, filtro por nome, situação inválida e metadados.
- [x] 2.2 Aplicar escopo server-side: `ADMIN` pode filtrar unidades da própria clínica e `USER`/`BASIC` permanece preso à unidade associada; verificar duas clínicas, duas unidades, parâmetro divergente, ausência de associação e paciente com múltiplos vínculos.
- [x] 2.3 Atualizar consultas/repositório para filtrar antes do mapeamento, usar resultado distinto e manter paginação correta; verificar total, conteúdo e ausência de pacientes fora do escopo.
- [x] 2.4 Atualizar README do controller, service, repository e DTO para documentar `unitId`, `status`, autorização e exemplos sem dados sensíveis; verificar que a documentação coincide com o teste integrado da listagem.

## 3. Detalhe e edição administrativa

- [x] 3.1 Criar `GET /patient/{id}` com resolução de escopo compartilhada pela listagem, permitindo ADMIN na clínica e USER/BASIC somente na unidade associada; verificar sucesso, anônimo, clínica estrangeira e unidade fora do escopo.
- [x] 3.2 Criar DTO e `PATCH /patient/{id}` para atualizar nome e `unitIds` somente como ADMIN, preservando clínica, código e data de criação; verificar payload válido, nome vazio, lista vazia, unidade estrangeira e tentativa BASIC/USER.
- [x] 3.3 Validar duplicidade na edição excluindo o próprio paciente e executar a substituição de unidades de forma transacional; verificar que falha de validação não altera nome nem vínculos.
- [x] 3.4 Atualizar documentação e testes de controller/service para detalhe e edição, incluindo códigos de erro estruturados; verificar contrato JSON e isolamento entre clínicas.

## 4. Ativação, inativação e preservação histórica

- [x] 4.1 Criar request e `PATCH /patient/{id}/status` para ADMIN alterar somente `active`, retornando `ATIVO`/`INATIVO`; verificar ativação, inativação, paciente inexistente, clínica estrangeira e tentativa USER/BASIC.
- [x] 4.2 Garantir que pacientes inativos continuem persistidos, filtráveis e consultáveis no detalhe, sem endpoint DELETE; verificar `status=INATIVO`, histórico/vínculos e rejeição de `DELETE /patient/{id}`.
- [x] 4.3 Atualizar README do módulo, contrato HTTP e exemplos do Postman para registrar que inativação substitui exclusão física; verificar que nenhuma documentação promete remoção permanente.

## 5. Verificação integrada e coordenação

- [x] 5.1 Executar a suíte integrada de pacientes cobrindo cadastro, listagem, filtro de unidade/situação, detalhe, edição, status, escopo e duplicidade; registrar todos os comandos e resultados reais.
- [x] 5.2 Coordenar a atualização do frontend `padronizar-datatable-pacientes-pacotes` e verificar requests, rótulo de situação, ações de editar/inativar e manutenção dos filtros/paginação.
- [x] 5.3 Executar `./mvnw clean verify`, testes direcionados e `openspec validate completar-crud-e-filtro-de-pacientes --strict`; registrar falhas preexistentes ou bloqueios de ambiente separadamente.

## Workflow follow-up

- Implementar primeiro a migration e a API, depois habilitar o filtro e as ações no frontend irmão.
- Arquivar somente após concluir os testes, validar estritamente, revisar o contrato e confirmar a integração coordenada com o frontend.
