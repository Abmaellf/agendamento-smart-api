# Proposal

## Why

A API atual cria pacientes e agendamentos por operações unitárias, e o fluxo
manual de appointment aceita somente início futuro e status inicial
`AGENDADO`. Isso não permite importar com segurança o histórico da planilha
fornecida, que possui 664 linhas, 53 identificadores de paciente e campos de
unidade/serviço ausentes.

## What Changes

- Expor `POST /api/imports/patients-appointments` para upload autenticado de
  `.xlsx` e retorno de resumo total ou parcial.
- Restringir a operação a `ADMIN` e derivar clínica, autoria e escopo da sessão;
  nenhum identificador de tenant enviado pelo arquivo será autoridade.
- Ler cabeçalhos/datas/horários compatíveis, mapear status históricos e aceitar
  datas passadas sem alterar o contrato de criação manual.
- Criar ou reutilizar pacientes por ID da fonte, preservar nomes iguais de IDs
  distintos e rejeitar correspondências ambíguas sem ID.
- Resolver unidade e serviço selecionados ou aplicar o serviço padrão
  `Atendimento importado` com 55 minutos, preço `0.00` e capacidade 10.
- Persistir referências de origem para que a repetição da mesma linha seja
  idempotente, processar linhas independentes e retornar avisos/erros por linha
  sem dados pessoais desnecessários.
- Adicionar a dependência de leitura OOXML, migration das referências e testes
  de parser, autorização, isolamento, conflito e repetição.

### Fora de escopo

- Alterar `POST /api/appointments`, regras de status manual, exclusão de
  appointments ou o CRUD existente de pacientes.
- Importar prontuário, contatos, convênio, faturamento, documentos ou campos
  sem contrato compatível.
- Criar profissionais automaticamente por texto ou oferecer desfazer/exclusão
  seletiva do lote.

## Capabilities

### New Capabilities

- `patient-appointment-import`: contrato de upload, normalização, defaults,
  identidade de origem, idempotência e resultado da importação.

### Modified Capabilities

Nenhuma. Os endpoints atuais de pacientes, catálogo e appointments permanecem
compatíveis; a importação é um caso de uso separado.

## Impact

- Controller/service/DTOs novos sob `src/main/java/com/agendamento/smart`, com
  erro HTTP comum e autorização server-side.
- Nova migration Flyway com referências de paciente e linha, sem reescrever
  dados existentes.
- Nova dependência Apache POI OOXML, limitada ao processamento do request.
- Testes MockMvc e integração PostgreSQL com fixtures XLSX sintéticas; o arquivo
  real do usuário não será versionado nem aparecerá em logs ou respostas.
- README dos pacotes afetados e validação `openspec validate
  importar-pacientes-e-agendamentos --strict`.
