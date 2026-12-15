# Design

## Context

O estado efetivo do banco é construído hoje por `V001`–`V020`, incluindo a
renomeação histórica de `SCHEDULING` para `APPOINTMENT` e alterações posteriores
de pacotes, autenticação, importação e papéis. As seeds ficam em nove arquivos
repetíveis no local `classpath:db/seed/dev`; o profile `test` os carrega, enquanto
`homo` e `prod` carregam apenas `classpath:db/migration`.

Esta change pode quebrar o histórico aplicado porque a base é uma simulação não
oficial e será recriada. O histórico dos arquivos removidos continua disponível
no Git; ele não será tratado como caminho de upgrade para uma base persistente.

## Goals / Non-Goals

**Goals:**

- produzir uma instalação limpa equivalente ao schema final observado em V020;
- reduzir a quantidade de arquivos de migration sem perder constraints, índices,
  relacionamentos, checks e domínios usados pelo código atual;
- agrupar as seeds em quatro arquivos repetíveis, com ordem explícita de FK;
- manter seeds somente no bootstrap local/teste;
- entregar um runbook de reset, execução, validação e recuperação segura.

**Non-Goals:**

- migrar dados de MySQL, da simulação ou de um ambiente real;
- oferecer upgrade automático de uma base já marcada com o histórico V001–V020;
- alterar endpoints, regras de autorização, entidades JPA ou contratos HTTP;
- habilitar seeds em homologação ou produção;
- usar `flyway repair` como substituto de migração ou conversão de dados.

## Decisions

### 1. Um baseline canônico para o schema

Criar um único arquivo versionado inicial, por exemplo
`V001__create_current_schema.sql`, com a definição final de todas as tabelas e
objetos hoje produzidos por V001–V020. O conteúdo será montado em ordem de
dependência: entidades raiz, vínculos de clínica/unidade, catálogo e
profissionais, agenda, pacotes, autenticação e referências de importação.

Escolhemos um baseline único porque a simulação ainda não é um contrato de
produção e as etapas intermediárias não precisam ser reproduzidas. Manter
várias migrations apenas para conservar a narrativa histórica reduziria menos
arquivos e deixaria renames e backfills obsoletos no caminho de uma instalação
nova.

Alternativa rejeitada: editar ou renumerar V001–V020. Isso preservaria checksums
ambíguos e tornaria impossível distinguir uma base antiga de uma base criada
com o schema consolidado.

### 2. As migrations antigas saem do classpath executável

Remover os arquivos V001–V020 do diretório ativo e registrar a quebra no
runbook. O Git preserva o conteúdo histórico por commit; não será criado um
segundo diretório que o Flyway possa descobrir acidentalmente.

O baseline não deve usar `baselineOnMigrate` para mascarar uma base existente:
o procedimento pressupõe volume descartável e banco vazio. Uma base persistente
exige exportação e plano de migração independente.

### 3. Quatro grupos de seeds determinísticas

Consolidar os arquivos em uma sequência equivalente a:

1. clínica e unidades;
2. usuários e pacientes;
3. serviços, profissionais e vínculos profissional-serviço;
4. appointments e vínculos paciente-unidade derivados.

Cada grupo continuará com IDs fixos, `ON CONFLICT`/idempotência compatível com
as constraints atuais e comentários que identifiquem uso exclusivo local. O
último grupo poderá inserir `PATIENT_UNIT` a partir dos appointments e completar
pacientes sem histórico com a MATRIZ, preservando o comportamento atual.

Alternativa rejeitada: uma única seed monolítica. Embora reduza mais arquivos,
ela mistura domínios e dificulta diagnosticar falhas de FK ou substituir apenas
um conjunto de dados de demonstração.

### 4. Profile e Compose mantêm a fronteira de ambiente

Manter `test` com `classpath:db/migration,classpath:db/seed/dev` e `homo/prod`
com `classpath:db/migration`. O Compose continuará iniciando PostgreSQL e API
com o volume nomeado do projeto; o reset será uma operação explícita do
runbook, não um comportamento automático de todo `docker compose up`.

### 5. Verificação em duas camadas

Primeiro validar a instalação limpa e repetida com PostgreSQL descartável,
Flyway e Hibernate. Depois executar build/testes e inspeções de Compose. O
runbook também verificará que profile de produção não carrega seeds e que o
histórico Flyway contém somente a versão do baseline (e as repetições esperadas,
quando o local de seed estiver habilitado).

## Risks / Trade-offs

- **[Perda de dados no reset]** → exigir confirmação explícita de base
  descartável, exportação/backup prévio e bloquear `down -v` em ambientes reais.
- **[Schema consolidado diverge do estado final]** → comparar o baseline com o
  efeito de V001–V020, rodar `ddl-auto=validate`, testes de integração e
  inspeções de constraints/índices.
- **[Seeds fora de ordem]** → manter grupos em sequência numérica e testar uma
  base vazia e uma segunda inicialização idempotente.
- **[Operador tenta reparar histórico]** → documentar que `flyway repair` só
  altera metadados e não deve ser usado para aceitar o histórico antigo.
- **[Documentação existente fica desatualizada]** → revisar os READMEs de
  `db`, migrations, profiles e o guia principal junto com o runbook.

## Migration Plan

1. Exportar ou confirmar formalmente que a simulação não contém dados a
   preservar; registrar o commit/versão do ponto de corte.
2. Gerar o baseline e os quatro grupos de seeds; atualizar configurações e
   documentação sem iniciar produção.
3. Validar `docker compose config --quiet`, executar `docker compose down -v`
   somente no projeto descartável e subir novamente com build limpo.
4. Conferir logs do Flyway/Hibernate, histórico da versão, tabelas, constraints,
   registros determinísticos e endpoints básicos.
5. Se houver falha antes de dados válidos serem preservados, coletar logs e
   repetir o reset da base descartável após corrigir a change. Para qualquer
   ambiente com dados, parar e abrir uma change própria de migração/rollback.

## Open Questions

Nenhuma decisão pendente altera o escopo. O número exato da próxima migration
após o baseline e os nomes finais dos quatro arquivos de seed podem ser
ajustados na implementação sem mudar os contratos desta spec.
