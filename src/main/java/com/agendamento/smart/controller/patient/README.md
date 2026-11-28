# Controller de pacientes

## Objetivo do módulo

Expor cadastro, listagem paginada, detalhe e manutenção administrativa de
pacientes.

## Responsabilidades principais

- Adaptar filtros, `Pageable` e DTOs de paciente para chamadas ao `PatientService`.
- Entregar `PatientResponseDTO` e `PageResponseDTO`.
- Restringir edição e situação ao papel `ADMIN`.

## Funcionalidades existentes

- `GET /patient/list`: exige autenticação, aceita `name`, `unitId` e `status` e lista pacientes paginados do escopo autorizado; `USER` recebe somente os vínculos da unidade associada.
- `GET /patient/{id}`: consulta detalhe dentro do tenant e da unidade autorizada.
- `POST /patient/save`: cria paciente.
- `PATCH /patient/{id}`: edita nome e unidades como `ADMIN`.
- `PATCH /patient/{id}/status`: ativa ou inativa como `ADMIN`, sem exclusão física.

## Dependências internas e externas

- Internas: `PatientService`, DTOs de paciente e paginação.
- Externas: Spring MVC, Spring Data e Spring Method Security.

## Módulos relacionados

`service`, `mapper`, `model/patient`, `model/clinic`, `repository` e `infra/security`.

## Pontos de entrada

- `PatientController.findAllPatient(Pageable)`.
- `PatientController.findById(UUID)`.
- `PatientController.savePatient(PatientRequestDTO)`.
- `PatientController.update(UUID, PatientUpdateDTO)`.
- `PatientController.updateStatus(UUID, PatientStatusRequestDTO)`.

## Fluxos de entrada

- Lista: parâmetros de página/filtro -> resolução de escopo -> repository -> mapper -> wrapper de página.
- Cadastro: corpo JSON -> validação -> service -> resolução da clínica -> persistência -> DTO.
- Manutenção: ID/payload -> validação de tenant/permissão -> persistência -> DTO.

## Arquivos críticos

- `PatientController.java`.
- `../../service/PatientService.java`.

## Regras confirmadas para evolução do módulo

- `ADMIN` e `BASIC` podem cadastrar pacientes do próprio tenant; leitura e manutenção também devem ser isoladas pelo tenant da sessão.
- Nome, CPF e telefone são obrigatórios; CPF é único dentro do mesmo tenant.
- Pacientes são compartilhados entre as futuras unidades do tenant e, portanto, não pertencem a uma unidade específica.
- O request não deve receber `clinicId` como autoridade. O tenant é derivado da sessão.
- Prontuário, diagnóstico, evolução e documentos médicos estão fora do MVP.
- Edição e inativação são operações administrativas, sem exclusão física.

## Observações técnicas e débitos identificados

- A listagem é protegida e filtra clínica, unidade, nome e situação a partir do principal autenticado; parâmetros de paginação não ampliam o escopo.
- `status` aceita apenas `ATIVO` e `INATIVO`; a situação é persistida em `Patient.active`.
- `USER`/`BASIC` não pode ampliar o filtro de unidade; detalhe também respeita a unidade associada.
- Não existe exclusão física; inativação preserva o registro e seus vínculos.
- `PatientRequestDTO` não possui constraints; `@Valid` não rejeita nome/clínica nulos antes do service/banco.
- A injeção é por campo, diferente dos controllers mais novos.
- As rotas usam verbos (`list`, `save`) e não têm o prefixo `/api` usado em agendamentos.
