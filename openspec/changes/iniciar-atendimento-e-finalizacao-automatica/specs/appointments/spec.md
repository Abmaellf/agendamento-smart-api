# Spec Delta

## ADDED Requirements

### Requirement: O monitor finaliza automaticamente atendimentos iniciados

O serviço MUST considerar concluído um appointment com status `ATENDENDO`
quando `startsAt + 55 minutos <= agora` e MUST alterar seu status para
`FINALIZADO` por execução agendada, sem depender de uma ação do frontend.

#### Scenario: Atendimento finalizado no limite

- **WHEN** um appointment estiver em `ATENDENDO`, tiver `startsAt` às 07:00 e o
  monitor executar às 07:55 ou depois
- **THEN** o appointment MUST ser persistido como `FINALIZADO` e consultas
  posteriores MUST retornar esse status

#### Scenario: Atendimento ainda dentro dos 55 minutos

- **WHEN** um appointment estiver em `ATENDENDO` e o monitor executar antes de
  `startsAt + 55 minutos`
- **THEN** o appointment MUST permanecer `ATENDENDO`

#### Scenario: Estados não elegíveis são preservados

- **WHEN** a reconciliação encontrar appointments em `AGENDADO`, `FALTA`,
  `CANCELADO` ou `FINALIZADO`
- **THEN** MUST ignorar esses registros e MUST preservar seus estados

### Requirement: A finalização automática é idempotente e observável

Cada rodada MUST atualizar somente appointments que ainda estejam em
`ATENDENDO` no momento da atualização, MUST poder ser repetida sem duplicar a
transição e MUST registrar candidatos e atualizações da finalização sem dados
pessoais.

#### Scenario: Rodadas repetidas

- **WHEN** duas execuções ou duas instâncias processarem o mesmo appointment
  após o limite
- **THEN** no máximo uma atualização efetiva MUST ocorrer e o estado final
  MUST permanecer `FINALIZADO`

#### Scenario: Log operacional da conclusão

- **WHEN** uma rodada do monitor concluir sem erro
- **THEN** o log MUST conter a duração da rodada e contadores separados para
  faltas e conclusões, sem paciente, token, payload ou ID pessoal

### Requirement: O comando manual não conclui atendimento

O endpoint de status MUST continuar reservando `FINALIZADO` à reconciliação
automática e MUST manter `ATENDENDO` como o comando manual para iniciar o
atendimento.

#### Scenario: Cliente tenta concluir manualmente

- **WHEN** o cliente enviar `FINALIZADO` ao endpoint de atualização de status
- **THEN** a API MUST rejeitar o comando conforme o contrato de transições e
  MUST preservar o estado persistido
