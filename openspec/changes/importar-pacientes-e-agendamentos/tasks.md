# Tasks

## 1. Dependência, migration e contratos

- [x] 1.1 Adicionar a dependência OOXML aprovada e limites de upload/linhas; verificar `./mvnw -q -DskipTests compile` e a configuração efetiva do build.
- [x] 1.2 Criar a migration seguinte à versão atual para referências de paciente e linha, índices, unicidade e foreign keys por clínica; verificar a aplicação em PostgreSQL descartável e a preservação das migrations existentes.
- [x] 1.3 Criar DTOs de request multipart, resumo, default e issue sem entidade JPA nem dados pessoais; verificar testes de serialização e códigos de erro estáveis.

## 2. Parser e normalização

- [x] 2.1 Implementar parser da primeira aba com normalização de cabeçalhos, limite de tamanho/linhas e formatos `dd/MM/yyyy`, `HH:mm` e `HH:mm:ss`; verificar testes unitários para cabeçalho acentuado, célula vazia, workbook inválido e duração.
- [x] 2.2 Implementar mapa de status, fallback de 55 minutos, preço `0.00`, capacidade 10 e avisos/erros por número de linha; verificar testes para status conhecido/desconhecido e campo essencial ausente.

## 3. Caso de uso de importação

- [x] 3.1 Implementar resolução da clínica autenticada, unidade ativa/padrão, serviço escolhido ou `Atendimento importado` e profissional com correspondência única; verificar testes de unidade e isolamento com recursos de outra clínica.
- [x] 3.2 Implementar referências de pacientes por `(clinic, source, externalId)`, fallback de nome na unidade e tratamento de nomes ambíguos/IDs distintos; verificar teste de reuso, duas pessoas homônimas e concorrência de referência.
- [x] 3.3 Implementar criação de appointments históricos com autoria, fuso, status mapeado, snapshots e `rowKey` idempotente; verificar teste de data passada, reenvio da mesma linha e divergência sem duplicação.
- [x] 3.4 Compartilhar ou extrair a validação de conflitos/capacidade do fluxo manual e processar cada linha em transação independente; verificar testes de paciente/profissional/capacidade, persistência parcial e rollback somente da linha falha.

## 4. Controller, segurança e documentação

- [x] 4.1 Expor `POST /api/imports/patients-appointments` com `ADMIN`, validação antes do primeiro commit e resumo `200`; verificar MockMvc para sucesso, arquivo inválido, anônimo, `USER`, unidade estrangeira e serviço estrangeiro.
- [x] 4.2 Atualizar README dos pacotes de controller, DTO, service e migration com contrato, defaults, códigos, limites e ausência de dados pessoais; verificar revisão contra os testes de integração.

## 5. Verificação integrada

- [x] 5.1 Executar os testes direcionados da importação e a suíte de integração com PostgreSQL descartável usando fixture XLSX sintética; verificar contagens, status, tenant, idempotência e que o arquivo real não é versionado nem logado.
- [x] 5.2 Executar `./mvnw clean verify` e `openspec validate importar-pacientes-e-agendamentos --strict`; registrar falhas preexistentes, testes bloqueados por ambiente e o resultado real antes de marcar a change concluída.

## Workflow follow-up

- Sincronizar a spec principal `patient-appointment-import` somente após as tarefas e verificações concluídas.
- Arquivar a change depois da revisão do contrato pelo frontend e da validação final.
