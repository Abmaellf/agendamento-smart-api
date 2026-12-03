# Importação de pacientes e appointments

## Leitura e defaults

`XlsxPatientAppointmentParser` lê somente a primeira aba e aceita datas
`dd/MM/yyyy`/ISO e horas `HH:mm` ou `HH:mm:ss`. `Hora Fim` válida produz a
duração de 1 a 480 minutos; caso contrário aplica 55 minutos com warning.

Os status são mapeados assim: `Agendado` → `AGENDADO`, `Atendido` →
`FINALIZADO`, `Cancelado` → `CANCELADO` e `Faltou`/`Não atendido` → `FALTA`.
Valor desconhecido usa `AGENDADO` com warning. Se o request não selecionar um
serviço, a clínica reutiliza ou cria `Atendimento importado` com 55 minutos,
preço `0.00` e capacidade 10. A fonte padrão é `ZENFISIO`.

## Identidade, idempotência e transações

- com `ID paciente`, a identidade é `(clinic, sourceSystem, externalId)`;
- se o mesmo ID de origem reaparecer com outro nome, a linha falha com
  `PATIENT_REFERENCE_NAME_MISMATCH`, sem criar appointment ou alterar o paciente;
- sem ID, o nome normalizado é pesquisado na unidade e múltiplos resultados
  geram `PATIENT_AMBIGUOUS`;
- IDs distintos nunca são colapsados apenas porque os nomes coincidem;
- o `rowKey` SHA-256 usa fonte, unidade, identidade, data e início; status não
  altera a identidade lógica da linha;
- cada linha executa em `REQUIRES_NEW`, com appointment e referência no mesmo
  commit; uma falha não desfaz linhas anteriores;
- clínica é bloqueada durante a decisão, e as constraints únicas completam a
  proteção contra uploads concorrentes.

Datas passadas são aceitas somente nesse caso de uso. Linhas ativas usam o
mesmo `AppointmentConflictService` do fluxo manual; estados históricos não
ocupam capacidade. O profissional só é associado quando nome, unidade e
serviço produzem uma correspondência única; caso contrário há warning sem
criação automática.

Mensagens de linha nunca interpolam nome, documento, contato ou conteúdo bruto
da célula. O arquivo real de origem não pertence ao repositório nem aos logs.

## CSV de pacientes

`PatientCsvParser` aceita CSV UTF-8 com BOM opcional, `;` e cabeçalhos `Código`, `Nome`, `Data de cadastro` (até 10 MB). `PatientCsvImportService` valida unidade da clínica autenticada, processa cada linha em transação própria e reusa `PATIENT_IMPORT_REFERENCE` com origem fixa `ZENFISIO`. Nomes iguais com códigos diferentes permanecem registros distintos. A data externa é validada, sem substituir o `created_at` interno. O arquivo real não faz parte dos testes.
