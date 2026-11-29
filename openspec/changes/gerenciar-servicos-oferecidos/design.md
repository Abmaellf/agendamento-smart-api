# Design

## Context

O domínio já possui a entidade `SERVICE_OFFERING`, vinculada à clínica, com
`name`, `duration_minutes`, `price` e `capacity`. A API expõe
`GET /api/services` como catálogo em envelope `{ content }` para agenda,
profissionais e pacotes, além de um `PUT /api/services/{id}` que hoje altera
somente duração e preço. Não existe endpoint de criação, detalhe, listagem
administrativa paginada ou exclusão.

## Goals / Non-Goals

**Goals:**

- Entregar um contrato administrativo completo para o catálogo de serviços sem
  quebrar os consumidores do catálogo operacional.
- Manter autorização, escopo de clínica e integridade referencial no backend.
- Garantir que mudanças no cadastro não reescrevam snapshots de agendamentos.

**Non-Goals:**

- Introduzir status ativo/inativo, arquivamento lógico ou cadastro por unidade.
- Alterar o modelo de profissionais, pacotes, agendamentos ou contratos.
- Reunificar o catálogo operacional e a tela administrativa em um contrato que
  force mudanças nos consumidores existentes.

## Decisions

### Contrato HTTP administrativo separado

O CRUD administrativo será exposto em `/api/service-offerings`:

| Operação | Contrato |
| --- | --- |
| Listar/filtrar | `GET /api/service-offerings?page&size&name&durationMinutes&capacity` |
| Detalhar | `GET /api/service-offerings/{id}` |
| Criar | `POST /api/service-offerings` |
| Editar | `PATCH /api/service-offerings/{id}` |
| Excluir | `DELETE /api/service-offerings/{id}` |

A lista retorna `content`, `page`, `size`, `totalElements`, `totalPages` e
`last`. O corpo de criação/edição contém `name`, `durationMinutes`, `price` e
`capacity`; as respostas retornam esses campos e o identificador. Todas as
rotas administrativas exigem `ADMIN` e resolvem a clínica pela sessão.

`GET /api/services` permanece com o envelope de catálogo atual e acessível aos
papéis que já o utilizam. O `PUT /api/services/{id}` legado continua aceito
durante esta change e deve delegar às mesmas regras de domínio, enquanto a
interface administrativa usa o contrato novo.

### Validação de domínio e banco

O serviço de domínio valida nome normalizado não vazio, unicidade por clínica,
duração de 1 a 480 minutos, preço não negativo com escala 2 e capacidade de 1
a 10. A API retorna erros de campo para entrada inválida e um código estável
para nome duplicado.

Como a constraint atual do banco garante somente `capacity >= 1`, será criada
uma migration Flyway que também garanta `capacity <= 10`, depois de verificar
que a massa existente não contém valores fora do novo limite. A constraint de
nome por clínica existente permanece a última barreira contra concorrência.

### Exclusão protegida por relações

Antes de excluir, o serviço verifica referências em `PROFESSIONAL_SERVICE`,
`SCHEDULING`/`APPOINTMENT`, `SERVICE_PACKAGE` e `PACKAGE_CONTRACT`. Se houver
qualquer referência, responde conflito `SERVICE_IN_USE`; a foreign key continua
sendo a proteção final contra corrida entre a consulta e a exclusão. Não será
usado cascade nem remoção de vínculos.

### Preservação de histórico

O modelo de agendamento já grava duração e preço no próprio registro. Editar
um serviço atualiza apenas o catálogo para novas operações; não haverá query
de propagação para agendamentos, pacotes ou contratos. IDs e relações de
serviço permanecem estáveis durante a edição.

## Risks / Trade-offs

- [Risco: uma relation nova seja criada sem entrar na verificação de exclusão]
  → Centralizar a operação de exclusão no serviço de domínio, manter foreign
  keys `RESTRICT` e cobrir as relações conhecidas com teste de integração.
- [Risco: clientes antigos dependam do `PUT /api/services/{id}` parcial]
  → Preservar a rota e seu payload durante a change, compartilhando validações
  sem exigir migração dos consumidores.
- [Risco: a migration de capacidade encontre dados maiores que 10]
  → Executar consulta de pré-validação antes da migration; se houver dados
  inválidos, bloquear a aplicação da migration e registrar o caso, sem apagar
  ou converter dados automaticamente.
- [Risco: exclusão física não permite remover serviços históricos]
  → Exibir conflito claro e preservar o registro; arquivamento lógico fica
  explicitamente separado para uma decisão futura.

## Migration Plan

1. Adicionar e validar a migration da constraint de capacidade no banco da API.
2. Publicar o contrato administrativo e os testes de autorização, escopo,
   validação, CRUD e integridade.
3. Preservar o catálogo operacional existente e documentar o contrato legado.
4. Verificar `./mvnw clean verify` e
   `openspec validate gerenciar-servicos-oferecidos --strict`.

A migration é compatível com valores válidos; se já aplicada, não deve ser
revertida destrutivamente para restaurar valores fora do domínio.
