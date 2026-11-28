# Design

## Context

Consulte `proposal.md` e o delta `specs/patients/spec.md`. O controller atual
expõe somente `GET /patient/list` e `POST /patient/save`; a listagem já deriva
clínica e unidade do principal, mas não recebe `unitId` para filtrar a visão do
`ADMIN`. A entidade `Patient` possui apenas código, nome, criação, clínica e
vínculos de unidade; não possui situação persistida.

O CRUD de pacotes já usa o padrão de detalhe por ID, `PATCH` de dados,
`PATCH /status`, autorização administrativa e manutenção sem exclusão física.
Essa change adotará o mesmo formato de contrato, preservando as diferenças de
domínio dos pacientes.

## Goals / Non-Goals

**Goals:**

- Tornar a consulta de pacientes filtrável por unidade e situação sem quebrar o
  isolamento por clínica/unidade.
- Oferecer detalhe, edição de dados administrativos e ativação/inativação
  server-side para o frontend.
- Migrar registros existentes para uma situação inicial ativa sem apagar dados.
- Manter respostas e erros determinísticos, testáveis e compatíveis com a
  composição tabular do frontend.

**Non-Goals:**

- Implementar prontuário, CPF, telefone, serviço principal ou status derivado de
  atendimento.
- Permitir mutações de paciente para `USER`/`BASIC` nesta change.
- Alterar a regra global atual de nomes duplicados ou criar exclusão física.
- Delegar escopo, autorização ou validação de unidade ao frontend.

## Decisions

### 1. Situação persistida como `active`, resposta legível como `status`

A entidade receberá um booleano `active` não nulo, com default `true` para
registros atuais e novos. O `PatientResponseDTO` continuará expondo o campo
`status`, mas o mapper passará a derivá-lo como `ATIVO` ou `INATIVO`. Assim, a
API mantém o formato que o frontend já conhece e o armazenamento segue o
padrão de pacotes.

`EM_ATENDIMENTO` não será persistido como situação de paciente: depende do
estado de um atendimento e não existe relação confiável no modelo atual. A
alternativa de inferi-lo do agendamento mais recente foi rejeitada por não
definir janela temporal, prioridade ou comportamento quando há conflitos.

### 2. Filtro de listagem com escopo efetivo

`GET /patient/list` receberá `UUID unitId` e `String status` opcionais, além de
`name` e paginação. O service resolverá primeiro o escopo do principal:

- `ADMIN`: clínica inteira; `unitId`, quando informado, deve pertencer à
  clínica autenticada;
- `USER`/`BASIC`: somente a unidade associada; `unitId` ausente será substituído
  pela unidade efetiva e um valor divergente resultará em recurso fora do
  escopo ou resultado não ampliado.

O repositório aplicará os predicados de clínica, unidade, nome e situação antes
do mapeamento. A consulta não carregará toda a clínica para filtrar depois no
Java. `status` desconhecido será erro de validação estruturado.

### 3. Detalhe e edição administrativa

`GET /patient/{id}` reutilizará o mesmo resolvedor de escopo da listagem. Para
`USER`, o paciente deverá possuir vínculo com a unidade associada; para
`ADMIN`, bastará pertencer à clínica.

`PATCH /patient/{id}` usará um DTO próprio com `name` e `unitIds`; não aceitará
`clinicId` como fonte de autoridade. O service carregará o paciente dentro da
clínica, validará nome e unidades em uma única transação, excluirá o próprio ID
da verificação de duplicidade e só substituirá os vínculos depois que toda a
validação passar. Código, clínica e data de criação serão imutáveis.

As mutações serão autorizadas somente para `ADMIN`, como no CRUD de pacotes.
Permitir que `USER` edite apenas sua unidade foi rejeitado nesta etapa porque
não há requisito confirmado para autoria, auditoria e impacto de uma edição
compartilhada entre unidades.

### 4. Situação por endpoint dedicado e sem DELETE

`PATCH /patient/{id}/status` receberá `{ "active": boolean }`, exigirá
`ADMIN`, atualizará apenas a situação e retornará o DTO com `ATIVO` ou
`INATIVO`. A listagem continuará incluindo ambos por padrão; o parâmetro
`status` permitirá separar os conjuntos.

Não será criado `DELETE /patient/{id}`. Pacientes podem estar referenciados por
agendamentos e precisam permanecer consultáveis no histórico. Inativação é a
operação reversível de manutenção administrativa.

### 5. Migração e compatibilidade

A migration adicionará `active BOOLEAN NOT NULL DEFAULT TRUE` à tabela `PATIENT`.
Depois da aplicação, o default poderá ser removido ou mantido conforme a
convenção do projeto, mas a coluna continuará não nula. O retorno de `status`
deixará de ser nulo para pacientes existentes; isso é uma mudança semântica
intencional e deve ser publicada junto da atualização do frontend.

Os endpoints novos são aditivos. O payload existente de `POST /patient/save`
permanece, incluindo a validação server-side de `unitIds`; nenhuma migration
remove vínculos ou altera a clínica dos registros.

## Risks / Trade-offs

- [O frontend antigo pode interpretar `status: null` como ausência e não
  conhecer `INATIVO`] → publicar o contrato com os tipos atualizados e executar
  a suíte frontend antes de habilitar as ações.
- [A regra global de nome duplicado pode impedir edição legítima em clínicas
  diferentes] → preservar o comportamento nesta change e cobrir a verificação
  excluindo o próprio paciente; uma mudança de unicidade será separada.
- [Um paciente ligado a várias unidades pode aparecer em mais de um filtro]
  → usar `distinct` na consulta e testar contagem/paginação com múltiplos
  vínculos.
- [Tentativa de alterar unidades pode deixar relações parciais] → validar
  todos os IDs e usar transação antes de substituir o conjunto persistido.
- [Deploy da API sem frontend atualizado expõe novas ações, mas não as ativa]
  → manter endpoints aditivos, coordenar releases e não remover contratos
  existentes.

## Migration Plan

1. Aplicar a migration de `active` com default verdadeiro e verificar registros
   legados.
2. Implementar mapper, filtros e consultas escopadas; validar `ADMIN`,
   `USER`/`BASIC`, clínicas distintas e múltiplas unidades.
3. Publicar detalhe, edição e status com autorização ADMIN e erros estruturados.
4. Atualizar READMEs, contrato de integração e testes de controller/service.
5. Coordenar a atualização do frontend
   `padronizar-datatable-pacientes-pacotes` e executar build, testes e
   validação OpenSpec.

Rollback: manter a coluna e os dados de situação, desabilitar os novos fluxos
no consumidor e reverter somente a exposição das ações se necessário. Não
remover a coluna nem apagar vínculos de pacientes em rollback.
