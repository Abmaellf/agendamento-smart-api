## ADDED Requirements

### Requirement: Código sequencial estável por clínica

Cada unidade MUST receber código textual exclusivo da clínica, iniciado em `001`, com largura mínima de três dígitos e sem renumeração. Unidades legadas MUST ser ordenadas por ID porque não há data de criação persistida. Inserções concorrentes MUST produzir códigos únicos e sequenciais.

#### Scenario: MATRIZ inicial

- **WHEN** uma nova clínica é cadastrada
- **THEN** a MATRIZ recebe código `001`

#### Scenario: Mais de 999 unidades

- **WHEN** a clínica receber a milésima unidade
- **THEN** o código será `1000`
