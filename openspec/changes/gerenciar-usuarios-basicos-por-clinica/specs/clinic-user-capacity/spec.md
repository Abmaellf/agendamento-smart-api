# Spec Delta

## Purpose

Controla quantas contas básicas ativas uma clínica pode manter, preservando a separação entre a cota da clínica e as permissões de seus administradores.

## ADDED Requirements

### Requirement: Cada clínica tem cota inicial de dois usuários básicos ativos
O sistema MUST manter uma cota inteira positiva `maxActiveUsers` por clínica, iniciada em 2. Apenas contas `USER` ativas da clínica MUST consumir a cota; a conta `ADMIN` não MUST consumi-la. A conta inicial de atendente MUST entrar na contagem.

#### Scenario: Clínica recém-cadastrada
- **WHEN** o cadastro inicial criar a clínica, o atendente `USER` e o administrador `ADMIN`
- **THEN** a cota MUST ser 2 e a contagem ativa MUST ser 1

#### Scenario: Contas existentes na atualização
- **WHEN** uma base existente receber a cota inicial
- **THEN** as contas existentes MUST permanecer ativas e nenhuma MUST ser removida, mesmo que a contagem já exceda 2

### Requirement: Criação e reativação respeitam a cota de modo atômico
O sistema MUST impedir a criação ou reativação de `USER` quando a contagem ativa da clínica alcançar `maxActiveUsers`, inclusive em operações concorrentes. O excesso MUST responder HTTP 409 com código `USER_LIMIT_REACHED`, sem criar ou reativar a conta.

#### Scenario: Segunda conta básica
- **WHEN** uma clínica com um `USER` ativo e cota 2 criar outro `USER`
- **THEN** a criação MUST ser concluída e a contagem ativa MUST passar a 2

#### Scenario: Cota cheia
- **WHEN** um administrador tentar criar ou reativar `USER` em clínica com contagem ativa igual à cota
- **THEN** a API MUST responder `USER_LIMIT_REACHED` e preservar os registros

#### Scenario: Criações concorrentes disputam a última vaga
- **WHEN** duas criações válidas disputarem uma única vaga na mesma clínica
- **THEN** no máximo uma MUST ser concluída e a contagem ativa MUST permanecer dentro da cota

#### Scenario: Desativação libera vaga
- **WHEN** um `USER` ativo for desativado
- **THEN** a contagem ativa MUST diminuir e uma criação ou reativação posterior MUST poder usar a vaga

### Requirement: O administrador da clínica consulta a ocupação mas não altera a cota
A API MUST fornecer a cota e a contagem de `USER` ativos ao `ADMIN` da própria clínica para apresentação da gestão. A API desta fase MUST não oferecer operação de alteração da cota por `ADMIN` ou `USER` da clínica.

#### Scenario: Consulta administrativa
- **WHEN** o administrador consultar a gestão de usuários da sua clínica
- **THEN** a resposta MUST informar `activeCount` e `maxActiveUsers` daquela clínica

#### Scenario: Tentativa de ampliar a cota no cadastro
- **WHEN** um cliente enviar `maxActiveUsers` no cadastro ou atualização de um usuário
- **THEN** o campo MUST ser ignorado ou rejeitado sem alterar a cota persistida
