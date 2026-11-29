# Tasks

## 1. Contrato, persistência e domínio na API

- [x] 1.1 Criar a migration Flyway que restringe `SERVICE_OFFERING.capacity` ao intervalo de 1 a 10, executar a consulta de pré-validação da massa existente e verificar a aplicação da migration com `./mvnw -Ptest verify` sem converter ou remover dados.
- [x] 1.2 Criar DTOs, consultas paginadas, serviço de domínio e controller para `GET/POST/PATCH/DELETE /api/service-offerings`, verificando por testes de unidade e contrato os campos, metadados de página, erros de validação, unicidade por clínica e autorização `ADMIN`.
- [x] 1.3 Implementar a proteção de exclusão para referências em profissionais, `SCHEDULING`/`APPOINTMENT`, pacotes e contratos, convertendo conflito de integridade em `SERVICE_IN_USE`; verificar exclusão de registro sem referências, rejeição de registro usado e preservação das relações em testes de integração.
- [x] 1.4 Preservar `GET /api/services` e o `PUT /api/services/{id}` legado, delegando as regras compartilhadas sem alterar o envelope do catálogo; atualizar READMEs/contratos da API e verificar os testes existentes de catálogo, agenda e pacotes.

## 2. Feature frontend de Serviços oferecidos

- [x] 2.1 Criar os contratos canônicos de serviço, schema de formulário, adaptador de API e normalização da resposta paginada em `src/features/services`/`src/@types`, incluindo invalidação do catálogo após mutations; verificar testes unitários de validação e API sem duplicar o contrato de catálogo existente.
- [x] 2.2 Implementar a página administrativa com filtros de nome, duração e capacidade, grade com Nome/Duração/Preço/Capacidade/Ações, paginação, detalhe, formulário de criação/edição e confirmação de exclusão; verificar filtros, seleção, estados de carregamento/erro/vazio, preservação de contexto e mensagens de sucesso/falha em testes de página.
- [x] 2.3 Aplicar o gate visual de `ADMIN` e o comportamento de acesso `BASIC` sem tratar o frontend como autorização; verificar que `BASIC` não vê mutations, que a API continua sendo chamada com o contrato correto e que erros de escopo não expõem dados.
- [x] 2.4 Atualizar o README da feature descrevendo `SERVICE_OFFERING`, campos, filtros, endpoints administrativos, catálogo operacional, regra de exclusão referenciada e limitações; verificar que a documentação corresponde aos testes e ao contrato implementado.

## 3. Shell, rota e integração com consumidores

- [x] 3.1 Adicionar “Serviços oferecidos” ao submenu “Serviços”, registrar `/services/offerings` no layout autenticado e manter `/services/packages`; verificar estado ativo, navegação em viewport ampla/compacta e retorno informativo para acesso `BASIC` nos testes da sidebar e do roteador.
- [x] 3.2 Conectar as mutations da feature à atualização do catálogo consumido por agenda e pacotes, sem reescrever snapshots de agendamentos; verificar refetch/invalidação com os testes existentes de seletores de serviço e um cenário de alteração de preço/duração após agendamento histórico.
- [x] 3.3 Atualizar a documentação transversal e os READMEs afetados pela nova rota, responsabilidade de `src/features/services` e contrato HTTP; verificar links, nomes de rota e ausência de afirmações de acesso `BASIC` às mutations.

## 4. Verificação integrada

- [x] 4.1 Executar `npm run lint`, os testes Vitest direcionados e `npm run build` no frontend, registrando falhas preexistentes separadamente; verificar que os testes novos da feature e da shell passam.
- [x] 4.2 Executar `./mvnw clean verify` na API irmã e a suíte de integração/contrato de Serviços oferecidos, registrando dependências externas ou bloqueios reais; verificar autorização, escopo, validação, CRUD e integridade referencial.
- [x] 4.3 Executar `openspec validate gerenciar-servicos-oferecidos --strict`, revisar o diff dos artefatos e confirmar que proposal, deltas, design e tarefas refletem o escopo aprovado antes de iniciar a implementação.

## Workflow follow-up

- Após a revisão dos artefatos, iniciar explicitamente o workflow de aplicação da change.
- Depois de implementar e validar todas as tarefas, atualizar os checkboxes com evidência real e arquivar a change somente após a revisão e a validação estrita.
