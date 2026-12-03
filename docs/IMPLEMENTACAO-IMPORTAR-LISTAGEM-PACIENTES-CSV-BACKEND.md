# Implementação backend da change `importar-listagem-pacientes-csv`

> Registro técnico do checkout local de 03/12/2026. O estado **antes** corresponde ao commit-base `787ae65`; os arquivos Java desta change ainda não existiam nele. Cada bloco de código abaixo informa caminho e linhas atuais no texto que o antecede, sem numeração à esquerda. Os trechos de produção são transcritos do checkout atual. Nos testes, apenas as senhas sintéticas de preparação da clínica foram substituídas por marcadores para não reproduzir credenciais; o arquivo executável conserva os valores usados pelos testes.

## 1. Objetivo, fontes e limites

**Repositório:** `api-agendamento-smart-api/agendamento-smart-api` (raiz da API). **Change:** `openspec/changes/importar-listagem-pacientes-csv/`, com `proposal.md`, `design.md`, `tasks.md` e `specs/patient-csv-import/spec.md`. A capability `patient-csv-import` define o contrato funcional. O frontend consome esta API pela rota `/imports/patients`, mas sua implementação é documentada no repositório irmão.

O insumo de referência é uma listagem ZENFISIO: CSV UTF-8 com BOM opcional, colunas delimitadas por `;`, cabeçalhos `Código`, `Nome` e `Data de cadastro`. O arquivo fornecido tinha 138 linhas, 138 códigos únicos, 121 nomes distintos e 28 colunas sem valores; esses números fundamentaram a spec, mas **o arquivo real não foi importado nem versionado**. A API recebe o arquivo e a unidade, valida autorização e formato, processa cada linha, cria ou reutiliza paciente e devolve somente um resumo operacional.

### Arquivos da entrega

| Etapa | Caminho relativo à raiz da API | Estado antes | Linhas atuais |
| --- | --- | --- | --- |
| 3 | `src/main/java/com/agendamento/smart/dtos/dataimport/PatientCsvImportResponse.java` | inexistente | 1–11 |
| 4 | `src/main/java/com/agendamento/smart/service/dataimport/PatientCsvParser.java` | inexistente | 1–90 |
| 5 | `src/main/java/com/agendamento/smart/service/dataimport/PatientCsvImportService.java` | inexistente | 1–130 |
| 6 | `src/main/java/com/agendamento/smart/controller/dataimport/PatientCsvImportController.java` | inexistente | 1–32 |
| 7 | `src/test/java/com/agendamento/smart/service/dataimport/PatientCsvParserTest.java` | inexistente | 1–37 |
| 7 | `src/test/java/com/agendamento/smart/service/dataimport/PatientCsvImportServiceIntegrationTest.java` | inexistente | 1–60 |
| 7 | `src/test/java/com/agendamento/smart/controller/dataimport/PatientCsvImportControllerIntegrationTest.java` | inexistente | 1–57 |
| 8 | `src/main/java/com/agendamento/smart/service/dataimport/README.md` | alterado | 39–41 |
| 8 | `src/main/java/com/agendamento/smart/controller/dataimport/README.md` | alterado | 31–33 |
| 8 | `docs/README.md` | alterado | 17 |

## 2. Entender as estruturas preexistentes antes de criar arquivos

A change aproveita a persistência estabelecida pela importação anterior. **Nenhum dos arquivos deste passo foi alterado** nesta entrega; os caminhos e linhas são pontos de apoio para entender o serviço novo.

1. `src/main/resources/db/migration/V018__create_patient_appointment_import_references.sql`, linhas **4–28**: criou `PATIENT_IMPORT_REFERENCE`, com unicidade em `(clinic_id, source_system, external_patient_id)` nas linhas 13–14 e chave estrangeira composta `(clinic_id, patient_id)` nas linhas 20–24. A nova importação reutiliza essa tabela; não cria outra migration.
2. `src/main/java/com/agendamento/smart/model/dataimport/PatientImportReference.java`, linhas **23–66**: entidade JPA que liga clínica, fonte, identificador externo e paciente. `created_at` pertence à referência, não à data histórica do CSV.
3. `src/main/java/com/agendamento/smart/repository/PatientImportReferenceRepository.java`, linhas **10–15**: busca uma referência por clínica, fonte e ID externo; `@EntityGraph` carrega paciente e unidades para a reutilização.
4. `src/main/java/com/agendamento/smart/repository/ClinicRepository.java`, linhas **19–21**: `findByIdForUpdate` aplica bloqueio pessimista para serializar decisões dentro da clínica.
5. `src/main/java/com/agendamento/smart/repository/UnitRepository.java`, linhas **13–15**: `findByIdAndClinicId` confere se a unidade pertence à clínica autenticada.
6. `src/main/java/com/agendamento/smart/model/patient/Patient.java`, linhas **25–58**: paciente tem UUID próprio, código interno, nome, estado ativo, `createdAt`, clínica e vínculos de unidades. O `Código` do CSV é armazenado em `PatientImportReference.externalPatientId`; não substitui `Patient.code`.
7. `src/main/java/com/agendamento/smart/model/util/CodeGeneratorListener.java`, linhas **24–38**: preenche `Patient.code` interno em `@PrePersist` quando ele está ausente. O serviço novo não tenta usar o código externo nesse campo.
8. `src/main/java/com/agendamento/smart/dtos/dataimport/ImportCountResponse.java`, linhas **1–4**, e `ImportIssueResponse.java`, linhas **1–4**: records preexistentes reaproveitados no resumo.

**Chave de identidade de origem:** `clinicId + "ZENFISIO" + Código`. Por isso, nomes iguais com códigos distintos não são colapsados; mesmo código com nome diferente é reportado como erro. O índice único no banco completa a proteção de integridade. A fonte `ZENFISIO` é constante do serviço, não um parâmetro enviado pelo navegador.

## 3. Criar o DTO de resposta

**Criar:** `src/main/java/com/agendamento/smart/dtos/dataimport/PatientCsvImportResponse.java`, linhas **1–11**. **Antes:** o arquivo não existia. O DTO da importação XLSX, `PatientAppointmentImportResponse`, é diferente e continua intacto.

**Código atual completo:**

```java
package com.agendamento.smart.dtos.dataimport;

import java.util.List;

public record PatientCsvImportResponse(
        String fileName,
        int rowsSeen,
        ImportCountResponse patients,
        int skipped,
        List<ImportIssueResponse> errors) {
}
```

`fileName` é o componente final do nome do arquivo após substituir barras invertidas por barras comuns, `rowsSeen` conta registros de dados processados pelo parser, `patients` separa criados/reutilizados, `skipped` conta linhas com erro e `errors` entrega número, código e mensagem. Não há campos de nome do paciente, código externo, documento, contato, entidade JPA ou conteúdo bruto da célula. O record é serializado como JSON pelo controller.

**Exemplo sintético do `200`:**

```json
{
  "fileName": "pacientes.csv",
  "rowsSeen": 3,
  "patients": { "created": 2, "reused": 0 },
  "skipped": 1,
  "errors": [
    { "row": 4, "code": "IMPORT_DATE_INVALID", "message": "Data de cadastro inválida." }
  ]
}
```

## 4. Criar o parser CSV

**Criar:** `src/main/java/com/agendamento/smart/service/dataimport/PatientCsvParser.java`, linhas **1–90**. **Antes:** não havia parser CSV; `XlsxPatientAppointmentParser.java` tratava somente o arquivo de agendamentos e não foi modificado.

**Código atual completo:**

```java
package com.agendamento.smart.service.dataimport;

import com.agendamento.smart.controller.exception.DomainException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Component
public class PatientCsvParser {
    public record CsvRow(int line, String code, String name, String registeredAt) {}

    public List<CsvRow> parse(MultipartFile file) {
        if (file == null || file.isEmpty() || file.getSize() > 10 * 1024 * 1024
                || file.getOriginalFilename() == null
                || !file.getOriginalFilename().toLowerCase(java.util.Locale.ROOT).endsWith(".csv")) {
            throw invalid();
        }
        String content;
        try {
            content = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(file.getBytes())).toString();
        } catch (CharacterCodingException exception) {
            throw invalid();
        } catch (IOException exception) {
            throw invalid();
        }
        if (content.startsWith("\uFEFF")) content = content.substring(1);
        List<Integer> lineNumbers = new ArrayList<>();
        List<List<String>> records = readRecords(content, lineNumbers);
        if (records.isEmpty()) throw invalid();
        List<String> header = records.getFirst();
        int code = header.indexOf("Código");
        int name = header.indexOf("Nome");
        int registeredAt = header.indexOf("Data de cadastro");
        if (code < 0 || name < 0 || registeredAt < 0) throw invalid();
        List<CsvRow> rows = new ArrayList<>();
        for (int i = 1; i < records.size(); i++) {
            List<String> cells = records.get(i);
            if (cells.size() != header.size()) throw invalid();
            rows.add(new CsvRow(lineNumbers.get(i), cells.get(code), cells.get(name), cells.get(registeredAt)));
        }
        return rows;
    }

    private List<List<String>> readRecords(String input, List<Integer> lineNumbers) {
        List<List<String>> records = new ArrayList<>();
        List<String> row = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        boolean afterQuote = false;
        int line = 1;
        int recordLine = 1;
        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            if (quoted) {
                if (ch == '"') {
                    if (i + 1 < input.length() && input.charAt(i + 1) == '"') {
                        cell.append('"'); i++;
                    } else { quoted = false; afterQuote = true; }
                } else { cell.append(ch); if (ch == '\n') line++; }
                continue;
            }
            if (ch == '"' && cell.isEmpty() && !afterQuote) { quoted = true; continue; }
            if (ch == ';' || ch == '\n' || ch == '\r') {
                row.add(cell.toString()); cell.setLength(0); afterQuote = false;
                if (ch != ';') {
                    if (ch == '\r' && i + 1 < input.length() && input.charAt(i + 1) == '\n') i++;
                    records.add(row); lineNumbers.add(recordLine); row = new ArrayList<>();
                    line++; recordLine = line;
                }
            } else if (afterQuote || ch == '"') { throw invalid(); }
            else { cell.append(ch); }
        }
        if (quoted) throw invalid();
        if (!row.isEmpty() || !cell.isEmpty() || afterQuote) {
            row.add(cell.toString()); records.add(row); lineNumbers.add(recordLine);
        }
        return records;
    }

    private DomainException invalid() {
        return new DomainException("IMPORT_FILE_INVALID", "Arquivo CSV de pacientes inválido.", HttpStatus.BAD_REQUEST);
    }
}
```

### Passo a passo do parser

1. **Linhas 17–23:** `CsvRow` retém linha física inicial, código, nome e data como strings. `parse` rejeita parte ausente, vazia, acima de `10 * 1024 * 1024` bytes, sem nome ou sem extensão `.csv` (a comparação da extensão ignora maiúsculas).
2. **Linhas 25–35:** bytes são decodificados por `StandardCharsets.UTF_8.newDecoder()`. Sequência UTF-8 inválida gera `IMPORT_FILE_INVALID`; BOM inicial `\uFEFF` é removido. O conteúdo é passado ao leitor de registros sem dependência nova.
3. **Linhas 36–48:** o primeiro registro precisa conter os cabeçalhos **exatamente** `Código`, `Nome` e `Data de cadastro`. Colunas adicionais são aceitas, mas cada registro de dados precisa ter a mesma quantidade de células do cabeçalho. A posição dessas três colunas é localizada por nome; o restante é ignorado. O parser não normaliza acentos, espaços ou capitalização dos cabeçalhos.
4. **Linhas 51–85:** `readRecords` percorre caractere por caractere. `quoted` permite `;` e quebras de linha dentro de aspas, `""` representa aspas literais, `afterQuote` impede caracteres não estruturais após o fechamento. `lineNumbers` marca a linha de início de cada registro; quebra LF em campo citado incrementa o contador. Para CRLF fora de aspas, o par é tratado como uma quebra. O código atual não tem caso específico para CR isolado dentro de campo citado ao contar linhas.
5. **Linhas 87–89:** falhas estruturais levantam `DomainException("IMPORT_FILE_INVALID", ..., BAD_REQUEST)`. Como o parser roda antes do laço de persistência, erro de arquivo rejeita todo o lote sem gravar pacientes. Erro de conteúdo de uma linha válida estruturalmente, como data inválida, é tratado pelo serviço na etapa 5.

**Limite observado:** um arquivo apenas com cabeçalho válido retorna lista vazia; o parser rejeita arquivo de bytes vazio, mas não rejeita cabeçalho sem registros. O teste atual não cobre BOM sem `.csv`, UTF-8 malformado, 10 MiB, aspas escapadas ou quebras de linha citadas; essas regras decorrem da inspeção do código.

## 5. Criar o serviço de domínio por linha

**Criar:** `src/main/java/com/agendamento/smart/service/dataimport/PatientCsvImportService.java`, linhas **1–130**. **Antes:** este serviço não existia. `PatientAppointmentImportService.java` continua responsável pelo XLSX de agenda e não foi alterado.

**Código atual completo:**

```java
package com.agendamento.smart.service.dataimport;

import com.agendamento.smart.controller.exception.DomainException;
import com.agendamento.smart.dtos.dataimport.ImportCountResponse;
import com.agendamento.smart.dtos.dataimport.ImportIssueResponse;
import com.agendamento.smart.dtos.dataimport.PatientCsvImportResponse;
import com.agendamento.smart.model.clinic.Clinic;
import com.agendamento.smart.model.dataimport.PatientImportReference;
import com.agendamento.smart.model.patient.Patient;
import com.agendamento.smart.model.unit.ClinicUnit;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.model.user.UserRole;
import com.agendamento.smart.repository.ClinicRepository;
import com.agendamento.smart.repository.PatientImportReferenceRepository;
import com.agendamento.smart.repository.PatientRepository;
import com.agendamento.smart.repository.UnitRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class PatientCsvImportService {
    private static final String SOURCE = "ZENFISIO";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/uuuu HH:mm:ss")
            .withResolverStyle(ResolverStyle.STRICT);
    private final PatientCsvParser parser;
    private final ClinicRepository clinics;
    private final UnitRepository units;
    private final PatientRepository patients;
    private final PatientImportReferenceRepository references;
    private final TransactionTemplate transaction;

    public PatientCsvImportService(PatientCsvParser parser, ClinicRepository clinics,
            UnitRepository units, PatientRepository patients,
            PatientImportReferenceRepository references, PlatformTransactionManager manager) {
        this.parser = parser;
        this.clinics = clinics;
        this.units = units;
        this.patients = patients;
        this.references = references;
        this.transaction = new TransactionTemplate(manager);
        this.transaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public PatientCsvImportResponse importData(MultipartFile file, UUID unitId, User user) {
        if (user == null || user.getClinic() == null || user.getRole() != UserRole.ADMIN) {
            throw new DomainException("IMPORT_FORBIDDEN", "A importação exige administrador.", HttpStatus.FORBIDDEN);
        }
        if (unitId == null) throw DomainException.tenantResourceNotFound();
        UUID clinicId = user.getClinic().getId();
        if (clinicId == null || units.findByIdAndClinicId(unitId, clinicId).isEmpty()) {
            throw DomainException.tenantResourceNotFound();
        }
        List<PatientCsvParser.CsvRow> rows = parser.parse(file);
        int created = 0, reused = 0;
        List<ImportIssueResponse> errors = new ArrayList<>();
        Set<String> seenCodes = new LinkedHashSet<>();
        for (PatientCsvParser.CsvRow row : rows) {
            try {
                String code = row.code().trim();
                String name = row.name().trim().replaceAll("\\s+", " ").toUpperCase(Locale.forLanguageTag("pt-BR"));
                if (code.isBlank() || code.length() > 255 || name.isBlank() || name.length() > 255) {
                    throw new DomainException("IMPORT_PATIENT_REQUIRED", "Código ou nome inválido.", HttpStatus.UNPROCESSABLE_ENTITY);
                }
                if (!seenCodes.add(code)) {
                    throw new DomainException("IMPORT_CODE_DUPLICATED", "Código repetido no arquivo.", HttpStatus.UNPROCESSABLE_ENTITY);
                }
                try { LocalDateTime.parse(row.registeredAt().trim(), DATE); }
                catch (DateTimeParseException exception) {
                    throw new DomainException("IMPORT_DATE_INVALID", "Data de cadastro inválida.", HttpStatus.UNPROCESSABLE_ENTITY);
                }
                boolean wasCreated = Boolean.TRUE.equals(transaction.execute(status -> saveRow(clinicId, unitId, code, name)));
                if (wasCreated) created++; else reused++;
            } catch (DomainException exception) {
                errors.add(new ImportIssueResponse(row.line(), exception.getCode(), exception.getMessage()));
            } catch (RuntimeException exception) {
                errors.add(new ImportIssueResponse(row.line(), "IMPORT_ROW_INVALID", "A linha não pôde ser importada."));
            }
        }
        String filename = file.getOriginalFilename().replace('\\', '/');
        filename = filename.substring(filename.lastIndexOf('/') + 1);
        return new PatientCsvImportResponse(filename, rows.size(),
                new ImportCountResponse(created, reused), errors.size(), errors);
    }

    private boolean saveRow(UUID clinicId, UUID unitId, String code, String name) {
        Clinic clinic = clinics.findByIdForUpdate(clinicId).orElseThrow(DomainException::tenantResourceNotFound);
        ClinicUnit unit = units.findByIdAndClinicId(unitId, clinicId).orElseThrow(DomainException::tenantResourceNotFound);
        PatientImportReference reference = references.findByClinicIdAndSourceSystemAndExternalPatientId(clinicId, SOURCE, code).orElse(null);
        if (reference != null) {
            Patient patient = reference.getPatient();
            if (!patient.getName().equals(name)) {
                throw new DomainException("PATIENT_REFERENCE_NAME_MISMATCH",
                        "O código já está associado a outro nome.", HttpStatus.UNPROCESSABLE_ENTITY);
            }
            if (patient.getUnits().stream().noneMatch(existing -> existing.getId().equals(unitId))) {
                patient.getUnits().add(unit);
                patients.saveAndFlush(patient);
            }
            return false;
        }
        Patient patient = new Patient();
        patient.setName(name);
        patient.setActive(true);
        patient.setClinic(clinic);
        patient.setUnits(new LinkedHashSet<>(Set.of(unit)));
        patient = patients.saveAndFlush(patient);
        PatientImportReference created = new PatientImportReference();
        created.setClinic(clinic);
        created.setSourceSystem(SOURCE);
        created.setExternalPatientId(code);
        created.setPatient(patient);
        references.saveAndFlush(created);
        return true;
    }
}
```

### 5.1 Preparação e segurança antes das linhas

- **Linhas 35–57:** `@Service` registra a classe; `SOURCE` fixa `ZENFISIO`; o formatter usa `dd/MM/uuuu HH:mm:ss` com `ResolverStyle.STRICT`; `TransactionTemplate` é configurado como `REQUIRES_NEW`. Não foi adicionada biblioteca CSV ao `pom.xml`.
- **Linhas 59–68:** a primeira validação exige usuário, clínica e papel `ADMIN`; falta de permissão gera `403 IMPORT_FORBIDDEN`. `unitId` nulo ou não encontrado **na clínica do usuário** gera `404 TENANT_RESOURCE_NOT_FOUND`. Depois dessas verificações, o parser valida o arquivo inteiro antes de qualquer linha ser gravada. O serviço não recebe nem usa `clinicId` do request.
- O método `findByIdAndClinicId` é prova de pertencimento da unidade à clínica. O código atual não verifica aqui o estado ativo da unidade; isso não deve ser inferido como regra entregue.

### 5.2 Normalização e tratamento parcial

- **Linhas 69–76:** contadores começam em zero. `seenCodes` identifica duplicação **no mesmo upload**. Cada linha tem `code` aparado; `name` é aparado, espaços consecutivos são reduzidos e o texto vira maiúsculas `pt-BR`.
- **Linhas 76–85:** código/nome vazios ou acima de 255 caracteres geram `IMPORT_PATIENT_REQUIRED`; código repetido no arquivo gera `IMPORT_CODE_DUPLICATED`; data é interpretada estritamente pelo formatter, e data inválida gera `IMPORT_DATE_INVALID`. A data externa é validada, mas não é atribuída a `Patient.createdAt`. Como `seenCodes.add(code)` ocorre antes da data, uma segunda linha com o mesmo código pode receber erro de duplicação mesmo se a primeira teve data inválida.
- **Linhas 86–93:** cada linha chama `saveRow` dentro de transação independente. `true` incrementa criados; `false`, reutilizados. `DomainException` vira issue com código específico; outras `RuntimeException` viram `IMPORT_ROW_INVALID` sem interpolar célula pessoal. Uma linha com erro não desfaz commits anteriores. Não há logging de dados de pacientes no serviço novo.
- **Linhas 94–98:** barras invertidas são convertidas em `/`, e só o componente final do nome do arquivo entra no resumo. O serviço assume que `file.getOriginalFilename()` não é nulo porque o parser já o validou. `skipped` é a quantidade de issues adicionadas ao array de erros.

### 5.3 Identidade, vínculo e persistência

- **Linhas 100–103:** a transação obtém a clínica com bloqueio pessimista, busca a unidade dentro da clínica e procura referência `(clinicId, ZENFISIO, code)`.
- **Linhas 104–115:** referência existente reutiliza o paciente. Se o nome normalizado não coincide, há `PATIENT_REFERENCE_NAME_MISMATCH`; não se atualiza o nome nem se cria outro paciente. Se a unidade ainda não consta no vínculo, ela é acrescentada. O retorno `false` contabiliza reutilização.
- **Linhas 116–129:** referência ausente cria paciente ativo da clínica, vinculado à unidade. O `Patient.code` interno é preenchido pelo listener preexistente. Depois é gravada `PatientImportReference` com fonte fixa e código externo; o retorno `true` contabiliza criação. O método não consulta pacientes por nome e, portanto, não mescla homônimos. Paciente e referência são gravados no mesmo contexto transacional da linha.

**Sem alteração de schema:** a migration `V018` já fornece índice único e foreign keys. Não foi criada migration, não houve alteração do model ou do repository e não foram importados agendamentos.

## 6. Expor o endpoint HTTP

**Criar:** `src/main/java/com/agendamento/smart/controller/dataimport/PatientCsvImportController.java`, linhas **1–32**. **Antes:** a API tinha `PatientAppointmentImportController.java`, mas somente para `POST /api/imports/patients-appointments` com XLSX. Esse controller antigo permanece no caminho `src/main/java/com/agendamento/smart/controller/dataimport/PatientAppointmentImportController.java`, linhas **21–42**, sem modificações.

**Código atual completo:**

```java
package com.agendamento.smart.controller.dataimport;

import com.agendamento.smart.dtos.dataimport.PatientCsvImportResponse;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.service.dataimport.PatientCsvImportService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/api/imports")
@RequiredArgsConstructor
public class PatientCsvImportController {
    private final PatientCsvImportService service;

    @PostMapping(value = "/patients", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasRole('ADMIN')")
    public PatientCsvImportResponse importPatients(@RequestPart("file") MultipartFile file,
            @RequestParam UUID unitId, @AuthenticationPrincipal User user) {
        return service.importData(file, unitId, user);
    }
}
```

`@RequestMapping("/api/imports")` com `@PostMapping("/patients")` forma `POST /api/imports/patients`. O método consome multipart e produz JSON. `@PreAuthorize("hasRole('ADMIN')")` impõe a regra HTTP, e o serviço a verifica novamente. `@RequestPart("file")` exige o arquivo; `@RequestParam UUID unitId` exige a unidade; `@AuthenticationPrincipal User` recebe a sessão. A classe apenas encaminha os valores ao serviço.

**Antes — código existente de outro fluxo, `PatientAppointmentImportController.java`, linhas 28–41; não foi substituído:**

```java
@PostMapping(
        value = "/patients-appointments",
        consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
        produces = MediaType.APPLICATION_JSON_VALUE)
@PreAuthorize("hasRole('ADMIN')")
public ResponseEntity<PatientAppointmentImportResponse> importPatientsAndAppointments(
        @RequestPart("file") MultipartFile file,
        @RequestParam(required = false) UUID unitId,
        @RequestParam(required = false) UUID serviceId,
        @RequestParam(required = false) String sourceSystem,
        @AuthenticationPrincipal User user) {
    PatientAppointmentImportRequest request = new PatientAppointmentImportRequest(
            file, unitId, serviceId, sourceSystem);
    return ResponseEntity.ok(importService.importData(request, user));
}
```

O endpoint CSV usa unidade obrigatória e origem fixa no servidor. O endpoint XLSX possui unidade, serviço e fonte opcionais e continua com seu contrato anterior.

### Respostas e códigos observados

| Condição | Resultado do código atual | Onde |
| --- | --- | --- |
| CSV válido de `ADMIN` | `200` com `PatientCsvImportResponse` | controller 25–30, serviço 96–97 |
| `BASIC` autenticado | `403` | `@PreAuthorize` e teste HTTP |
| arquivo vazio/maior que 10 MiB/extensão inválida/UTF-8 inválido/cabeçalho faltante/estrutura quebrada | `400 IMPORT_FILE_INVALID` | parser 19–48, 87–89 |
| `unitId` de outra clínica ou ausente no lookup | `404 TENANT_RESOURCE_NOT_FOUND` | serviço 63–67 |
| linha sem código/nome válido | erro por linha `IMPORT_PATIENT_REQUIRED` no resumo `200` | serviço 74–93 |
| código repetido no mesmo upload | erro por linha `IMPORT_CODE_DUPLICATED` | serviço 79–80 |
| data inválida | erro por linha `IMPORT_DATE_INVALID` | serviço 82–85 |
| código já associado a outro nome | erro por linha `PATIENT_REFERENCE_NAME_MISMATCH` | serviço 104–109 |
| exceção inesperada em uma linha | erro por linha `IMPORT_ROW_INVALID` | serviço 90–92 |

**Detalhe de compatibilidade existente:** `src/main/java/com/agendamento/smart/controller/exception/ApiExceptionHandler.java`, linhas **20–24**, trata falta da parte multipart e excesso de tamanho com código `IMPORT_FILE_INVALID`, mas a mensagem genérica ainda diz “arquivo XLSX”. Esse handler não foi modificado nesta change. Uma falha lançada pelo parser passa pelo handler de `DomainException` das linhas **26–30** e recebe a mensagem específica de CSV. O teste HTTP novo cobre arquivo com cabeçalho inválido, não o caso de parte ausente.

## 7. Criar testes sintéticos em três níveis

Os três arquivos abaixo foram **criados** nesta change; antes não existiam. Todos usam massa sintética. Nos blocos de código, marcadores `<senha-sintetica>` substituem somente os literais de senha dos fixtures para a documentação; os caminhos indicam os arquivos executáveis reais.

### 7.1 Parser, BOM, delimitador e estrutura

**Criar:** `src/test/java/com/agendamento/smart/service/dataimport/PatientCsvParserTest.java`, linhas **1–37**.

**Código atual completo:**

```java
package com.agendamento.smart.service.dataimport;

import com.agendamento.smart.controller.exception.DomainException;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PatientCsvParserTest {
    private final PatientCsvParser parser = new PatientCsvParser();

    @Test
    void readsBomSemicolonAndQuotedValues() {
        var rows = parser.parse(file("\uFEFF\"Código\";\"Nome\";\"Data de cadastro\";\"Extra\"\n"
                + "\"123\";\"Mesmo; Nome\";\"20/04/2026 20:31:16\";\"\"\n"
                + "\"124\";\"Mesmo; Nome\";\"21/04/2026 20:31:16\";\"\"\n"));
        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).code()).isEqualTo("123");
        assertThat(rows.get(0).name()).isEqualTo("Mesmo; Nome");
        assertThat(rows.get(1).code()).isEqualTo("124");
    }

    @Test
    void rejectsMissingHeaderAndMalformedRows() {
        assertThatThrownBy(() -> parser.parse(file("Nome;Código\nA;1\n")))
                .isInstanceOf(DomainException.class).extracting("code").isEqualTo("IMPORT_FILE_INVALID");
        assertThatThrownBy(() -> parser.parse(file("Código;Nome;Data de cadastro\n1;A\n")))
                .isInstanceOf(DomainException.class).extracting("code").isEqualTo("IMPORT_FILE_INVALID");
    }

    private MockMultipartFile file(String content) {
        return new MockMultipartFile("file", "patients.csv", "text/csv", content.getBytes(StandardCharsets.UTF_8));
    }
}
```

`readsBomSemicolonAndQuotedValues` confirma BOM, cabeçalhos entre aspas, `;` dentro do nome citado, coluna extra e dois códigos distintos com mesmo nome. `rejectsMissingHeaderAndMalformedRows` confirma `IMPORT_FILE_INVALID` para cabeçalho obrigatório ausente e número de células divergente. O teste não lê o anexo real.

### 7.2 Serviço, homônimos, reenvio e escopo

**Criar:** `src/test/java/com/agendamento/smart/service/dataimport/PatientCsvImportServiceIntegrationTest.java`, linhas **1–60**.

**Código atual, com senhas sintéticas dos fixtures ocultadas:**

```java
package com.agendamento.smart.service.dataimport;

import com.agendamento.smart.PostgresIntegrationTestSupport;
import com.agendamento.smart.controller.exception.DomainException;
import com.agendamento.smart.dtos.clinic.ClinicRegistrationRequest;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.repository.PatientImportReferenceRepository;
import com.agendamento.smart.repository.PatientRepository;
import com.agendamento.smart.repository.UserRepository;
import com.agendamento.smart.service.ClinicOnboardingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PatientCsvImportServiceIntegrationTest extends PostgresIntegrationTestSupport {
    @Autowired PatientCsvImportService service;
    @Autowired ClinicOnboardingService onboarding;
    @Autowired UserRepository users;
    @Autowired PatientRepository patients;
    @Autowired PatientImportReferenceRepository references;

    @Test
    void keepsHomonymsAndReusesCodesOnSecondUpload() {
        var registration = onboarding.register(new ClinicRegistrationRequest(
                new ClinicRegistrationRequest.ClinicData("Clínica CSV"),
                new ClinicRegistrationRequest.MatrixUnitData("Matriz CSV", "America/Cuiaba"),
                new ClinicRegistrationRequest.InitialProfessionalData("Atendente CSV", "csv-attendant@example.test", "<senha-sintetica-atendente>"),
                new ClinicRegistrationRequest.InitialProfessionalData("Admin CSV", "csv-admin@example.test", "<senha-sintetica-admin>")));
        User admin = users.findById(registration.administrative().userId()).orElseThrow();
        UUID unitId = registration.unitId();
        var file = file("Código;Nome;Data de cadastro\n"
                + "1;Mesmo Nome;20/04/2026 20:31:16\n"
                + "2;Mesmo Nome;21/04/2026 20:31:16\n"
                + "3;Sem Data;inválida\n");

        var first = service.importData(file, unitId, admin);
        var second = service.importData(file, unitId, admin);

        assertThat(first.patients().created()).isEqualTo(2);
        assertThat(first.skipped()).isEqualTo(1);
        assertThat(first.errors()).singleElement().extracting("row", "code")
                .containsExactly(4, "IMPORT_DATE_INVALID");
        assertThat(second.patients().reused()).isEqualTo(2);
        assertThat(patients.count()).isEqualTo(2);
        assertThat(references.count()).isEqualTo(2);
        assertThatThrownBy(() -> service.importData(file, UUID.randomUUID(), admin))
                .isInstanceOf(DomainException.class).extracting("code")
                .isEqualTo("TENANT_RESOURCE_NOT_FOUND");
    }

    private MockMultipartFile file(String csv) {
        return new MockMultipartFile("file", "patients.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));
    }
}
```

O teste usa `PostgresIntegrationTestSupport`, faz onboarding de uma clínica e uma unidade descartáveis e envia três linhas: dois códigos de mesmo nome e uma data inválida. Verifica dois pacientes e duas referências, erro da linha 4, reutilização em segundo upload e rejeição de UUID de unidade inexistente como `TENANT_RESOURCE_NOT_FOUND`. Não cobre, neste arquivo, concorrência, nome divergente em referência existente nem vínculo posterior a outra unidade.

### 7.3 Controller, permissão e contrato HTTP

**Criar:** `src/test/java/com/agendamento/smart/controller/dataimport/PatientCsvImportControllerIntegrationTest.java`, linhas **1–57**.

**Código atual, com senhas sintéticas dos fixtures ocultadas:**

```java
package com.agendamento.smart.controller.dataimport;

import com.agendamento.smart.PostgresIntegrationTestSupport;
import com.agendamento.smart.dtos.clinic.ClinicRegistrationRequest;
import com.agendamento.smart.infra.security.TokenService;
import com.agendamento.smart.model.user.User;
import com.agendamento.smart.repository.PatientRepository;
import com.agendamento.smart.repository.UserRepository;
import com.agendamento.smart.service.ClinicOnboardingService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PatientCsvImportControllerIntegrationTest extends PostgresIntegrationTestSupport {
    @Autowired MockMvc mvc;
    @Autowired ClinicOnboardingService onboarding;
    @Autowired UserRepository users;
    @Autowired PatientRepository patients;
    @Autowired TokenService tokens;

    @Test
    void acceptsAdminAndRejectsBasicAndInvalidFiles() throws Exception {
        var registration = onboarding.register(new ClinicRegistrationRequest(
                new ClinicRegistrationRequest.ClinicData("Clínica CSV HTTP"),
                new ClinicRegistrationRequest.MatrixUnitData("Matriz CSV HTTP", "America/Cuiaba"),
                new ClinicRegistrationRequest.InitialProfessionalData("Atendente CSV HTTP", "csv-http-attendant@example.test", "<senha-sintetica-atendente>"),
                new ClinicRegistrationRequest.InitialProfessionalData("Admin CSV HTTP", "csv-http-admin@example.test", "<senha-sintetica-admin>")));
        User admin = users.findById(registration.administrative().userId()).orElseThrow();
        User basic = users.findById(registration.attendant().userId()).orElseThrow();
        String unit = registration.unitId().toString();
        mvc.perform(multipart("/api/imports/patients").file(file()).param("unitId", unit)
                .header("Authorization", bearer(basic))).andExpect(status().isForbidden());
        mvc.perform(multipart("/api/imports/patients").file(new MockMultipartFile("file", "bad.csv", "text/csv", "bad".getBytes()))
                .param("unitId", unit).header("Authorization", bearer(admin)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("IMPORT_FILE_INVALID"));
        assertThat(patients.count()).isZero();
        mvc.perform(multipart("/api/imports/patients").file(file()).param("unitId", unit)
                .header("Authorization", bearer(admin)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.patients.created").value(1));
        assertThat(patients.count()).isEqualTo(1);
    }

    private MockMultipartFile file() {
        return new MockMultipartFile("file", "patients.csv", "text/csv",
                "Código;Nome;Data de cadastro\n1;Paciente Sintético;20/04/2026 20:31:16\n".getBytes(StandardCharsets.UTF_8));
    }

    private String bearer(User user) { return "Bearer " + tokens.generateToken(user); }
}
```

Com `MockMvc`, o teste envia multipart com token sintético gerado pela infraestrutura de teste. Confirma `403` para perfil básico, `400 IMPORT_FILE_INVALID` para cabeçalho inválido sem gravar paciente e `200` com um paciente criado para `ADMIN`. O token é gerado em runtime e não é reproduzido neste documento. O teste não cobre chamada anônima, arquivo ausente, `unitId` malformado ou tentativas HTTP com unidade de outra clínica.

### 7.4 Comandos e evidência

**Executar na raiz da API, com Docker disponível para Testcontainers:**

```bash
./mvnw -q -Dtest=PatientCsvParserTest,PatientCsvImportServiceIntegrationTest,PatientCsvImportControllerIntegrationTest test
openspec validate importar-listagem-pacientes-csv --strict
```

As evidências registradas em `openspec/changes/importar-listagem-pacientes-csv/tasks.md` indicam que os testes direcionados passaram em PostgreSQL descartável. Os relatórios existentes em `target/surefire-reports/` mostram: `PatientCsvParserTest` **2 testes**, `PatientCsvImportServiceIntegrationTest` **1 teste** e `PatientCsvImportControllerIntegrationTest` **1 teste**, todos com zero falhas, erros ou skips. O parser foi testado novamente depois do ajuste da numeração física. A validação OpenSpec estrita também passou. `target/` não é fonte versionada; os relatórios são evidência local, não comprovação de produção.

## 8. Atualizar os READMEs dos pacotes e o índice

### 8.1 Serviço de importação

**Atualizar:** `src/main/java/com/agendamento/smart/service/dataimport/README.md`, linhas **39–41**.

**Antes — commit-base `787ae65`, mesmo caminho, linhas 36–37:**

```md
Mensagens de linha nunca interpolam nome, documento, contato ou conteúdo bruto
da célula. O arquivo real de origem não pertence ao repositório nem aos logs.
```

**Hoje — mesmo caminho, linhas 39–41:**

```md
## CSV de pacientes

`PatientCsvParser` aceita CSV UTF-8 com BOM opcional, `;` e cabeçalhos `Código`, `Nome`, `Data de cadastro` (até 10 MB). `PatientCsvImportService` valida unidade da clínica autenticada, processa cada linha em transação própria e reusa `PATIENT_IMPORT_REFERENCE` com origem fixa `ZENFISIO`. Nomes iguais com códigos diferentes permanecem registros distintos. A data externa é validada, sem substituir o `created_at` interno. O arquivo real não faz parte dos testes.
```

A nova seção resume parser, limite, transação por linha, fonte fixa, identidade por código e a diferença entre data externa e `created_at` interno. As seções XLSX anteriores continuam.

### 8.2 Controller de importação

**Atualizar:** `src/main/java/com/agendamento/smart/controller/dataimport/README.md`, linhas **31–33**.

**Antes — commit-base `787ae65`, mesmo caminho, linhas 28–29:**

```md
Os testes de contrato estão em
`PatientAppointmentImportControllerIntegrationTest` e usam XLSX sintético.
```

**Hoje — mesmo caminho, linhas 31–33:**

```md
## Importação CSV de pacientes

`POST /api/imports/patients` recebe `file` CSV e `unitId` em multipart, exige `ADMIN` e retorna `fileName`, `rowsSeen`, `patients.created/reused`, `skipped` e `errors` por linha. Arquivo inválido retorna `400 IMPORT_FILE_INVALID`; unidade fora da clínica retorna `404 TENANT_RESOURCE_NOT_FOUND`. O endpoint não devolve nomes, códigos externos ou contatos.
```

O texto registra o novo caminho HTTP, multipart, papel, contadores, códigos para arquivo/unidade inválidos e exclusão de dados pessoais da resposta. A documentação do controller XLSX permanece acima dele.

### 8.3 Índice da documentação da API

**Atualizar:** `docs/README.md`, linha **17**. **Antes:** a lista terminava em `ENTREVISTA_DE_DESCOBERTA.md` (linha 16 do commit-base). **Hoje:** a entrada do guia backend foi acrescentada imediatamente depois.

**Antes — commit-base `787ae65`, caminho `docs/README.md`, linha 16:**

```md
- [Entrevista de descoberta](ENTREVISTA_DE_DESCOBERTA.md): decisões ainda abertas e respostas que deverão atualizar os requisitos.
```

**Hoje — caminho `docs/README.md`, linhas 16–17:**

```md
- [Entrevista de descoberta](ENTREVISTA_DE_DESCOBERTA.md): decisões ainda abertas e respostas que deverão atualizar os requisitos.
- [Implementação da importação CSV de pacientes no backend](IMPLEMENTACAO-IMPORTAR-LISTAGEM-PACIENTES-CSV-BACKEND.md): guia da change `importar-listagem-pacientes-csv`, com arquivos Java e testes, comparativos antes/agora, contrato HTTP, persistência, validação e limites observados.
```

Essa inclusão torna o registro encontrável a partir do índice técnico e não altera o comportamento da API.

## 9. Sequência operacional e limites da entrega

1. Manter a API configurada com PostgreSQL e autenticação, conforme o README do repositório. O guia não executa deploy, migration ou importação de dados reais.
2. Enviar `POST /api/imports/patients` com `Authorization` da sessão administrativa, `file` CSV e `unitId` UUID da clínica. O controller exige multipart e papel `ADMIN`.
3. O serviço valida unidade e clínica; o parser rejeita arquivo incompatível antes da persistência. Cada linha estruturalmente válida passa por validação de código, nome e data e por uma transação própria.
4. Usar o resumo para conferir criados, reutilizados, ignorados e erros por linha. Reenvio do mesmo código e nome reutiliza o paciente. Nome divergente para código já associado é erro por linha.
5. Conferir a listagem de pacientes da unidade após a importação. A data externa serviu somente para validação; o cadastro tem `created_at` interno.

**Limites observados no código e nos testes:**

- A consulta de unidade verifica pertencimento à clínica, mas não exige `StatusUnit.ATIVO` neste serviço.
- O parser aceita cabeçalho válido sem registros e exige cabeçalhos exatamente escritos; não há normalização de acentos/espaços/capitalização.
- A duplicação no mesmo arquivo é marcada antes da validação da data da primeira ocorrência.
- O handler compartilhado de parte ausente/tamanho ainda usa texto de erro que menciona XLSX, embora o código seja `IMPORT_FILE_INVALID`.
- Os testes novos não exercitam todas as bordas de codificação, tamanho, concorrência e autorização anônima. A proteção por clínica é demonstrada no teste de serviço para unidade inexistente e pelo teste HTTP de papel básico; não há teste HTTP novo com unidade de outra clínica.
- **Risco inferido do código preexistente:** `CodeGeneratorListener` obtém `max(Patient.code)` globalmente, enquanto o bloqueio desta importação é por clínica. A entrega não testou importações concorrentes em clínicas diferentes nem alterou o gerador de código interno.
- Esta change não adicionou migrations, dependências Maven, campos de contato/documento, importação de agendamentos nem execução do CSV real.

## 10. Referências de manutenção

- `openspec/changes/importar-listagem-pacientes-csv/specs/patient-csv-import/spec.md`: contrato funcional.
- `src/main/java/com/agendamento/smart/dtos/dataimport/PatientCsvImportResponse.java`, linhas 5–11: DTO de saída.
- `src/main/java/com/agendamento/smart/service/dataimport/PatientCsvParser.java`, linhas 19–89: validação estrutural e leitura CSV.
- `src/main/java/com/agendamento/smart/service/dataimport/PatientCsvImportService.java`, linhas 35–130: autorização adicional, unidade, transações, referência e resumo.
- `src/main/java/com/agendamento/smart/controller/dataimport/PatientCsvImportController.java`, linhas 19–32: endpoint e `@PreAuthorize`.
- `src/test/java/com/agendamento/smart/service/dataimport/PatientCsvParserTest.java`, linhas 12–37; `PatientCsvImportServiceIntegrationTest.java`, linhas 21–60; `src/test/java/com/agendamento/smart/controller/dataimport/PatientCsvImportControllerIntegrationTest.java`, linhas 22–57: testes sintéticos.
- `src/main/java/com/agendamento/smart/service/dataimport/README.md`, linhas 39–41; `src/main/java/com/agendamento/smart/controller/dataimport/README.md`, linhas 31–33; `docs/README.md`, linha 17: documentação da entrega.
