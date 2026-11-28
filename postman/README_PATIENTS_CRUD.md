# Pacientes pelo Postman

Importe `patients-crud.postman_collection.json` no Postman. A coleção cobre a
listagem filtrável, detalhe, edição administrativa e ativação/inativação de
pacientes.

Configure `baseUrl`, `token`, `patientId` e `unitId` com valores da clínica
autenticada. O token é opcional quando o Postman já possuir o cookie `jwt` do
login.

| Variável | Uso |
| --- | --- |
| `baseUrl` | URL da API, por exemplo `http://localhost:8080` |
| `token` | JWT Bearer de um usuário autenticado |
| `patientId` | Paciente da clínica autorizada |
| `unitId` | Unidade da clínica autorizada |

`ADMIN` pode filtrar qualquer unidade própria e executar edição/situação.
`USER`/`BASIC` só consulta pacientes da unidade associada. A situação usa
`ATIVO` ou `INATIVO`; não existe operação de exclusão física.
