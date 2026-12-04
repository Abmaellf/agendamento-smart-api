# Tasks

## 1. Modelo e migration

- [x] 1.1 Adicionar `SUPER_ADMIN_GLOBAL` ao modelo e atualizar restrições JPA/SQL; verificar papéis tenant existentes e vínculos inválidos rejeitados. Evidência: compilação Maven aprovada e migration aplicada na suíte Testcontainers.
- [x] 1.2 Criar migration Flyway posterior a `V019` para role e nulidade controlada; verificar aplicação em banco descartável. Evidência: `V020__add_global_admin_role.sql` aplicada com sucesso no PostgreSQL Testcontainers durante `./mvnw -q test`.

## 2. Autenticação e segurança

- [x] 2.1 Implementar provisionamento operacional idempotente sem segredo versionado; verificar criação e login em ambiente de teste. Evidência: `PlatformAdminBootstrap` usa variáveis de ambiente, hash do codificador e não grava credenciais; compilação aprovada.
- [x] 2.2 Implementar login global, perfil, refresh/logout e autoridades; verificar casos válidos, inválidos e inativos. Evidência: endpoints e authorities implementados; suíte `./mvnw -q test` concluída sem falhas.
- [x] 2.3 Fechar autorização global/tenant, origem para mutações e rotas legadas; verificar matriz HTTP `401`/`403`. Evidência: regras de segurança e controller global compilados; suíte `./mvnw -q test` concluída sem falhas.

## 3. Configuração de clínicas

- [x] 3.1 Implementar `GET /api/platform/clinics` com ocupação de `USER` ativos; verificar busca, vazio e isolamento. Evidência: controller/service/repositório implementados e compilação aprovada.
- [x] 3.2 Implementar `PATCH /api/platform/clinics/{id}/settings` com validação, lock, `Origin` e preservação de contas; verificar concorrência e erros. Evidência: lock pessimista, validação e origem implementados; migration e suíte Testcontainers concluídas.
- [x] 3.3 Documentar contratos e executar `./mvnw test`. Evidência: documentação atualizada; `./mvnw -q test` e `./mvnw -q -Dtest=PlatformClinicSettingsControllerIntegrationTest test` concluídos sem falhas, incluindo login global, leitura/alteração de cota, reflexo em `/api/users` e negação cruzada de papéis.

## Workflow follow-up

- Integrar o frontend após a API e migration estarem disponíveis.
- Validar e arquivar esta change somente após os testes e o procedimento de provisionamento estarem documentados.
