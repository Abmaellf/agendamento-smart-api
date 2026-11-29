# Spec Delta

## Purpose

Permite que administradores mantenham, consultem e protejam o catálogo de
serviços oferecidos da clínica, sem romper os vínculos usados por agenda,
profissionais e pacotes.

## ADDED Requirements

### Requirement: A gestão de serviços é exclusiva e escopada à clínica

O sistema MUST permitir que somente `ADMIN` crie, edite e exclua serviços da
própria clínica. A API MUST validar o papel e a clínica em toda operação.

#### Scenario: ADMIN gerencia serviço da própria clínica

- **WHEN** uma pessoa `ADMIN` consultar ou modificar um serviço da própria clínica
- **THEN** o sistema MUST executar a operação dentro do escopo da sessão

#### Scenario: BASIC tenta modificar serviço

- **WHEN** uma pessoa `BASIC` tentar criar, editar ou excluir um serviço
- **THEN** a API MUST recusar a operação e a tela MUST não oferecer controles de mutação

#### Scenario: Serviço de outra clínica

- **WHEN** uma pessoa autenticada informar o identificador de um serviço de outra clínica
- **THEN** o sistema MUST recusar a operação sem revelar os dados do serviço

### Requirement: O serviço possui dados válidos e nome único por clínica

Cada serviço MUST possuir identificador, nome não vazio, duração inteira de 1 a
480 minutos, preço não negativo com duas casas decimais e capacidade inteira de
1 a 10. O nome MUST ser único dentro da clínica.

#### Scenario: Cadastro válido

- **WHEN** um `ADMIN` enviar nome, duração, preço e capacidade válidos
- **THEN** o sistema MUST persistir o serviço e retornar seus dados normalizados

#### Scenario: Campo fora do domínio

- **WHEN** a criação ou edição receber nome vazio, duração fora do intervalo, preço negativo, preço com precisão inválida ou capacidade fora de 1 a 10
- **THEN** o sistema MUST rejeitar a operação sem persistir alteração parcial

#### Scenario: Nome duplicado na clínica

- **WHEN** um `ADMIN` tentar criar ou renomear um serviço para um nome já usado na mesma clínica
- **THEN** o sistema MUST rejeitar a operação e informar conflito de unicidade

### Requirement: O CRUD administrativo retorna o contrato do serviço

O sistema MUST oferecer consulta paginada com filtros de nome, duração e
capacidade, consulta por identificador, criação, edição e exclusão do serviço.
As respostas MUST identificar o serviço e retornar nome, duração, preço e
capacidade.

#### Scenario: Listagem filtrada

- **WHEN** um `ADMIN` aplicar um ou mais filtros válidos
- **THEN** o sistema MUST retornar somente os serviços da clínica que atendam conjuntamente aos critérios, com conteúdo e metadados de paginação

#### Scenario: Consulta de detalhe

- **WHEN** um `ADMIN` solicitar um serviço da própria clínica
- **THEN** o sistema MUST retornar o registro completo sem alterar relações existentes

#### Scenario: Criação e edição

- **WHEN** um `ADMIN` concluir uma criação ou editar um serviço existente com dados válidos
- **THEN** o sistema MUST retornar o registro persistido com o mesmo identificador na edição

### Requirement: Exclusão respeita as relações existentes

O sistema MUST permitir exclusão física somente quando o serviço não possuir
referências em profissionais, agendamentos, pacotes ou contratos relacionados.
Não MUST existir exclusão em cascata para viabilizar a operação.

#### Scenario: Exclusão de serviço sem referências

- **WHEN** um `ADMIN` excluir um serviço sem registros relacionados
- **THEN** o sistema MUST remover o serviço e responder com sucesso

#### Scenario: Exclusão de serviço referenciado

- **WHEN** um `ADMIN` excluir um serviço usado por qualquer relação existente
- **THEN** o sistema MUST rejeitar a operação com conflito `SERVICE_IN_USE`, sem remover o serviço, desassociar registros ou alterar históricos

### Requirement: O catálogo operacional permanece compatível

A gestão administrativa MUST preservar a consulta de serviços usada por
agenda, profissionais e pacotes. Alterações futuras no cadastro MUST não
reescrever duração ou preço já gravados em agendamentos existentes.

#### Scenario: Seleção de serviço na agenda

- **WHEN** uma pessoa autorizada carregar o catálogo para criar agendamento
- **THEN** a API MUST continuar retornando serviços da clínica no contrato de catálogo existente

#### Scenario: Atualização do catálogo

- **WHEN** um `ADMIN` alterar duração, preço ou capacidade de um serviço
- **THEN** os agendamentos já persistidos MUST conservar os valores históricos usados na criação

### Requirement: Falhas de domínio têm contratos estáveis

A API MUST devolver erro de validação para campos inválidos, conflito de
unicidade para nome duplicado e conflito `SERVICE_IN_USE` para exclusão de
serviço referenciado, sem expor dados de outra clínica.

#### Scenario: Erro de domínio identificável

- **WHEN** a API rejeitar uma entrada inválida, um nome duplicado ou a exclusão de um serviço referenciado
- **THEN** o sistema MUST retornar o status e o código de erro correspondente sem persistir uma alteração parcial
