# Spec Delta

## Purpose

Importar listagens CSV de pacientes de uma fonte externa para a clínica autenticada com referência de origem estável e resultado revisável.

## ADDED Requirements

### Requirement: Upload CSV restrito à administração

O sistema MUST aceitar `POST /api/imports/patients` em `multipart/form-data` com `file`, `unitId` e origem fixa `ZENFISIO`. Somente `ADMIN` autenticado MUST poder importar. A unidade MUST pertencer à clínica da sessão e a API MUST ignorar qualquer identificação de clínica no arquivo.

#### Scenario: ADMIN envia arquivo válido
- **WHEN** ADMIN envia CSV válido e unidade da sua clínica
- **THEN** a API MUST retornar resumo da importação e os pacientes MUST pertencer à clínica e unidade selecionadas

#### Scenario: Permissão ou unidade inválida
- **WHEN** BASIC, visitante ou ADMIN com unidade de outra clínica tenta importar
- **THEN** a API MUST rejeitar a operação sem criar pacientes

### Requirement: Formato e validação do CSV

O arquivo MUST ser CSV UTF-8 com BOM opcional, delimitado por ponto e vírgula, com cabeçalhos `Código`, `Nome` e `Data de cadastro`. A API MUST rejeitar arquivo vazio, tamanho acima de 10 MB, cabeçalho ausente ou codificação inválida antes de persistir linhas. Colunas adicionais MUST ser ignoradas. `Data de cadastro` MUST ser validada como `dd/MM/yyyy HH:mm:ss`, mas não MUST substituir a data de criação auditável do sistema.

#### Scenario: Arquivo incompatível
- **WHEN** cabeçalho, codificação ou estrutura CSV é inválida
- **THEN** a API MUST retornar `400` com `IMPORT_FILE_INVALID` sem persistência

#### Scenario: Linha inválida
- **WHEN** uma linha não possui código, nome válido ou data válida
- **THEN** a API MUST ignorar só essa linha e informar número e código de erro no resumo

### Requirement: Identidade por código de origem

A API MUST usar `(clínica, ZENFISIO, Código)` como identidade, preservar pacientes distintos mesmo com nomes iguais e reutilizar a referência em novos envios. Um código existente com nome divergente MUST gerar erro por linha sem atualizar o cadastro. Pacientes sem essa referência MUST não ser mesclados automaticamente por nome.

#### Scenario: Mesmo nome, códigos distintos
- **WHEN** duas linhas têm o mesmo nome e códigos diferentes
- **THEN** a API MUST criar dois pacientes distintos

#### Scenario: Reenvio do arquivo
- **WHEN** o mesmo código e nome são importados novamente
- **THEN** a API MUST reutilizar o paciente, sem duplicação, e vinculá-lo à unidade selecionada se necessário

### Requirement: Resultado e tela de importação

A API MUST responder com nome seguro do arquivo, linhas analisadas, pacientes criados/reutilizados, linhas ignoradas e erros por número de linha, sem retornar nomes, códigos de origem, documentos ou contatos. A tela MUST apresentar seleção CSV/unidade, estado de envio e resumo, atualizar a listagem após sucesso e ocultar o envio para BASIC.

#### Scenario: Resultado parcial
- **WHEN** há linhas válidas e inválidas
- **THEN** as válidas MUST permanecer cadastradas e a tela MUST mostrar contadores e erros por linha
