# Spec Delta

## MODIFIED Requirements

### Requirement: Listagem paginada pública

`GET /patient/list` MUST exigir autenticação, devolver `content`, `page`, `size`, `totalElements`, `totalPages` e `last`, e MUST aceitar filtros opcionais por nome, unidade e situação dentro do escopo do principal autenticado.

#### Scenario: Visitante lista pacientes

- **WHEN** cliente não autenticado chama `GET /patient/list`
- **THEN** a API MUST rejeitar a chamada sem retornar pacientes

#### Scenario: ADMIN lista a própria clínica

- **WHEN** um `ADMIN` autenticado chama `GET /patient/list`
- **THEN** recebe somente pacientes da própria clínica, podendo filtrar por `name`, `unitId` e `status` válidos

#### Scenario: ADMIN filtra por unidade própria

- **WHEN** um `ADMIN` informa `unitId` de uma unidade da própria clínica
- **THEN** a página MUST conter somente pacientes vinculados àquela unidade e MUST preservar os metadados de paginação

#### Scenario: USER lista a unidade associada

- **WHEN** um `USER` autenticado chama `GET /patient/list` com ou sem `unitId`
- **THEN** recebe somente pacientes vinculados à unidade associada e um `unitId` divergente MUST ser rejeitado ou não MUST ampliar o resultado

#### Scenario: Filtro de situação

- **WHEN** o cliente informa `status=ATIVO` ou `status=INATIVO`
- **THEN** a API MUST retornar somente pacientes com a situação solicitada e MUST rejeitar valores de status desconhecidos

### Requirement: Cadastro de paciente por ADMIN

`POST /patient/save` MUST exigir `ADMIN`, usar a clínica do usuário autenticado e receber uma lista não vazia de `unitIds` dessa clínica. Se `clinicId` legado for enviado, MUST coincidir com a clínica autenticada. O serviço MUST converter o nome para maiúsculas e persistir o paciente com seus vínculos de unidade. A verificação atual de nome duplicado permanece global nesta fase.

#### Scenario: Novo paciente

- **WHEN** administrador envia nome ainda não encontrado e pelo menos uma unidade de sua clínica
- **THEN** recebe DTO com ID, nome em maiúsculas, ID da clínica autenticada e vínculos às unidades informadas

#### Scenario: Nome já encontrado

- **WHEN** administrador envia nome que já existe na base
- **THEN** o serviço lança `PatientAlreadyExistsException`

#### Scenario: Unidade de outra clínica

- **WHEN** administrador informa `unitId` de unidade pertencente a outra clínica
- **THEN** a API rejeita o cadastro sem criar vínculo ou paciente na outra clínica

#### Scenario: Nenhuma unidade

- **WHEN** administrador omite `unitIds` ou envia uma lista vazia
- **THEN** a API rejeita o cadastro sem criar paciente

### Requirement: Paciente pertence a uma clínica e a suas unidades

Cada paciente MUST pertencer a exatamente uma clínica e a uma ou mais unidades dessa clínica. Um paciente pode ser vinculado a várias unidades da mesma clínica, mas MUST NOT ser vinculado a unidade de outra clínica.

#### Scenario: Paciente em duas unidades da mesma clínica

- **WHEN** paciente é vinculado a duas unidades da clínica à qual pertence
- **THEN** os dois vínculos são mantidos sob essa única clínica

#### Scenario: Associação entre clínicas

- **WHEN** uma operação tenta acrescentar ao paciente uma unidade de clínica diferente
- **THEN** o novo vínculo é rejeitado e os vínculos válidos permanecem

## ADDED Requirements

### Requirement: A API expõe detalhe autorizado de paciente
`GET /patient/{id}` MUST retornar os dados do paciente somente quando o registro estiver no escopo de clínica e unidade do principal autenticado.

#### Scenario: ADMIN consulta detalhe próprio
- **WHEN** um `ADMIN` autenticado consulta um paciente da própria clínica
- **THEN** a API MUST retornar o paciente com `id`, `code`, `name`, `clinicId`, `unitIds`, `createdAt` e `status`

#### Scenario: USER consulta paciente fora da unidade
- **WHEN** um `USER` consulta paciente não vinculado à sua unidade associada
- **THEN** a API MUST responder recurso não encontrado no escopo autorizado sem revelar se o registro existe

#### Scenario: Detalhe anônimo
- **WHEN** cliente não autenticado consulta `GET /patient/{id}`
- **THEN** a API MUST rejeitar a chamada

### Requirement: A API permite editar dados administrativos do paciente
`PATCH /patient/{id}` MUST permitir a `ADMIN` atualizar nome e vínculos de unidade, derivar a clínica da sessão e validar todo o payload antes de persistir.

#### Scenario: ADMIN edita paciente
- **WHEN** um `ADMIN` envia nome válido e unidades da própria clínica para um paciente do seu escopo
- **THEN** a API MUST persistir os dados, manter o mesmo `id` e retornar a representação atualizada

#### Scenario: Edição com unidade estrangeira
- **WHEN** o payload de edição contém unidade de outra clínica
- **THEN** a API MUST rejeitar a operação, não alterar vínculos e retornar erro de recurso fora do escopo

#### Scenario: Edição por USER
- **WHEN** um `USER` tenta editar um paciente
- **THEN** a API MUST rejeitar a mutação por falta de permissão e MUST não alterar o registro

#### Scenario: Edição duplicada
- **WHEN** a edição usa nome pertencente a outro paciente segundo a regra de duplicidade vigente
- **THEN** a API MUST rejeitar o payload e MUST preservar os dados atuais

### Requirement: A API permite ativar e inativar sem exclusão física
`PATCH /patient/{id}/status` MUST aceitar a situação desejada de um paciente no escopo do `ADMIN`, manter os dados persistidos e refletir `ATIVO` ou `INATIVO` nas consultas.

#### Scenario: ADMIN inativa paciente
- **WHEN** um `ADMIN` envia `{ "active": false }` para paciente da própria clínica
- **THEN** a API MUST persistir a inativação e retornar `status` igual a `INATIVO`

#### Scenario: ADMIN reativa paciente
- **WHEN** um `ADMIN` envia `{ "active": true }` para paciente inativo da própria clínica
- **THEN** a API MUST persistir a ativação e retornar `status` igual a `ATIVO`

#### Scenario: Paciente inativo filtrado
- **WHEN** o cliente consulta a listagem com `status=INATIVO`
- **THEN** a API MUST incluir o paciente inativado sem removê-lo da base ou dos vínculos históricos

#### Scenario: USER tenta alterar situação
- **WHEN** um `USER` tenta chamar `PATCH /patient/{id}/status`
- **THEN** a API MUST rejeitar a mutação e MUST manter a situação atual

### Requirement: Pacientes não são excluídos fisicamente
A API MUST não oferecer exclusão física de pacientes e MUST preservar registros ou vínculos necessários ao histórico de atendimentos.

#### Scenario: Tentativa de DELETE
- **WHEN** um cliente chama `DELETE /patient/{id}`
- **THEN** a API MUST rejeitar a operação e MUST manter o paciente e seus vínculos

#### Scenario: Consulta após inativação
- **WHEN** um paciente inativado possuir histórico de atendimento
- **THEN** a API MUST continuar permitindo sua consulta autorizada sem apagar o histórico
