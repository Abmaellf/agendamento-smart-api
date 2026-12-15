# Cobertura do baseline do banco

Este registro compara o estado efetivo das migrations V001–V020 com o novo
baseline `V001__create_current_schema.sql`. A consolidação é válida para uma
base nova da simulação não oficial; não é um plano de conversão de dados.

| Estado anterior | Estado consolidado | Verificação esperada |
| --- | --- | --- |
| V001–V004 | `CLINIC`, `CLINIC_UNIT`, `USERS`, `PATIENT` com tenant e chaves | tabelas, FKs e unicidades criadas diretamente |
| V005–V007 | `SERVICE_OFFERING`, `PROFESSIONAL`, `PROFESSIONAL_SERVICE` | checks de duração/preço/capacidade e vínculos presentes |
| V008–V009 | `APPOINTMENT` com nomes finais | não existe tabela intermediária `SCHEDULING` |
| V010–V011 | status/tipo, MATRIZ, vínculos de unidade, `PATIENT_UNIT` | constraints, índice de MATRIZ e trigger de mesma clínica |
| V012–V013 | `SERVICE_PACKAGE`, calendários, `PACKAGE_CONTRACT` e vínculo em appointment | FKs e índices de pacotes presentes |
| V014–V017 | status `FALTA`, índices de agenda, paciente ativo e capacidade 1..10 | checks e índices finais presentes |
| V015 | `AUTH_SESSION`, `AUTH_REFRESH_TOKEN` | cascata de sessão/token e índices presentes |
| V018 | referências de importação de paciente/appointment | unicidades por clínica/origem e FKs compostas |
| V019–V020 | limite de usuários, conta ativa e `SUPER_ADMIN_GLOBAL` | checks de papel/tenant e índices de usuários presentes |

O ponto de corte preserva os nomes físicos finais usados pela aplicação e não
reproduz backfills históricos. A validação definitiva é feita em PostgreSQL
vazio por Flyway, Hibernate/JPA e testes de integração.
