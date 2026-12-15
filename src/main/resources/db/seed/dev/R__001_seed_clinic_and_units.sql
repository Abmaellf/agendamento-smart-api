-- Seed exclusivo para desenvolvimento e demonstração.
INSERT INTO CLINIC (
    id, code, name, created_at, status, max_active_users
)
VALUES (
    '550e8400-e29b-41d4-a716-446655440000'::uuid,
    1000001,
    'Clínica Central',
    CURRENT_TIMESTAMP(6),
    'ATIVO',
    2
)
ON CONFLICT DO NOTHING;

INSERT INTO CLINIC_UNIT (
    id, clinic_id, tenant_id, name, time_zone, status, type
)
VALUES
    (
        '60000000-0000-4000-8000-000000000001'::uuid,
        '550e8400-e29b-41d4-a716-446655440000'::uuid,
        '70000000-0000-4000-8000-000000000001'::uuid,
        'Unidade Centro',
        'America/Cuiaba',
        'ATIVO',
        'MATRIZ'
    ),
    (
        '60000000-0000-4000-8000-000000000002'::uuid,
        '550e8400-e29b-41d4-a716-446655440000'::uuid,
        '70000000-0000-4000-8000-000000000001'::uuid,
        'Unidade Parque do Lago',
        'America/Cuiaba',
        'ATIVO',
        'FILIAL'
    )
ON CONFLICT DO NOTHING;
