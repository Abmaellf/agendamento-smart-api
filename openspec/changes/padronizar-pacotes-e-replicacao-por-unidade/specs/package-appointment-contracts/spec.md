## ADDED Requirements

### Requirement: Dias efetivos respeitam política e elegibilidade

Prévia e confirmação MUST rejeitar pacote inativo, legado com fim de semana ou sessões insuficientes. Dias efetivos MUST ser úteis, distintos e não exceder sessões. Se `allowWeekDayEdit=false`, dias efetivos MUST ser o mesmo conjunto da definição, independente de ordem.

#### Scenario: Dias bloqueados alterados

- **WHEN** a requisição muda dias de um pacote bloqueado
- **THEN** prévia e confirmação recusam sem persistência

#### Scenario: Legado inválido

- **WHEN** a prévia referencia pacote histórico com domingo
- **THEN** a API recusa novo contrato, preservando histórico

### Requirement: Confirmação mantém snapshot e integridade

A confirmação MUST persistir descrição, dias originais, política e dias efetivos, vincular todos os atendimentos ao contrato e invalidar fingerprint após mudança da definição. Reenvio idêntico MUST devolver o contrato e IDs originais sem duplicar.

#### Scenario: Prévia antiga

- **WHEN** a definição muda após prévia
- **THEN** confirmação retorna `STALE_PACKAGE_PREVIEW` sem gravar contrato

#### Scenario: Reenvio

- **WHEN** mesma chave e requisição são reenviadas
- **THEN** os mesmos IDs de contrato e atendimentos são devolvidos
