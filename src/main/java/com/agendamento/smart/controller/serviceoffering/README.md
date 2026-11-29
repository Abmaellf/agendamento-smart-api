# API de serviços oferecidos

O controller expõe a gestão administrativa de `SERVICE_OFFERING` no escopo da
clínica do principal autenticado.

- `GET /api/service-offerings`: lista paginada, ordenada por nome, com filtros
  opcionais `name`, `durationMinutes` e `capacity`;
- `GET /api/service-offerings/{id}`: consulta o detalhe;
- `POST /api/service-offerings`: cria;
- `PATCH /api/service-offerings/{id}`: atualiza nome, duração, preço e
  capacidade;
- `DELETE /api/service-offerings/{id}`: remove somente quando não há relações.

Todas as rotas exigem `ROLE_ADMIN`. A clínica não é recebida do cliente: é
derivada do usuário autenticado. Registros de outra clínica respondem
`SERVICE_OFFERING_NOT_FOUND`, sem revelar sua existência.

O catálogo operacional continua em `GET /api/services`, e o `PUT
/api/services/{id}` legado permanece disponível para duração e preço.
