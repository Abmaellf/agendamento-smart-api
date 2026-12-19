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
