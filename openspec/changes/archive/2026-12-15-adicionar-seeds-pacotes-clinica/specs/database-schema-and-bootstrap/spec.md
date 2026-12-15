# Spec Delta

## ADDED Requirements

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
