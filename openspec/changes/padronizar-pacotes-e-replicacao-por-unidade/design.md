# Design

## Persistência

V002 atribui códigos às unidades legadas em ordem UUID por clínica, pois `CLINIC_UNIT` não possui data de criação. Gatilho PostgreSQL com lock transacional por clínica aloca códigos posteriores, de largura mínima três. Os códigos existentes nunca são renumerados. Pacotes legados recebem política verdadeira; novos recebem falsa por padrão. Contratos guardam snapshot sem converter registros históricos. Tabela própria persiste resultado de criação idempotente.

## Serviços

A API ignora nome/descrição livres enviados por clientes antigos. Validação e formatação canônicas ficam no serviço de pacote. Criação com destinos bloqueia a linha da clínica, valida todos os destinos e registra resultado atômico. Prévia e confirmação usam a mesma política e fingerprint inclui condições da definição. Consultas históricas não exigem nova elegibilidade.
