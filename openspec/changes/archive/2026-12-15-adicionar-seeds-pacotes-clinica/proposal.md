# Proposal

## Why

O bootstrap local já cria as duas unidades e o catálogo de serviços da clínica,
mas a tela de pacotes não recebe dados determinísticos para nenhuma delas. Uma
seed repetível permite validar o fluxo de pacotes por unidade em ambiente de
desenvolvimento sem depender de cadastro manual.

## What Changes

- Adicionar uma seed de desenvolvimento para dois pacotes de Pilates, um em cada unidade da clínica existente.
- Relacionar cada pacote à unidade, ao serviço Pilates e ao administrador já semeados.
- Persistir sessões, preço, situação ativa e dias semanais de forma idempotente.
- Manter a seed fora das migrations oficiais e sem inserir dados em `homo` ou `prod`.

## Capabilities

### New Capabilities

<!-- Nenhuma capacidade nova; a mudança amplia o bootstrap já existente. -->

### Modified Capabilities

- `database-schema-and-bootstrap`: o bootstrap de desenvolvimento passa a incluir pacotes determinísticos para as duas unidades da clínica seed.

## Impact

- Novo arquivo SQL em `src/main/resources/db/seed/dev`, executado após clínica, usuários e catálogo.
- Nenhuma alteração de endpoint, modelo de domínio ou migration de schema.
- A execução repetida deve preservar uma única linha por pacote e seus dias semanais.
