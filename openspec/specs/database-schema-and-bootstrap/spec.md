# database-schema-and-bootstrap Specification

## Purpose

Definir um baseline reproduzível para o schema PostgreSQL e um bootstrap local
seguro, com seeds de desenvolvimento separadas dos dados e migrations oficiais.

## Requirements

### Requirement: Baseline cria o schema efetivo atual

Uma base PostgreSQL vazia MUST ser preparada por um conjunto reduzido de migrations que produza o schema efetivo atualmente exigido pela aplicação, sem depender das etapas históricas intermediárias.

#### Scenario: Instalação limpa

- **WHEN** a aplicação inicia contra um banco PostgreSQL vazio com as migrations habilitadas
- **THEN** o Flyway cria todas as tabelas, colunas, tipos, FKs, constraints, checks e índices necessários ao estado atual e a validação JPA termina sem erro

#### Scenario: Histórico antigo não é requisito

- **WHEN** uma base vazia recebe apenas o novo baseline
- **THEN** não é necessário executar nem recriar as versões históricas `V001`–`V020` individualmente

### Requirement: Baseline preserva invariantes de domínio

O schema consolidado MUST preservar as invariantes atualmente observadas para tenant/clínica, unidade, usuários, pacientes, profissionais, serviços, appointments, pacotes, sessões, importações e autenticação.

#### Scenario: Restrições do estado final

- **WHEN** uma instalação limpa é inspecionada após o bootstrap
- **THEN** existem as chaves, unicidades, FKs compostas, checks de status/capacidade/preço/duração, índices de consulta e vínculos de unidade necessários ao estado efetivo atual

#### Scenario: Estado global e contas locais

- **WHEN** o schema é criado sem dados de demonstração
- **THEN** ele permite o estado de conta global e mantém obrigatórios os vínculos de clínica/unidade para os papéis locais conforme o contrato vigente

### Requirement: Seeds de desenvolvimento são separadas e repetíveis

As seeds MUST permanecer em uma localização distinta das migrations do schema, ser carregadas somente em ambiente local/teste e poder ser executadas repetidamente sem duplicar os registros determinísticos.

#### Scenario: Execução repetida em ambiente de teste

- **WHEN** a aplicação inicia duas vezes com o profile `test` e as seeds habilitadas
- **THEN** a segunda execução termina com sucesso e mantém uma única instância de cada registro determinístico de demonstração

#### Scenario: Ambiente sem seeds

- **WHEN** a aplicação inicia com profile `homo` ou `prod` usando apenas o local de migrations
- **THEN** o schema é atualizado sem inserir usuários, pacientes, catálogo, profissionais ou appointments de demonstração

### Requirement: Ordem de bootstrap respeita dependências

Os arquivos de seed MUST estar organizados em poucos grupos funcionais cuja ordem permita inserir clínica e unidades antes dos vínculos dependentes, e catálogo/profissionais antes dos appointments.

#### Scenario: Bootstrap completo

- **WHEN** o profile local é iniciado em uma base vazia
- **THEN** todos os dados de demonstração são inseridos sem violação de FK e os vínculos paciente-unidade e profissional-serviço ficam consistentes

### Requirement: Reset destrutivo exige base descartável

O procedimento de reset MUST exigir confirmação de que o banco e o volume Docker são descartáveis e MUST orientar backup/exportação antes de qualquer remoção.

#### Scenario: Reset da simulação não oficial

- **WHEN** o operador confirma que a base é somente a simulação descartável e executa o reset documentado
- **THEN** o volume do projeto é removido, o PostgreSQL é recriado e o novo baseline/seeds podem ser aplicados do zero

#### Scenario: Dados a preservar

- **WHEN** o operador identifica dados reais, compartilhados ou não exportados
- **THEN** o procedimento bloqueia o uso de `docker compose down -v` e exige um plano separado de migração/backup

### Requirement: Execução fornece validações observáveis

O runbook MUST indicar comandos para conferir configuração Compose, saúde dos serviços, histórico Flyway, presença/ausência das seeds e validação da aplicação após o reset.

#### Scenario: Validação pós-reset

- **WHEN** o reset e a subida dos serviços terminam
- **THEN** o operador consegue confirmar `docker compose ps`, logs sem falha de Flyway, a versão instalada no histórico e a disponibilidade da API

#### Scenario: Falha durante o bootstrap

- **WHEN** uma migration, seed ou healthcheck falha
- **THEN** o runbook orienta preservar logs, não usar `flyway repair` para mascarar o erro e retornar ao estado descartável por novo reset somente se a base continuar sem dados a preservar

### Requirement: Bootstrap local semeia pacotes por unidade

As seeds de desenvolvimento MUST criar um pacote ativo de Pilates para cada uma
das duas unidades da clínica determinística, com serviço, administrador, sessões,
preço e dias semanais válidos.

#### Scenario: Base local recebe os pacotes das duas unidades

- **WHEN** o profile `test` inicia em uma base vazia com as seeds habilitadas
- **THEN** existe um pacote ativo para `Unidade Centro` e outro para `Unidade Parque do Lago`, ambos associados ao serviço `Pilates`, ao administrador da clínica e com total de 1 sessão e preço de R$ 200,00

#### Scenario: Dias e frequência do pacote são consistentes

- **WHEN** os pacotes semeados são consultados pela API
- **THEN** cada pacote contém os dias `MONDAY` e `FRIDAY`, e a frequência semanal retornada é derivada como 2

#### Scenario: Seed de pacotes é repetível

- **WHEN** o profile `test` executa as seeds mais de uma vez
- **THEN** permanece uma única instância de cada pacote determinístico e uma única linha para cada combinação pacote/dia

#### Scenario: Ambientes sem dados de desenvolvimento

- **WHEN** a aplicação inicia com profile `homo` ou `prod` usando somente `classpath:db/migration`
- **THEN** nenhum pacote de demonstração é inserido
