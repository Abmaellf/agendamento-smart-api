# Design

## Context

A API usa Spring Boot 3.4.5, Java 21, PostgreSQL e Flyway. O controller de
patients atualmente expõe cadastro unitário com `name`/`unitIds`; `Patient.code`
é gerado internamente e não deve receber o ID de outro sistema. O fluxo manual
de appointments exige `startsAt` futuro, define `AGENDADO` no servidor e
valida conflitos/capacidade no `AppointmentService`.

O arquivo alvo possui 664 linhas, datas no padrão `dd/MM/yyyy`, horários com
segundos, 53 IDs de paciente e 50 nomes. Os campos de unidade, serviço, preço e
contato não oferecem dados compatíveis para confiar neles como vínculo.

## Goals / Non-Goals

**Goals:**

- Processar o XLSX no servidor com validação de formato, tenant, defaults e
  resultado parcial.
- Reaproveitar as invariantes de conflito da agenda sem impor data futura ou
  status inicial do fluxo manual.
- Persistir referências de origem sem vazar dados pessoais e tornar o reenvio
  da mesma linha idempotente.

**Non-Goals:**

- Alterar os endpoints manuais ou remover a regra legada de nomes duplicados.
- Criar profissional, contato, convênio ou prontuário a partir de texto vazio.
- Implementar reversão de lote ou processamento assíncrono nesta primeira
  entrega.

## Decisions

### Controller e contrato multipart

Um controller dedicado em `/api/imports/patients-appointments` recebe
`MultipartFile file`, `UUID unitId`, `UUID serviceId` e `String sourceSystem`.
`sourceSystem` vazio usa `ZENFISIO`; ele é namespace de deduplicação, não
controle de acesso. A clínica vem de `@AuthenticationPrincipal User` e a rota
usa `@PreAuthorize("hasRole('ADMIN')")`.

O response será um record/DTO com metadados, contadores e listas curtas de
`ImportIssue(row, code, message)`. Não será usado retorno de entidade JPA nem
serão incluídos nomes ou células completas. Arquivo ausente, extensão/tamanho
inválidos, workbook ilegível ou cabeçalho ausente falham antes do primeiro
commit com `IMPORT_FILE_INVALID`.

### Leitura e normalização

Apache POI OOXML será usado somente no backend, com limite de arquivo e limite
de linhas. A primeira sheet é percorrida por índice de coluna após normalizar
acentos, espaços e caixa. Valores numéricos e strings são convertidos para
texto de origem antes da validação para preservar IDs.

O parser converte `Data`, `Hora Início` e `Hora Fim` para `LocalDate`/`LocalTime`
nos formatos esperados. O início é obrigatório. A duração usa a diferença do
fim quando válida; em qualquer falha do fim, aplica 55 e adiciona warning.
Status é normalizado com `Locale.ROOT` e o mapa da spec; campos desconhecidos
não mudam o resultado silenciosamente.

### Referências e migration

A migration seguinte à última migration atual criará:

```sql
PATIENT_IMPORT_REFERENCE(
  clinic_id, source_system, external_patient_id, patient_id,
  UNIQUE (clinic_id, source_system, external_patient_id)
)

APPOINTMENT_IMPORT_REFERENCE(
  clinic_id, source_system, row_key, appointment_id,
  UNIQUE (clinic_id, source_system, row_key)
)
```

Ambas terão foreign keys de tenant e índices para a chave de busca. O ID de
origem permanece textual e separado de `Patient.code`. `row_key` é SHA-256 de
fonte, unidade, ID/nome normalizado, data local e hora inicial; o status não
entra na chave. Inserções concorrentes tratam violação de unicidade buscando o
registro vencedor.

### Serviço de importação e transações

`PatientAppointmentImportService` valida clínica/unidade/serviço antes do
lote, resolve ou cria o serviço padrão e executa cada linha em transação
independente. A resolução de paciente consulta primeiro a referência de origem;
sem ela, consulta nome normalizado na unidade. A criação por referência pode
aceitar nomes iguais quando os IDs de origem forem diferentes, sem alterar o
`PatientService` manual.

O appointment é construído diretamente no caso de uso de importação para
permitir status e datas históricas, sempre com `clinic`, `unit`, `patient`,
`service`, `createdBy`, `timeZone`, `appointmentDate`, `hours`, `pathology`
vazia e snapshots de duração/preço. O profissional só entra com correspondência
única por unidade/serviço.

As verificações de sobreposição e capacidade serão extraídas para um componente
de domínio compartilhado pelo fluxo manual e pela importação, ou reutilizadas
por uma entrada comum sem alterar os contratos. Apenas `AGENDADO` e `ATENDENDO`
participam da ocupação; linhas históricas permanecem consultáveis. O lock da
clínica continua protegendo a decisão de conflitos. A referência de appointment
é gravada na mesma transação da linha.

Uma alternativa seria chamar `AppointmentService.create` para cada linha. Isso
rejeitaria todo o histórico passado, perderia status e faria o resultado
depender do formato de request manual; por isso o caso de uso separado é
necessário, com validações compartilhadas.

### Resultado, erros e limites

Erros de uma linha são capturados após rollback da sua transação e adicionados
ao resumo; linhas posteriores continuam. Erros de configuração do lote, como
unidade de outro tenant ou arquivo inválido, encerram antes da persistência.
Mensagens usam códigos estáveis (`PATIENT_AMBIGUOUS`, `IMPORT_FILE_INVALID` e
os códigos de conflito existentes) e não interpolam nome, CPF ou contatos.

O limite inicial será conservador para upload síncrono e configurado junto ao
backend. Se o número de linhas ou tempo exceder o limite, o request falha antes
de iniciar ou retorna erro de arquivo, sem introduzir fila/worker nesta change.

## Risks / Trade-offs

- **Risco: a extração do validador de conflitos altera a agenda manual.** →
  Cobrir os testes atuais e manter o mesmo conjunto de estados ativos, limites e
  códigos antes de habilitar o novo caminho.
- **Risco: nomes iguais criem pacientes que a tela manual não diferencia.** →
  Expor o `code`/unidade normalmente, manter a referência de origem interna e
  informar ambiguidade quando o ID não estiver presente.
- **Risco: concorrência na criação do serviço padrão ou referências.** → Usar
  constraints únicas e reler após conflito, em vez de confiar apenas em
  `exists` prévio.
- **Risco: biblioteca XLSX aumentar superfície de ataque.** → Fixar versão
  aprovada no build, limitar bytes/linhas, rejeitar extensões incompatíveis e
  não aceitar macros como contrato.
- **Trade-off: processamento síncrono.** → Adequado ao arquivo atual; um lote
  maior ou necessidade de progresso exigirá change assíncrona separada.

## Migration Plan

1. Adicionar dependência e migration das duas tabelas de referência.
2. Implementar parser, DTOs, resolução de defaults e serviço por linha.
3. Extrair/reusar validações de conflito e publicar o controller.
4. Executar testes com PostgreSQL descartável e fixture XLSX sintética.

O rollback de código pode retirar a rota sem apagar tabelas ou appointments. A
migration não deve ser revertida destrutivamente depois que referências forem
criadas; manutenção/limpeza de dados exige operação administrativa posterior.

## Open Questions

Nenhuma. A origem atual é `ZENFISIO`; outro sistema deve usar novo namespace e
ser tratado em change própria.
