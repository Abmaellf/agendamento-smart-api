# Tasks

- [ ] 1. Criar migration versionada e modelos/DTOs de código de unidade, política, snapshot e idempotência; verificar isolamento e backfill em PostgreSQL descartável.
- [ ] 2. Gerar descrição canônica, validar dias úteis/sessões e recusar edição de pacote usado; testar regras e documentar.
- [ ] 3. Replicar atomicamente para unidades autorizadas com `Idempotency-Key` e payload hash; testar retry, conflito e rollback.
- [ ] 4. Aplicar política/elegibilidade em prévia e confirmação, proteger fingerprint e vincular atendimentos ao contrato; testar histórico, stale e idempotência.
- [ ] 5. Executar testes relevantes e `openspec validate padronizar-pacotes-e-replicacao-por-unidade --strict`; registrar bloqueios reais.
