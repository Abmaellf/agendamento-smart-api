# Design

## Context

`USERS` já possui uma clínica e uma unidade obrigatórias, e o cadastro inicial gera um `USER` atendente e um `ADMIN`. O fluxo legado `POST /user/register/{clinicId}` cria `USER`, enquanto `GET /auth/list` é restrito a `ADMIN` e retorna usuários da clínica. O schema não contém status da conta nem cota; `UserDetails.isEnabled`, o filtro de token e o refresh não consideram desativação.

## Goals / Non-Goals

**Goals:**
- Oferecer contrato administrativo coeso para o frontend e manter o contrato legado funcional sob a mesma cota.
- Garantir que criação e reativação concorrentes não ultrapassem a cota por clínica.
- Preservar contas, vínculos e histórico ao desativar.

**Non-Goals:**
- Criar identidade global ou endpoint para editar a cota; o SUPER ADMIN GLOBAL segue mockado nesta fase.
- Mover profissionais e históricos de agendamento entre unidades.
- Substituir o cadastro legado ou alterar o papel do `ADMIN`.

## Decisions

### Persistência da cota e status

Adicionar `CLINIC.max_active_users INTEGER NOT NULL DEFAULT 2` com check positivo e `USERS.active BOOLEAN NOT NULL DEFAULT TRUE` na migration V019. O default mantém contas existentes ativas e não corrige automaticamente clínicas já acima de dois; nessas clínicas, novas ativações ficam bloqueadas até a contagem cair. A entidade `Clinic` recebe o mesmo default no builder para cadastro inicial. O campo de cota não integra requests públicos.

Alternativa considerada: propriedade global em arquivo de configuração. Ela não permitiria uma cota própria por clínica nem futura edição global persistente.

### Serialização da última vaga

A operação de criar ou reativar bloqueia a linha `CLINIC` com `PESSIMISTIC_WRITE`, conta `USER` ativos e compara com a cota no mesmo commit. O serviço de registro legado usa a mesma rotina antes de gravar. Desativação também participa do bloqueio da clínica, para manter operações de status e contagem em ordem. `GET /api/users` usa a clínica do principal e retorna `activeCount` junto da cota.

Alternativa considerada: consultar o total sem bloqueio. Duas criações simultâneas poderiam ver a mesma vaga e ultrapassar o limite.

### Contrato e autorização

`GET /api/users` responde `{users, activeCount, maxActiveUsers}`. Cada usuário possui `id`, `login`, `role`, `unitId`, `unitName` e `active`, sem senha/hash. `POST /api/users` aceita `{login,password,unitId}`; `PATCH /api/users/{id}` aceita `{login,unitId,password?}`; `PATCH /api/users/{id}/status` aceita `{active}`. Apenas `ADMIN` da clínica acessa; IDs de outra clínica ou de `ADMIN` não são gerenciáveis. O clinicId nunca vem do novo request. O endpoint legado conserva formato e resposta.

Alternativa considerada: estender `/auth/list` e `/user/register/{clinicId}` com edição e status. Esses endpoints não têm contrato consistente para o CRUD e o `clinicId` legado exige verificação redundante.

### Alteração de unidade com profissional vinculado

Se `PROFESSIONAL.user_id` apontar para a conta, a mudança de unidade é recusada com `USER_UNIT_CHANGE_CONFLICT`. O backend preserva a unidade do profissional e o histórico. Atualizar ambos automaticamente teria efeitos sobre consultas e agendamentos existentes, então exige change separada.

### Corte de acesso ao desativar

`UserDetails.isEnabled` passa a devolver `active`, impedindo novo login. O filtro consulta o estado persistido a cada token e não autentica conta inativa; `AuthSessionService.refresh` e `isActive` também a recusam. Assim, token anterior à desativação não permite operação mesmo sem revogar fisicamente todas as sessões. Uma reativação pode reutilizar credenciais existentes.

## Risks / Trade-offs

- [Clínicas preexistentes acima da cota inicial] → preservar dados e bloquear apenas novas ativações até a contagem ficar abaixo do limite.
- [Consultas concorrentes fora dos serviços novos] → concentrar o controle nos dois fluxos de criação e na reativação; operações administrativas futuras deverão reutilizar o bloqueio.
- [Contas desativadas vinculadas a profissionais] → preservar profissional e histórico; desativar a conta não remove o profissional do catálogo.

## Migration Plan

Criar V019 aditiva, sem editar migrations aplicadas. Validar upgrade em PostgreSQL descartável com contas existentes, verificar defaults e checks, depois executar testes de integração Testcontainers. Nenhuma migration será aplicada em dados compartilhados durante esta tarefa. O rollback operacional, se necessário, é reverter a aplicação enquanto preserva as colunas; rollback físico do schema exige plano de dados separado.
