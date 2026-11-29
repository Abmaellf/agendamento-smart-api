# Proposal

## Why

Hoje os serviços oferecidos são usados como catálogo por agendamentos,
profissionais e pacotes, mas não possuem uma API administrativa própria. A
API já consulta `SERVICE_OFFERING` e permite apenas um ajuste parcial de
duração e preço; com isso, o administrador não consegue cadastrar, consultar,
editar ou remover com segurança os serviços da clínica.

Esta change cria a gestão administrativa do catálogo, mantendo as relações já
existentes e os valores históricos dos agendamentos.

## What Changes

- Criar a capability de gestão de Serviços oferecidos, respaldada pela tabela
  `SERVICE_OFFERING`, com os campos de domínio `name`, `durationMinutes`,
  `price` e `capacity`, sempre no escopo da clínica autenticada.
- Expor operações de CRUD para listar/filtrar, detalhar, criar, editar e
  excluir serviços. Criação, edição e exclusão serão permitidas somente ao
  papel `ADMIN`; o catálogo de leitura já usado por agenda e pacotes
  continuará disponível aos papéis que precisam selecionar um serviço.
- Validar nome único por clínica, duração entre 1 e 480 minutos, preço não
  negativo com duas casas decimais e capacidade dentro do limite de domínio.
- Impedir exclusão física quando o serviço já estiver referenciado por
  profissionais, agendamentos, pacotes ou contratos relacionados, retornando
  erro de conflito sem remover nem desassociar dados. A change não cria uma
  exclusão em cascata nem altera o histórico dos agendamentos.
- Cobrir o contrato administrativo na API, autorização, isolamento de clínica,
  validação, integridade referencial e a documentação dos módulos envolvidos.

### Fora de escopo

- Criar status ativo/inativo ou arquivamento lógico para `SERVICE_OFFERING`;
  a tabela atual não possui esse campo e a necessidade de desativação será
  tratada em change própria se for aprovada.
- Alterar profissionais, pacotes, agendamentos ou contratos já existentes,
  além de preservar suas relações com o serviço.
- Alterar duração e preço já gravados em agendamentos históricos.
- Transformar o catálogo em registros por unidade; o modelo atual é vinculado
  à clínica.

## Capabilities

### New Capabilities

- `service-offering-management`: gestão administrativa do CRUD de serviços
  oferecidos, incluindo contrato de dados, autorização, integridade das
  relações e experiência de listagem.

### Modified Capabilities

- `clinic-catalog`: o catálogo operacional permanece compatível e o endpoint
  legado de atualização delega às mesmas regras de domínio da gestão
  administrativa.

## Impact

- API: novos DTOs, controller, serviço de domínio, consultas, migration e
  testes para o CRUD administrativo de `SERVICE_OFFERING`.
- Dados e permissões: nenhuma exclusão em cascata; a clínica deve ser obtida
  da sessão e toda mutation deve exigir `ADMIN`. A verificação server-side é a
  autoridade para tenant, relações, unicidade e integridade.
- Compatibilidade: `GET /api/services` e `PUT /api/services/{id}` devem
  continuar compatíveis com agenda, pacotes e profissionais.
- Verificações: testes de API para CRUD, isolamento, papel, validações e
  exclusão referenciada, além de build/testes da API e validação OpenSpec.
