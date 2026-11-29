# Spec Delta

## Purpose

Permite que a API receba uma planilha XLSX de uma fonte externa e importe
pacientes e appointments para a clínica autenticada sem duplicação, sem
vazamento entre tenants e sem enfraquecer o contrato manual existente.

## ADDED Requirements

### Requirement: O endpoint recebe e valida o arquivo XLSX

A API MUST expor `POST /api/imports/patients-appointments` como
`multipart/form-data` com `file` obrigatório. O arquivo MUST conter uma aba com
`Status`, `Data`, `Hora Início` e `Paciente`, com cabeçalhos normalizados sem
dependência de acentos ou capitalização.

#### Scenario: Upload válido

- **WHEN** um `ADMIN` enviar um XLSX com os cabeçalhos mínimos
- **THEN** a API MUST processar as linhas e responder `200` com resumo do lote

#### Scenario: Upload inválido

- **WHEN** o arquivo não for XLSX, estiver corrompido ou não possuir cabeçalhos mínimos
- **THEN** a API MUST responder `400` com `IMPORT_FILE_INVALID` e MUST não persistir dados

### Requirement: A importação é autorizada e escopada pela sessão

A operação MUST exigir um usuário autenticado com papel `ADMIN`. Clínica,
autoria e vínculos MUST ser derivados da sessão; `clinicId`, `tenantId` ou
identificadores equivalentes enviados pelo cliente MUST não ampliar o escopo.

#### Scenario: ADMIN importa na própria clínica

- **WHEN** um `ADMIN` autenticado enviar arquivo e unidade pertencente à própria clínica
- **THEN** todas as leituras e gravações MUST permanecer dentro dessa clínica

#### Scenario: Usuário sem permissão

- **WHEN** uma pessoa não autenticada ou com papel `USER` chamar o endpoint
- **THEN** a API MUST responder `403` e MUST não alterar pacientes, serviços ou appointments

#### Scenario: Unidade fora do tenant

- **WHEN** o request informar uma unidade de outra clínica
- **THEN** a API MUST responder `404` com `TENANT_RESOURCE_NOT_FOUND` antes de processar linhas

### Requirement: A API resolve unidade, serviço e duração padrão

O endpoint MUST usar `unitId` informado e validado ou a unidade ativa/padrão da
sessão. Deve usar `serviceId` informado e validado ou localizar/criar o serviço
`Atendimento importado` com duração 55, preço `0.00` e capacidade 10.

#### Scenario: Serviço não informado

- **WHEN** o request omitir `serviceId` e a clínica não possuir o serviço padrão
- **THEN** a API MUST criar um único serviço padrão dentro da clínica e retornar seu ID no resumo

#### Scenario: Duração derivada

- **WHEN** `Hora Início` e `Hora Fim` produzirem intervalo entre 1 e 480 minutos
- **THEN** o appointment MUST usar a duração calculada

#### Scenario: Duração incompatível

- **WHEN** `Hora Fim` estiver ausente, inválida ou produzir intervalo fora do limite
- **THEN** a API MUST usar 55 minutos e registrar aviso com o número da linha

### Requirement: A API associa pacientes por referência de origem

O sistema MUST tratar `ID paciente` como identificador textual dentro de
`sourceSystem` e da clínica. A mesma referência MUST reutilizar o paciente; sem
ID, a API MUST procurar nome normalizado na unidade e MUST rejeitar associação
ambígua sem criar appointment.

#### Scenario: Paciente novo

- **WHEN** a linha trouxer ID de origem ainda não associado e nome válido
- **THEN** a API MUST criar paciente ativo, vinculá-lo à unidade e persistir a referência

#### Scenario: Paciente repetido

- **WHEN** uma linha posterior trouxer a mesma fonte e ID de paciente
- **THEN** a API MUST reutilizar o mesmo paciente e MUST não criar duplicata

#### Scenario: IDs distintos com mesmo nome

- **WHEN** duas linhas trouxerem IDs diferentes e o mesmo nome normalizado
- **THEN** a API MUST manter referências de pacientes distintos sem colapsar a identidade pela aparência do nome

### Requirement: A API preserva status e tempo do histórico

O sistema MUST mapear `Agendado` para `AGENDADO`, `Atendido` para `FINALIZADO`,
`Cancelado` para `CANCELADO` e `Faltou`/`Não atendido` para `FALTA`. Status
desconhecido MUST virar `AGENDADO` com aviso. Data/hora MUST usar o fuso da
unidade e datas passadas MUST ser aceitas neste endpoint.

#### Scenario: Linha histórica válida

- **WHEN** a linha tiver paciente, data, hora inicial e status reconhecido
- **THEN** a API MUST persistir o appointment com status mapeado, autoria, unidade, fuso e snapshots de duração/preço

#### Scenario: Linha sem dado essencial

- **WHEN** a linha não tiver paciente identificável, data ou hora inicial válida
- **THEN** a API MUST retornar erro dessa linha e MUST não persistir appointment para ela

#### Scenario: Conflito de estado ativo

- **WHEN** a linha mapeada para `AGENDADO` ou `ATENDENDO` conflitar com paciente, profissional ou capacidade
- **THEN** a API MUST retornar o código de conflito vigente e MUST manter a linha sem appointment parcial

### Requirement: O lote é parcial e idempotente

O processamento MUST confirmar linhas independentes mesmo quando outras falharem
e MUST retornar contadores de pacientes/agendamentos criados e reutilizados,
linhas ignoradas, avisos e erros com número da linha, código e mensagem curta.

#### Scenario: Resultado parcial

- **WHEN** o arquivo possuir linhas válidas e inválidas
- **THEN** as linhas válidas MUST permanecer persistidas e o resumo MUST identificar cada erro sem conteúdo pessoal bruto

#### Scenario: Reenvio da mesma linha lógica

- **WHEN** a mesma fonte, unidade, paciente e início lógico forem enviados novamente
- **THEN** a API MUST reutilizar o appointment referenciado e MUST não criar novo registro

#### Scenario: Erro de linha não desfaz lote

- **WHEN** uma linha falhar após outra linha já ter sido confirmada
- **THEN** a confirmação anterior MUST permanecer persistida e a resposta MUST continuar sendo um resumo revisável

### Requirement: A resposta protege dados pessoais e mantém compatibilidade

O resumo MUST conter somente metadados do arquivo, contadores, defaults, códigos
e mensagens por linha. A API MUST não devolver CPF, contatos, credenciais,
tokens ou células pessoais completas, e os endpoints manuais existentes MUST
manter seus contratos atuais.

#### Scenario: Leitura do resumo

- **WHEN** o cliente consultar o resultado de uma importação total ou parcial
- **THEN** poderá revisar o lote sem receber dados pessoais que não sejam necessários para corrigir a importação
