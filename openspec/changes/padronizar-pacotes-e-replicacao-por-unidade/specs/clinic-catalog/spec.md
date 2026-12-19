## ADDED Requirements

### Requirement: Catálogo expõe código de unidade autorizado

`GET /api/units` MUST retornar `code` para as unidades que o principal pode consultar.

#### Scenario: Usuário de uma unidade

- **WHEN** usuário comum consulta o catálogo
- **THEN** recebe somente sua unidade e seu código
