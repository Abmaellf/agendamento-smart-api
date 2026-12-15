-- Seed exclusivo para desenvolvimento e demonstração.
-- Pacotes determinísticos para as duas unidades da clínica seed.

INSERT INTO SERVICE_PACKAGE (
    id, clinic_id, tenant_id, unit_id, service_id, created_by,
    name, description, total_sessions, total_price, active
)
VALUES
    (
        '80000000-0000-4000-8000-000000000001'::uuid,
        '550e8400-e29b-41d4-a716-446655440000'::uuid,
        '70000000-0000-4000-8000-000000000001'::uuid,
        '60000000-0000-4000-8000-000000000001'::uuid,
        '40000000-0000-4000-8000-000000000001'::uuid,
        '10000000-0000-4000-8000-000000000001'::uuid,
        'Pilates Segunda e Sexta - Unidade Centro',
        'Pacote demonstrativo de Pilates para a Unidade Centro.',
        2,
        200.00,
        TRUE
    ),
    (
        '80000000-0000-4000-8000-000000000002'::uuid,
        '550e8400-e29b-41d4-a716-446655440000'::uuid,
        '70000000-0000-4000-8000-000000000001'::uuid,
        '60000000-0000-4000-8000-000000000002'::uuid,
        '40000000-0000-4000-8000-000000000001'::uuid,
        '10000000-0000-4000-8000-000000000001'::uuid,
        'Pilates Segunda e Sexta - Unidade Parque do Lago',
        'Pacote demonstrativo de Pilates para a Unidade Parque do Lago.',
        2,
        200.00,
        TRUE
    )
ON CONFLICT DO NOTHING;

INSERT INTO SERVICE_PACKAGE_WEEK_DAY (service_package_id, week_day)
VALUES
    ('80000000-0000-4000-8000-000000000001'::uuid, 'MONDAY'),
    ('80000000-0000-4000-8000-000000000001'::uuid, 'FRIDAY'),
    ('80000000-0000-4000-8000-000000000002'::uuid, 'MONDAY'),
    ('80000000-0000-4000-8000-000000000002'::uuid, 'FRIDAY')
ON CONFLICT DO NOTHING;
