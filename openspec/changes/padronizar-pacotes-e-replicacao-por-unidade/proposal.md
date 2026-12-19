# Proposal

## Why

O cadastro atual aceita nome livre, fim de semana e frequência incompatível com sessões. Também não há política persistida de edição de dias, código estável de unidade nem replicação idempotente.

## What Changes

- Gerar descrição e alias do pacote a partir de sessões, serviço, dias e código sequencial da unidade.
- Validar dias úteis, frequência e política de edição no cadastro e na contratação.
- Replicar criação para unidades da mesma clínica com transação e idempotência.
- Preservar histórico e tornar pacote contratado imutável.

## Capabilities

### New Capabilities

- `service-package-management`: definição, identificação, política e replicação de pacotes.
- `package-appointment-contracts`: elegibilidade, prévia, confirmação e snapshot do contrato.

### Modified Capabilities

- `clinic-structure`: código sequencial estável das unidades.
- `clinic-catalog`: apresentação do código no catálogo autorizado.

## Impact

Migration PostgreSQL/Flyway, entidades, DTOs e serviços de unidade, pacote e contrato. O fluxo de criação de FILIAL permanece fora do escopo; o gatilho do banco codifica futuras inserções. Nenhuma migration é executada em dados compartilhados nesta preparação.
