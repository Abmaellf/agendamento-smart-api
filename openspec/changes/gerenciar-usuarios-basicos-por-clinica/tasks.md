# Tasks

## 1. Modelo e cota

- [ ] 1.1 Adicionar migration V019 e campos de `active`/`maxActiveUsers` com defaults e checks; verificar upgrade e instalação limpa no PostgreSQL de testes sem desativar contas existentes.
- [ ] 1.2 Implementar contagem e bloqueio transacional por clínica para criação/reativação, incluindo o cadastro legado; verificar com testes a cota cheia, a última vaga concorrente e que `ADMIN` não consome vaga.

## 2. Gestão administrativa

- [ ] 2.1 Implementar `GET /api/users` e `POST /api/users` com DTOs seguros e isolamento por clínica; verificar com testes HTTP o contrato, o acesso `ADMIN`, a negação a `USER` e a unidade externa.
- [ ] 2.2 Implementar `PATCH /api/users/{id}` com senha opcional e conflito de mudança de unidade de profissional vinculado; verificar com testes atualização, preservação de senha e ausência de alteração entre clínicas.
- [ ] 2.3 Implementar `PATCH /api/users/{id}/status` para desativar/reativar sem remoção física; verificar com testes a ocupação da cota, idempotência e negação de gestão de `ADMIN`.
- [ ] 2.4 Documentar os novos endpoints, a cota e a política de vínculo nos READMEs dos módulos de usuário, clínica e migrations; conferir exemplos contra as respostas dos testes.

## 3. Sessão e integração

- [ ] 3.1 Impedir login, refresh e uso de token por `USER` inativo; verificar com testes HTTP o corte de sessão anterior à desativação e o retorno de acesso após reativação.
- [ ] 3.2 Executar os testes de API afetados e `./mvnw verify`, registrar falhas de ambiente se houver, e validar a change com `openspec validate gerenciar-usuarios-basicos-por-clinica --strict`.

## Workflow follow-up

- Arquivar a change somente após os testes e a revisão integrada com o frontend confirmarem o contrato.
