## ADDED Requirements

### Requirement: Identificação canônica e dias úteis

Ao criar ou editar, a API MUST derivar `description` e `name` de sessões, nome do serviço em maiúsculas, frequência, abreviações de dias ordenadas e código da unidade. Pacotes novos MUST ter entre um e cinco dias úteis distintos, e sessões MUST ser ao menos a frequência. Cinco dias MUST usar `SEG A SEX`. Fim de semana MUST ser recusado.

#### Scenario: Dois dias

- **WHEN** Fisioterapia tem dez sessões na segunda e sexta da unidade 001
- **THEN** descrição e nome serão `10-FISIOTERAPIA-2-SEG E SEX-001`

#### Scenario: Cinco dias

- **WHEN** os cinco dias úteis são selecionados
- **THEN** a descrição inclui `5-SEG A SEX`

### Requirement: Política de edição de dias

Novos pacotes MUST iniciar com `allowWeekDayEdit=false` se omitido. Pacotes legados MUST preservar política efetiva verdadeira. Edição omitindo política MUST preservar valor existente. A resposta MUST expor a política.

#### Scenario: Omissão em novo pacote

- **WHEN** administrador cria pacote sem política
- **THEN** a edição dos dias fica bloqueada

### Requirement: Replicação transacional e idempotente

POST MUST aceitar destinos únicos, distintos da origem e pertencentes à clínica. Origem e cópias MUST ter condições iguais, identidade específica da unidade, e gravar atomicamente. Com replicação, `Idempotency-Key` MUST identificar autor, clínica e payload; reenvio idêntico MUST devolver os mesmos IDs, e reuso diferente MUST dar conflito.

#### Scenario: Duas unidades

- **WHEN** administrador seleciona duas unidades destino válidas
- **THEN** a resposta inclui dois `replicatedPackages` e três definições independentes são gravadas

#### Scenario: Destino externo

- **WHEN** destino não pertence à clínica
- **THEN** a operação inteira é recusada sem revelar seus dados

### Requirement: Histórico usado permanece imutável

Pacote com contrato ou atendimento vinculado MUST rejeitar alteração e status com `PACKAGE_IMMUTABLE`; legados inválidos permanecem consultáveis e inelegíveis para novas contratações.

#### Scenario: Contrato existente

- **WHEN** administrador altera um pacote contratado
- **THEN** a API retorna `PACKAGE_IMMUTABLE`
