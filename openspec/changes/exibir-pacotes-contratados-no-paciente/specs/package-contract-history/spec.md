# Spec Delta

## Purpose

Permite consultar o histórico paginado de pacotes contratados por paciente e o estado atual dos atendimentos vinculados, com isolamento de clínica e unidade.

## ADDED Requirements

### Requirement: A API lista contratações de um paciente com paginação e ordem estável

`GET /api/package-contracts` MUST exigir `patientId`, aceitar `page` e `size` e devolver uma página de contratações desse paciente com `content`, `page`, `size`, `totalElements`, `totalPages` e `last`, ordenada por `createdAt DESC, id DESC`.

#### Scenario: Mais de uma página e empate de criação
- **WHEN** o paciente possuir contratações suficientes para duas páginas, inclusive duas com o mesmo `createdAt`
- **THEN** as páginas MUST manter ordem decrescente por criação e desempate decrescente por ID, sem omitir nem repetir itens de um resultado sem escritas concorrentes

#### Scenario: Sem contratações
- **WHEN** o paciente autorizado não possuir contratações
- **THEN** a API MUST retornar uma página vazia com total zero

#### Scenario: Identificação histórica
- **WHEN** uma contratação for listada após alteração ou inativação do pacote de origem
- **THEN** o item MUST informar ID, paciente, criação, unidade, serviço, descrição contratada e total de sessões a partir dos dados da contratação, sem substituir a descrição pelo pacote atual

### Requirement: A API detalha a contratação e o estado atual de seus atendimentos

`GET /api/package-contracts/{id}` MUST devolver o snapshot da contratação e todos os atendimentos vinculados com ID, sequência, data, horário e status atual, ordenados pela sequência original.

#### Scenario: Atendimento alterado
- **WHEN** um atendimento vinculado mudar de horário ou status após a confirmação
- **THEN** a consulta MUST devolver horário e status atuais do atendimento e MUST preservar o snapshot e a quantidade contratada

#### Scenario: Contratação com atendimentos
- **WHEN** uma contratação autorizada for consultada
- **THEN** a resposta MUST identificar a contratação, paciente, pacote de origem, serviço, unidade, criação, descrição, total contratado e cada atendimento vinculado

### Requirement: As leituras de contratação respeitam clínica, unidade e paciente

A API MUST derivar a clínica e as unidades autorizadas do principal autenticado e MUST recusar listagem ou detalhe fora desse escopo sem expor dados de outro paciente, clínica ou unidade.

#### Scenario: Paciente de outra clínica ou unidade
- **WHEN** um principal solicitar histórico de paciente fora de suas unidades autorizadas ou de outra clínica
- **THEN** a API MUST recusar a consulta sem devolver contratações desse paciente

#### Scenario: Contratação de outra clínica ou unidade
- **WHEN** um principal solicitar por ID uma contratação fora de seu escopo
- **THEN** a API MUST recusar a consulta sem devolver o snapshot ou os atendimentos

#### Scenario: Usuário básico autorizado
- **WHEN** um usuário básico consultar uma contratação de paciente de sua unidade vinculada
- **THEN** a API MUST devolver apenas os dados dessa contratação autorizada
