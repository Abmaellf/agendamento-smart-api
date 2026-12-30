# API de agendamento por pacote

Todos os endpoints usam a clínica e o escopo de unidades do principal autenticado:

- `POST /api/package-appointments/preview` valida e simula a contratação;
- `POST /api/package-appointments/confirm` confirma a contratação, exigindo `Idempotency-Key`;
- `GET /api/package-appointments/{id}` consulta uma contratação acessível.

O corpo de preview e confirmação exige `unitId`. Para `USER`, a unidade deve ser a unidade associada à sessão. Para `ADMIN`, deve ser uma unidade da própria clínica. O pacote precisa estar ativo nessa unidade e o paciente precisa estar vinculado a ela; incompatibilidades retornam `TENANT_RESOURCE_NOT_FOUND` sem persistência parcial.

O `unitId` também integra o fingerprint retornado pela prévia, evitando que uma confirmação reutilize uma prévia de outra unidade.

Pacotes elegíveis precisam estar ativos, conter somente dias úteis e ter
sessões suficientes. Prévia e confirmação validam novamente clínica, unidade,
paciente, política e dias efetivos. Com `allowWeekDayEdit=false`, o conjunto de
dias efetivos deve coincidir com o configurado; quando `true`, pode conter
outros dias úteis, sem exceder o total de sessões.

A confirmação exige `Idempotency-Key` e `X-Preview-Fingerprint`. A chave é
vinculada à pessoa usuária e ao conteúdo da solicitação; uma repetição idêntica
retorna o mesmo contrato, enquanto reuso incompatível retorna conflito. A
confirmação bloqueia a definição do pacote, compara novamente a prévia e grava
contrato, snapshot e sessões numa única transação. O snapshot conserva
descrição, política, dias configurados e efetivos e datas.

## Histórico de contratações por paciente

`GET /api/package-contracts?patientId=<uuid>&page=0&size=10` exige paciente e autenticação. A consulta limita as contratações à clínica e às unidades autorizadas do principal e exige que o paciente continue vinculado a uma dessas unidades. `page` começa em zero; `size` aceita de 1 a 100. A resposta contém `content`, `page`, `size`, `totalElements`, `totalPages` e `last`, com ordem `createdAt DESC, id DESC`. Paciente fora do escopo recebe `TENANT_RESOURCE_NOT_FOUND` (404); paginação inválida recebe `PACKAGE_PAGINATION_ERROR` (400). Ausência de autenticação recebe 401; `patientId` ausente ou UUID inválido recebe 400.

Cada item contém `id`, `patientId`, `packageId`, `createdAt`, `description` histórica (de `sourceDescription`), `serviceId`, `unitId`, `unitName`, `totalSessions` e `totalPrice`. `unitName` é o nome atual da unidade; a descrição contratada não é reconstituída do pacote administrativo. Contratos antigos sem `sourceDescription` podem retornar `description: null`.

`GET /api/package-contracts/{id}` retorna `{ contract, appointments }`. `contract` tem os mesmos campos do item da lista. Cada atendimento em `appointments` tem `id`, `sequence`, `date`, `time` e `status` atuais, em ordem de sequência original. A sequência vem da chave persistida na criação (`pkg:<contractId>:<sequence>`); um vínculo sem essa chave falha a leitura do detalhe como dado inconsistente (500), sem inventar ordem histórica. Contratação fora do escopo recebe `TENANT_RESOURCE_NOT_FOUND` (404). Clínica, unidade e vínculo atual do paciente são validados novamente no detalhe. Os status atuais são `AGENDADO`, `ATENDENDO`, `CANCELADO`, `FALTA` e `FINALIZADO`.

O endpoint anterior `GET /api/package-appointments/{id}` preserva seu contrato de confirmação (`contractId`, `appointmentIds`, `preview`). A nova consulta é somente de leitura; não cria reposições nem altera atendimentos.
