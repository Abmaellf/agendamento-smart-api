# Spec Delta

## ADDED Requirements

### Requirement: Administrador da clínica gerencia somente suas contas básicas
A API MUST oferecer a `ADMIN` autenticado `GET /api/users`, `POST /api/users`, `PATCH /api/users/{id}` e `PATCH /api/users/{id}/status` para contas `USER` da sua própria clínica. `USER` não MUST acessar essas operações. A listagem e as respostas MUST omitir senha e hash.

#### Scenario: Administrador lista contas da sua clínica
- **WHEN** `ADMIN` consultar `GET /api/users`
- **THEN** a API MUST retornar `{users, activeCount, maxActiveUsers}` da sua clínica, com contas `USER` ativas e inativas e sem conta `ADMIN`

#### Scenario: Usuário básico tenta gerir contas
- **WHEN** `USER` solicitar qualquer operação `/api/users`
- **THEN** a API MUST negar acesso sem expor dados ou alterar contas

#### Scenario: Administrador tenta alterar conta de outra clínica ou ADMIN
- **WHEN** `ADMIN` informar o ID de conta de outra clínica ou de conta `ADMIN`
- **THEN** a API MUST recusar a operação sem alterar registros

### Requirement: Criação administrativa vincula USER a uma clínica e uma unidade
`POST /api/users` MUST aceitar `login`, `password` e `unitId`, criar somente `USER` ativo na clínica do administrador e retornar HTTP 201 com dados seguros. O login MUST ser único na plataforma e a unidade MUST pertencer à mesma clínica.

#### Scenario: Criação válida
- **WHEN** `ADMIN` enviar login único, senha válida e unidade da própria clínica com vaga disponível
- **THEN** a API MUST criar `USER` ativo associado exatamente à clínica e à unidade indicadas e retornar seus dados sem senha/hash

#### Scenario: Unidade de outra clínica
- **WHEN** o cadastro informar unidade fora da clínica do administrador
- **THEN** a API MUST rejeitar a criação sem criar conta

#### Scenario: Login duplicado
- **WHEN** o cadastro informar login já existente, sem diferenciar maiúsculas e minúsculas
- **THEN** a API MUST retornar conflito sem criar conta

### Requirement: Edição administrativa preserva papel e clínica
`PATCH /api/users/{id}` MUST aceitar `login`, `unitId` e `password` opcional para atualizar um `USER` da clínica do administrador. O papel e a clínica MUST permanecer inalterados; senha omitida MUST permanecer inalterada, e senha informada MUST ser validada e codificada.

#### Scenario: Edição de login e senha
- **WHEN** `ADMIN` atualizar login, unidade da própria clínica e senha válida de seu `USER`
- **THEN** a API MUST persistir os valores, manter papel e clínica e responder com dados sem senha/hash

#### Scenario: Senha omitida
- **WHEN** `ADMIN` editar login ou unidade sem informar `password`
- **THEN** a senha anterior MUST permanecer válida

#### Scenario: Profissional vinculado impede mudança de unidade inconsistente
- **WHEN** `ADMIN` tentar mover para outra unidade um `USER` ligado a um profissional
- **THEN** a API MUST retornar HTTP 409 com `USER_UNIT_CHANGE_CONFLICT` e preservar o vínculo existente

### Requirement: Desativação e reativação são reversíveis
`PATCH /api/users/{id}/status` MUST aceitar `active` booleano e alterar apenas o estado de um `USER` da clínica do administrador. Desativação MUST preservar a conta, histórico e vínculo de unidade; reativação MUST respeitar a cota vigente.

#### Scenario: Desativação
- **WHEN** `ADMIN` enviar `active=false` para um `USER` ativo da própria clínica
- **THEN** a conta MUST permanecer cadastrada, marcada inativa e fora da contagem ativa

#### Scenario: Reativação dentro da cota
- **WHEN** `ADMIN` enviar `active=true` para seu `USER` inativo com vaga disponível
- **THEN** a conta MUST ficar ativa e voltar a consumir uma vaga

#### Scenario: Operação de status repetida
- **WHEN** `ADMIN` enviar o estado que a conta já possui
- **THEN** a API MUST manter o estado e responder com os dados atuais sem consumir vaga extra

### Requirement: Conta inativa não mantém acesso
Uma conta `USER` inativa MUST não concluir login, refresh nem requisições protegidas com token emitido antes da desativação. A conta `ADMIN` inicial permanece ativa.

#### Scenario: Login de conta inativa
- **WHEN** um `USER` inativo apresentar credenciais corretas em `/auth/login`
- **THEN** a autenticação MUST ser recusada

#### Scenario: Token anterior à desativação
- **WHEN** um `USER` inativo apresentar token ou refresh emitido antes da desativação
- **THEN** a API MUST recusar a requisição e não emitir nova sessão
