# Modelo de pacotes de serviço

`ServicePackageDefinition` representa a definição administrativa de um pacote pertencente a uma única clínica e uma única unidade. Ele guarda serviço, nome, descrição, quantidade total de sessões, preço decimal, situação e os dias de semana selecionados.

`PackageWeekDay` é o conjunto de dias permitido pela definição. A frequência semanal não é configurada separadamente: é derivada da quantidade de dias distintos. A coleção persiste em `SERVICE_PACKAGE_WEEK_DAY`, cuja chave primária impede repetição.

Nesta SPEC não há profissional, paciente, contrato nem agendamento associado ao pacote. Esses vínculos pertencem à SPEC 02.

## Identificação e política

`ClinicUnit.code` é texto sequencial por clínica, com largura mínima de três
dígitos (`001`, `002`, ...; `1000` após `999`). A migration preenche unidades
existentes por UUID porque a tabela não guarda data de criação; o trigger
PostgreSQL aloca novos códigos com lock transacional por clínica e restrição
de unicidade. Um código já atribuído não é renumerado.

Novas definições aceitam de um a cinco dias úteis, sem repetição, e exigem
`totalSessions >= weekDays.size()`. O servidor gera `name` e `description` com
a composição `<sessões>-<serviço em maiúsculas>-<frequência>-<dias>-<código>`;
Nome e descrição recebidos do cliente são ignorados. `allowWeekDayEdit` inicia
`false`; a migration define `true` nos pacotes anteriores. A edição mantém a
unidade original, e pacotes contratados são imutáveis.

Na criação, `replicateToUnitIds` seleciona destinos distintos da origem na
mesma clínica. A API grava a origem, cópias independentes e resultado da chave
`Idempotency-Key` numa transação. Cada cópia usa o código da unidade de
destino; edições futuras não sincronizam cópias.
