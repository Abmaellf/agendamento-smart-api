# DTOs de serviços oferecidos

`ServiceOfferingRequest` recebe `name`, `durationMinutes`, `price` e
`capacity`. A validação declarativa exige nome não vazio, duração de 1 a 480,
preço decimal não negativo com duas casas e capacidade de 1 a 10.

`ServiceOfferingResponse` retorna o identificador e os quatro campos
normalizados. Listagens usam o `PageResponseDTO` compartilhado, com
`content`, `page`, `size`, `totalElements`, `totalPages` e `last`.
