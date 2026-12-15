# Tasks

## 1. Seed de pacotes

- [x] 1.1 Criar `R__005_seed_service_packages.sql` com dois pacotes determinísticos, um por unidade, referenciando a clínica, o serviço Pilates e o administrador existentes; verificar as FKs, preço, sessões e situação.
- [x] 1.2 Inserir os dias `MONDAY` e `FRIDAY` em `SERVICE_PACKAGE_WEEK_DAY` com proteção contra duplicidade; verificar que a frequência derivada é 2 e que a execução repetida não duplica registros.

## 2. Verificação do bootstrap

- [x] 2.1 Executar `./mvnw clean verify` e verificar que o código continua compilando e os testes passam.
- [x] 2.2 Validar em PostgreSQL de desenvolvimento/teste a quantidade, unidades, serviço, preço, sessões, situação e dias dos pacotes; verificar que os profiles `homo` e `prod` não carregam a localização de seed.

## Workflow follow-up

- Validar e arquivar a change após a revisão dos artefatos e dos resultados observados.
