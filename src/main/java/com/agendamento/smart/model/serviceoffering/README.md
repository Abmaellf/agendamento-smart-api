# Modelo de serviço oferecido

`ServiceOffering` representa a tabela `SERVICE_OFFERING` e pertence a uma
clínica. Seus campos operacionais são nome, duração em minutos, preço padrão e
capacidade.

As relações com profissionais, `APPOINTMENT`, `SERVICE_PACKAGE` e
`PACKAGE_CONTRACT` são restritivas. A exclusão administrativa só é permitida
quando nenhuma dessas relações existe; edição de serviço não propaga duração
ou preço para snapshots de agendamentos.
