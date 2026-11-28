# Proposal

## Why

A API de pacientes já possui cadastro e listagem paginada protegida, mas não
oferece o filtro de unidade para `ADMIN` nem as operações necessárias para a
listagem administrativa tratar paciente como um catálogo semelhante a pacote.
Sem detalhe, edição e inativação server-side, o frontend precisa esconder ações
ou corre o risco de simular operações de domínio.

## What Changes

- Estender `GET /patient/list` com filtros opcionais de `unitId` e situação,
  preservando `name`, paginação e o escopo derivado do principal autenticado.
- Garantir que `ADMIN` possa consultar pacientes da própria clínica filtrando
  por unidades próprias e que `USER`/`BASIC` permaneça limitado à unidade
  associada, sem permitir ampliação por parâmetros enviados pelo cliente.
- Persistir a situação operacional do paciente como ativo/inativo, expondo
  `status` como `ATIVO` ou `INATIVO`; `EM_ATENDIMENTO` continuará sendo uma
  situação futura derivada de atendimento e não será fabricada nesta change.
- Criar `GET /patient/{id}` para detalhe autorizado do paciente.
- Criar `PATCH /patient/{id}` para edição administrativa de nome e vínculos de
  unidades, validando clínica, unidade e duplicidade sem aceitar `clinicId` como
  autoridade.
- Criar `PATCH /patient/{id}/status` para ativar/inativar paciente, mantendo o
  registro e os vínculos para preservar histórico; não criar exclusão física.
- Retornar erros estruturados para paciente inexistente/fora do escopo,
  unidade estrangeira, payload inválido, duplicidade e tentativa de mutação por
  papel sem permissão.
- Atualizar migration, DTOs, controller, service, repository, documentação e
  testes de integração da API.

As mutações de detalhe, edição e situação serão restritas a `ADMIN`, seguindo o
padrão do CRUD de pacotes. `USER`/`BASIC` continuará podendo consultar somente
o conjunto autorizado e manterá o cadastro conforme o contrato vigente; esta
change não altera essa regra de criação.

Fora de escopo: exclusão física/anonimização, prontuário, CPF/telefone,
serviço principal, status `EM_ATENDIMENTO`, alteração da política global atual
de nomes duplicados, múltiplos vínculos de unidade para usuários e mudanças no
CRUD de pacotes.

## Capabilities

### New Capabilities

Nenhuma.

### Modified Capabilities

- `patients`: ampliar listagem paginada com filtro seguro de unidade e situação,
  e adicionar detalhe, edição e ativação/inativação autorizados.

## Impact

- API: `PatientController`, `PatientService`, `PatientRepository`,
  `PatientMapper`, DTOs, entidade `Patient`, migration Flyway e documentação
  do módulo.
- Contrato HTTP: novos filtros `unitId`/situação em `GET /patient/list`, novo
  `GET /patient/{id}`, novo `PATCH /patient/{id}` e novo
  `PATCH /patient/{id}/status`; a resposta passa a informar `status` real
  (`ATIVO`/`INATIVO`) em vez de nulo.
- Dados: nova coluna de situação com default ativo para registros existentes;
  nenhum dado será removido.
- Segurança: leitura e mutação devem validar clínica e unidade no backend;
  frontend não será autoridade de tenant ou permissão.
- Frontend irmão: poderá ativar os filtros e ações da change
  `padronizar-datatable-pacientes-pacotes` após a API estar disponível.
