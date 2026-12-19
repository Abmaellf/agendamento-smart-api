# API de pacotes de serviço

A clínica é sempre derivada do principal autenticado. A leitura do catálogo é operacional e pode ser feita por qualquer usuário autenticado; a gestão da definição permanece exclusiva de `ROLE_ADMIN`:

- `GET /api/service-packages` lista com filtros opcionais `unitId`, `serviceId`, `active`, `totalSessions` e `name`, além de `page` (zero-based, padrão `0`) e `size` (padrão `10`, máximo `100`). A resposta contém `content`, `page`, `size`, `totalElements`, `totalPages` e `last`, ordenada por nome ascendente. Para `USER`, a resposta é limitada aos pacotes ativos da unidade associada à sessão; uma unidade externa retorna `TENANT_RESOURCE_NOT_FOUND`;
- `POST /api/service-packages` cria uma definição (`ROLE_ADMIN`);
- `GET /api/service-packages/{id}` consulta uma definição (`ROLE_ADMIN`);
- `PATCH /api/service-packages/{id}` atualiza a definição (`ROLE_ADMIN`);
- `PATCH /api/service-packages/{id}/status` ativa ou desativa sem remoção física (`ROLE_ADMIN`).

Não há `DELETE`. Em uma definição com futuros vínculos de agendamento, a SPEC 02 fará o serviço devolver `PACKAGE_IMMUTABLE` (409) para edição e situação.

O `GET` também retorna `unitCode` e `allowWeekDayEdit`. Para `USER`, lista
somente pacotes ativos e elegíveis: dias úteis não vazios e distintos, com
sessões suficientes. Pacote legado inválido continua consultável pelo catálogo
administrativo e não pode ser contratado.

A resposta do `POST` mantém os campos de origem e inclui `replicatedPackages`.
O corpo aceita `allowWeekDayEdit` e `replicateToUnitIds`; destinos só são aceitos
na criação. Uma chave `Idempotency-Key` associa o usuário, clínica e conteúdo
canônico. Reenvio igual devolve os mesmos IDs; reuso com outro conteúdo retorna
`PACKAGE_IDEMPOTENCY_CONFLICT` (409). Destinos inválidos são recusados antes
de gravar e a transação reverte qualquer falha parcial.
