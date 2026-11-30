# Registro de implementação da change 'refinar-agendamento-pacotes-e-legenda' — back-end

## 1. Identificação e resultado

| Campo | Valor |
| --- | --- |
| Repositório | api-agendamento-smart-api/agendamento-smart-api |
| Camada analisada | API Spring Boot/Java |
| Change visual de referência | refinar-agendamento-pacotes-e-legenda |
| Resultado no back-end | Compatibilidade preservada; nenhum arquivo Java, migration ou endpoint foi alterado por esta change |
| Data do registro | 30/11/2026 |

Este documento existe para registrar a parte de back-end da implementação
solicitada. A conclusão técnica é importante: a change refinar-agendamento-
pacotes-e-legenda foi planejada e implementada como uma mudança de experiência
no front-end. O back-end já possuía o contrato que o diálogo utiliza, e esse
contrato foi preservado.

Não seria correto escrever uma alteração Java fictícia para justificar a
melhoria visual. A tarja fixa, o espaço de rolagem, o recuo dos cards e o
controle de horas inteiras são comportamentos de apresentação. A API continua
sendo a autoridade final e continua recebendo a mesma estrutura de contratação.

## 2. Separação de escopo

### O que o front-end mudou usando o contrato existente

- reorganizou o diálogo;
- trocou selects nativos por controles pesquisáveis;
- apresentou o horário em um popover;
- limitou as opções visíveis do pacote a 07:00, 08:00, ..., 20:00;
- manteve os campos e IDs do payload;
- exibiu prévia e confirmação com as mesmas mutações;
- ajustou a matriz da agenda, a legenda e o inset visual dos cards.

### O que não foi alterado no back-end por esta change

- controller de package appointments;
- DTO de entrada;
- DTOs de prévia e confirmação;
- serviço de contratação;
- repositories;
- entidade de contrato de pacote;
- migrations;
- validação de tenant/clínica/unidade;
- autorização do principal autenticado;
- geração de datas por dias efetivos;
- idempotência;
- endpoint de status de atendimento;
- scheduler/monitor de status;
- duração ou preço dos agendamentos criados.

### Change posterior deliberadamente excluída

O fluxo de Iniciar atendimento, o estado Em atendimento e a conclusão
automática após 55 minutos pertencem à change independente
iniciar-atendimento-e-finalizacao-automatica. Essa change posterior alterou
arquivos de appointment/status no checkout, mas suas alterações não são
atribuídas a refinar-agendamento-pacotes-e-legenda neste documento.

## 3. Evidências de que não houve alteração de back-end

A árvore OpenSpec do back-end não contém uma change com o nome
refinar-agendamento-pacotes-e-legenda. A lista de changes registra a change
visual no front-end, enquanto no back-end a change de status posterior é
iniciar-atendimento-e-finalizacao-automatica.

O diff do back-end no momento do registro contém somente arquivos da change
posterior de status:

~~~text
docs/API_APPOINTMENTS.md
src/main/java/com/agendamento/smart/controller/appointment/README.md
src/main/java/com/agendamento/smart/model/appointment/README.md
src/main/java/com/agendamento/smart/repository/AppointmentRepository.java
src/main/java/com/agendamento/smart/service/appointment/AppointmentService.java
src/main/java/com/agendamento/smart/service/appointment/AppointmentStatusMonitor.java
src/main/java/com/agendamento/smart/service/appointment/README.md
src/test/java/com/agendamento/smart/controller/appointment/AppointmentReadStatusIntegrationTest.java
src/test/java/com/agendamento/smart/service/appointment/AppointmentStatusMonitorTest.java
~~~

Nenhum desses arquivos é necessário para o redesenho visual do diálogo de
pacote, da tarja ou do posicionamento da grade. Eles não devem ser revertidos
nem descritos como parte desta change.

## 4. Contrato existente consumido pelo front-end

O contrato de pacote já está definido no back-end pelos seguintes arquivos:

- [PackageAppointmentController.java](../src/main/java/com/agendamento/smart/controller/packageappointment/PackageAppointmentController.java)
- [PackageAppointmentRequest.java](../src/main/java/com/agendamento/smart/dtos/packageappointment/PackageAppointmentRequest.java)
- [PackageAppointmentPreviewResponse.java](../src/main/java/com/agendamento/smart/dtos/packageappointment/PackageAppointmentPreviewResponse.java)
- [PackageAppointmentConfirmationResponse.java](../src/main/java/com/agendamento/smart/dtos/packageappointment/PackageAppointmentConfirmationResponse.java)
- [PackageAppointmentService.java](../src/main/java/com/agendamento/smart/service/packageappointment/PackageAppointmentService.java)
- [README do controller de pacote](../src/main/java/com/agendamento/smart/controller/packageappointment/README.md)
- [spec de contratos de pacote](../openspec/changes/agendamento-automatico-por-pacotes/specs/package-appointment-contracts/spec.md)

### 4.1 Controller antes e depois

#### Antes da implementação visual

A API já expunha:

~~~java
@RestController
@RequestMapping("/api/package-appointments")
@RequiredArgsConstructor
public class PackageAppointmentController {
    private final PackageAppointmentService service;

    @PostMapping("/preview")
    public PackageAppointmentPreviewResponse preview(
            @Valid @RequestBody PackageAppointmentRequest request,
            @AuthenticationPrincipal User user) {
        return service.preview(request, user);
    }

    @PostMapping("/confirm")
    public ResponseEntity<PackageAppointmentConfirmationResponse> confirm(
            @Valid @RequestBody PackageAppointmentRequest request,
            @AuthenticationPrincipal User user,
            @RequestHeader("Idempotency-Key") String key,
            @RequestHeader(value = "X-Preview-Fingerprint", required = false)
                    String fingerprint) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.confirm(request, user, key, fingerprint));
    }

    @GetMapping("/{id}")
    public PackageAppointmentConfirmationResponse findById(
            @PathVariable UUID id,
            @AuthenticationPrincipal User user) {
        return service.findById(id, user);
    }
}
~~~

#### Depois da implementação visual

O código permanece igual. A mudança do front-end apenas passou a chamar os
mesmos endpoints com controles mais claros:

- POST /api/package-appointments/preview para simulação não reservante;
- POST /api/package-appointments/confirm para persistência;
- GET /api/package-appointments/{id} para consulta de contratação;
- header Idempotency-Key obrigatório na confirmação;
- header X-Preview-Fingerprint opcional para impedir confirmação de prévia
  desatualizada.

Não há endpoint novo para o seletor de horários. As horas inteiras são uma
lista local do front-end, não um catálogo que a API precise servir.

### 4.2 DTO de entrada antes e depois

O DTO atual e o DTO usado antes do redesign são o mesmo:

~~~java
public record PackageAppointmentRequest(
        @NotNull UUID packageId,
        @NotNull UUID patientId,
        @NotNull UUID unitId,
        @NotNull LocalDate startDate,
        @NotNull LocalTime time,
        UUID professionalId,
        @NotEmpty Set<PackageWeekDay> effectiveWeekDays) {}
~~~

Correspondência com o formulário:

| Campo do diálogo | Campo do DTO | Regra |
| --- | --- | --- |
| Pacote | packageId | UUID obrigatório e pacote ativo na unidade |
| Paciente | patientId | UUID obrigatório e paciente vinculado à unidade |
| Unidade | unitId | UUID obrigatório e dentro do escopo do principal |
| Data inicial | startDate | LocalDate obrigatório |
| Horário | time | LocalTime obrigatório; o front oferece horas inteiras |
| Profissional | professionalId | UUID opcional |
| Dias efetivos | effectiveWeekDays | conjunto não vazio |

A seleção de 07:00, 08:00 até 20:00 muda apenas o valor de LocalTime que o
front envia. Nenhum campo foi renomeado, removido ou criado.

### 4.3 Resposta de prévia e confirmação

As respostas também permaneceram:

~~~java
public record PackageAppointmentPreviewResponse(
        UUID packageId,
        UUID patientId,
        UUID unitId,
        BigDecimal totalPrice,
        LocalDate firstDate,
        LocalDate lastDate,
        List<PackageAppointmentSession> sessions,
        String fingerprint) {}
~~~

~~~java
public record PackageAppointmentConfirmationResponse(
        UUID contractId,
        List<UUID> appointmentIds,
        PackageAppointmentPreviewResponse preview) {}
~~~

O redesign usa:

- sessions para exibir as sessões calculadas;
- firstDate e lastDate para o resumo;
- fingerprint para a confirmação segura;
- appointmentIds e contractId depois da confirmação.

A interface só libera a confirmação se a seleção atual ainda corresponde ao
contexto da prévia. A API repete a validação e não confia na interface.

## 5. Serviço de pacote: regras que permaneceram autoritativas

O serviço existente mantém a ordem de validação e persistência:

~~~java
@Transactional(readOnly = true)
public PackageAppointmentPreviewResponse preview(
        PackageAppointmentRequest request,
        User user) {
    requireUnitScope(user, request.unitId());
    ServicePackageDefinition definition =
            findPackage(request.packageId(), request.unitId(), user);
    validatePatient(request.patientId(), definition, request.unitId());
    List<PackageAppointmentSession> sessions = sessions(definition, request);
    return response(definition, request, sessions);
}
~~~

Essa ordem significa:

1. a unidade deve estar autorizada para o usuário;
2. o pacote deve existir na clínica, estar ativo e pertencer à unidade;
3. o paciente deve pertencer à mesma unidade;
4. somente depois são calculadas as sessões;
5. a prévia retorna dados sem gravar contrato ou agendamento.

A confirmação existente continua transacional e idempotente:

~~~java
@Transactional
public PackageAppointmentConfirmationResponse confirm(
        PackageAppointmentRequest request,
        User user,
        String key,
        String fingerprint) {
    if (key == null || key.isBlank()) {
        throw new DomainException(
                "IDEMPOTENCY_KEY_REQUIRED",
                "Idempotency-Key é obrigatório.",
                HttpStatus.BAD_REQUEST);
    }

    var existing = contractRepository
            .findByClinicIdAndIdempotencyKey(
                    user.getClinic().getId(), key);

    if (existing.isPresent()) {
        return new PackageAppointmentConfirmationResponse(
                existing.get().getId(),
                List.of(),
                preview(request, user));
    }

    PackageAppointmentPreviewResponse preview = preview(request, user);

    if (fingerprint != null
            && !fingerprint.equals(preview.fingerprint())) {
        throw new DomainException(
                "STALE_PACKAGE_PREVIEW",
                "A prévia do pacote está desatualizada.",
                HttpStatus.CONFLICT);
    }

    // contrato e agendamentos são persistidos no mesmo fluxo transacional
    ...
}
~~~

A implementação visual não alterou esse processo. Em particular:

- o front não tenta criar agendamentos durante a prévia;
- o front não calcula a autoridade de unidade;
- o front não decide se um pacote está ativo;
- o front não bypassa conflito ou capacidade;
- o front não gera sua própria chave para substituir a do adaptador;
- o back-end continua podendo rejeitar qualquer valor inválido ou fora de
  escopo.

## 6. Geração temporal e a regra de horas inteiras

O back-end já recebe LocalDate e LocalTime e combina esses valores com o fuso
da unidade para criar o instante de cada sessão:

~~~java
private List<PackageAppointmentSession> sessions(
        ServicePackageDefinition definition,
        PackageAppointmentRequest request) {
    ZoneId zone = ZoneId.of(definition.getUnit().getTimeZone());
    Set<DayOfWeek> days = request.effectiveWeekDays()
            .stream()
            .map(this::day)
            .collect(java.util.stream.Collectors.toSet());

    List<PackageAppointmentSession> result = new ArrayList<>();
    LocalDate date = request.startDate();

    while (result.size() < definition.getTotalSessions()) {
        if (days.contains(date.getDayOfWeek())) {
            ZonedDateTime z = ZonedDateTime.of(
                    date, request.time(), zone);
            result.add(new PackageAppointmentSession(
                    result.size() + 1,
                    date,
                    request.time(),
                    z.toInstant()));
        }
        date = date.plusDays(1);
    }
    return result;
}
~~~

Como era:

- qualquer LocalTime válido recebido pelo cliente era representado conforme o
  contrato;
- a API não precisava conhecer a forma visual do input;
- a data e o horário eram combinados no fuso IANA da unidade.

Como está após a change:

- o front oferece somente horas inteiras entre 07:00 e 20:00 para contratação
  por pacote;
- o back continua aceitando e validando o tipo LocalTime do contrato;
- nenhum arredondamento foi acrescentado no serviço;
- horários intermediários da agenda manual, como 07:10, não são alterados por
  essa regra visual;
- a regra de 07:00–20:00 não foi transformada em uma nova regra global de
  funcionamento da unidade.

Essa distinção é essencial. O pedido de remover horas fracionadas se refere ao
controle do agendamento por pacote. Não se deve bloquear no back-end toda e
qualquer contratação ou agendamento manual de minuto intermediário sem uma
change de domínio própria.

## 7. Implementação passo a passo da compatibilidade

### Passo 1 — Conferir a change de contrato

O contrato usado pelo diálogo é responsabilidade da change de domínio
agendamento-automatico-por-pacotes e das mudanças de escopo de unidade. Antes
da implementação visual, foram conferidos:

- endpoint de preview;
- endpoint de confirmação;
- unitId obrigatório;
- fingerprint da prévia;
- Idempotency-Key;
- resposta de sessões;
- vínculo entre paciente e unidade;
- autorização por clínica e unidade.

A implementação visual não substituiu essas changes e não mascarou a ausência de
um contrato.

### Passo 2 — Não criar endpoint para o seletor

O seletor visual não consulta horários por tecla nem ao abrir o popover. A lista
é construída no front, com 14 opções previsíveis. Por isso, não foi necessário:

- criar GET de horários;
- criar tabela de slots;
- criar enum de pacote para horas inteiras;
- alterar o DTO;
- alterar a regra temporal do serviço;
- alterar banco ou migration.

Se no futuro o horário precisar respeitar funcionamento, feriados, bloqueios ou
capacidade em tempo real, isso deverá ser especificado e implementado como
mudança de domínio no back-end.

### Passo 3 — Manter o payload

O front continua enviando:

~~~json
{
  "packageId": "uuid-do-pacote",
  "patientId": "uuid-do-paciente",
  "unitId": "uuid-da-unidade",
  "startDate": "2026-08-20",
  "time": "08:00",
  "professionalId": null,
  "effectiveWeekDays": ["MONDAY", "WEDNESDAY", "FRIDAY"]
}
~~~

O valor 08:00 é apenas um exemplo da lista controlada. O caminho HTTP, o nome
dos campos e os headers permanecem os mesmos.

### Passo 4 — Preservar segurança no servidor

O fato de o front desabilitar um controle não é autorização. O servidor continua
responsável por:

- derivar a clínica do usuário autenticado;
- verificar unidade permitida;
- rejeitar pacote fora da clínica ou unidade;
- verificar paciente vinculado à unidade;
- validar pacote ativo;
- revalidar a prévia na confirmação;
- impedir duplicidade pela chave de idempotência;
- persistir contrato e sessões de forma transacional.

### Passo 5 — Validar que a mudança visual não quebrou a integração

Como não houve diff Java para esta change, a validação se concentra em:

- testes do front que observam o payload enviado;
- testes do front que observam os headers;
- testes existentes do serviço de pacote;
- build e suíte do back-end para confirmar que o checkout continua compilável;
- inspeção do diff para garantir que não há migration ou endpoint acidental.

## 8. O que não foi implementado no back-end por esta change

### 8.1 Tarja fixa e rodapé

A tarja fixa não é um footer de API. Ela é um elemento visual da agenda:

- usa CSS position fixed;
- respeita a largura da sidebar com uma variável do layout;
- reserva espaço via padding no wrapper rolável;
- não precisa de persistência ou endpoint;
- não altera os dados retornados pela agenda.

### 8.2 Margem dos cartões

O recuo de 4px é aplicado nos estilos inline do card no front-end. O modelo
da API continua retornando o instante real e a duração real. Não há campo
insetPx, marginPx ou visualTopPx no DTO.

### 8.3 Horários intermediários

A API não foi instruída por esta change a arredondar 07:10, 07:30 ou 08:45.
Esses minutos continuam sendo dados válidos do modelo temporal. O front
apenas não oferece esses valores no seletor de pacote novo; a grade continua
renderizando qualquer horário real retornado pela API.

### 8.4 Status de atendimento

Não foram criados, nesta change:

- status Em atendimento;
- endpoint PATCH de início;
- tarefa agendada de finalização;
- monitoramento de 55 minutos;
- transição para Atendida;
- novas cores de status;
- novas permissões de atendimento.

Esses itens pertencem a iniciar-atendimento-e-finalizacao-automatica e ficam
fora deste documento.

## 9. Arquivos do contrato que devem permanecer estáveis

| Arquivo | Responsabilidade | Situação nesta change |
| --- | --- | --- |
| [PackageAppointmentController.java](../src/main/java/com/agendamento/smart/controller/packageappointment/PackageAppointmentController.java) | Rotas preview, confirm e consulta. | Sem alteração. |
| [PackageAppointmentRequest.java](../src/main/java/com/agendamento/smart/dtos/packageappointment/PackageAppointmentRequest.java) | Payload de entrada e validações básicas. | Sem alteração. |
| [PackageAppointmentPreviewResponse.java](../src/main/java/com/agendamento/smart/dtos/packageappointment/PackageAppointmentPreviewResponse.java) | Resultado não reservante e fingerprint. | Sem alteração. |
| [PackageAppointmentConfirmationResponse.java](../src/main/java/com/agendamento/smart/dtos/packageappointment/PackageAppointmentConfirmationResponse.java) | Resultado da confirmação. | Sem alteração. |
| [PackageAppointmentService.java](../src/main/java/com/agendamento/smart/service/packageappointment/PackageAppointmentService.java) | Escopo, geração de sessões, fingerprint e persistência. | Sem alteração. |
| [PackageAppointmentContract.java](../src/main/java/com/agendamento/smart/model/packageappointment/PackageAppointmentContract.java) | Snapshot persistido da contratação. | Sem alteração. |
| [PackageAppointmentContractRepository.java](../src/main/java/com/agendamento/smart/repository/PackageAppointmentContractRepository.java) | Busca por clínica/chave e contrato. | Sem alteração. |

## 10. Verificações e evidências

### Back-end

A verificação geral registrada para o checkout foi:

~~~bash
./mvnw clean verify
~~~

Resultado registrado no ciclo de implementação: build aprovado com 106 testes.
Esse comando é uma verificação geral do repositório, não uma nova suíte criada
pela change visual.

Os testes de pacote já existentes continuam sendo a referência de domínio para:

- prévia sem persistência;
- unidade autorizada;
- paciente compatível;
- pacote ativo;
- fingerprint;
- confirmação idempotente;
- criação das sessões.

### Front-end observando o contrato

A suíte direcionada executada no front-end passou:

~~~bash
npm run test -- \
  src/features/packages/__tests__/package-appointment-dialog.integration.test.tsx \
  src/components/__tests__/app-topbar.test.tsx \
  src/features/appointments/__tests__/appointments-page.integration.test.tsx \
  --reporter=dot --silent --maxWorkers=1
~~~

Resultado: 3 arquivos e 45 testes aprovados.

Entre os cenários, foram confirmados:

- unitId enviado na prévia;
- unitId enviado na confirmação;
- Idempotency-Key presente;
- X-Preview-Fingerprint presente;
- horário 08:00 enviado como valor selecionado;
- ausência de 07:30 e 08:30 na interface;
- prévia invalidada ao mudar o horário.

### Ausência de validação OpenSpec específica

Não existe uma change back-end chamada refinar-agendamento-pacotes-e-legenda para
validar. O back-end não recebeu delta spec desta change porque não recebeu
comportamento novo. A change de contrato de pacote continua sendo a fonte para
as regras da API, e a change posterior de status deve ser validada
separadamente.

## 11. Como reproduzir a análise

Na raiz da API:

~~~bash
./mvnw clean verify
openspec list --json
git diff --name-only
~~~

Para conferir o contrato manualmente:

~~~bash
sed -n '1,120p' \
  src/main/java/com/agendamento/smart/controller/packageappointment/PackageAppointmentController.java

sed -n '1,120p' \
  src/main/java/com/agendamento/smart/dtos/packageappointment/PackageAppointmentRequest.java

sed -n '1,180p' \
  src/main/java/com/agendamento/smart/service/packageappointment/PackageAppointmentService.java
~~~

O resultado esperado para a análise de escopo é:

- endpoints de pacote ainda em /api/package-appointments;
- request com packageId, patientId, unitId, startDate, time,
  professionalId e effectiveWeekDays;
- preview transacionalmente não persistente;
- confirmação com Idempotency-Key;
- nenhum arquivo de package appointment no diff desta change.

## 12. Rollback e manutenção

Como esta parte não alterou código do back-end, não existe migration ou dado
para reverter. O rollback visual é feito no repositório do front-end.

Se uma alteração futura precisar mudar o contrato, deve seguir uma nova change
com:

1. proposal descrevendo endpoint, DTO, segurança e dados;
2. delta spec na capability correta;
3. design para timezone, conflitos, idempotência e compatibilidade;
4. testes de serviço e integração;
5. migration somente se o modelo persistido realmente mudar;
6. validação estrita antes de implementação/arquivamento.

Não se deve introduzir uma validação global de “horas inteiras” no back-end
apenas para reproduzir um detalhe do seletor visual. O requisito atual é
localizado ao agendamento por pacote no front-end.

## 13. Conclusão técnica

O back-end está compatível com a implementação visual porque o contrato de
agendamento por pacote não foi alterado:

- os mesmos endpoints continuam sendo chamados;
- os mesmos campos continuam sendo enviados;
- a unidade continua fazendo parte do escopo e do fingerprint;
- a prévia continua não reservante;
- a confirmação continua protegida por fingerprint e idempotência;
- o servidor continua validando clínica, unidade, paciente e pacote;
- nenhuma migration ou persistência nova foi criada;
- a tarja fixa e o recuo dos cards permanecem exclusivamente no front-end;
- o ciclo de status de atendimento foi excluído por pertencer a outra change.

Esse é o resultado correto para a camada de API: preservar o contrato e suas
garantias enquanto o front-end melhora a apresentação e restringe localmente as
opções visíveis de horário.
