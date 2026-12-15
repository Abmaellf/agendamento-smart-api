-- Seed exclusivo para desenvolvimento e demonstração.
INSERT INTO SERVICE_OFFERING (
    id, clinic_id, name, duration_minutes, price, capacity
)
VALUES
    (
        '40000000-0000-4000-8000-000000000001'::uuid,
        '550e8400-e29b-41d4-a716-446655440000'::uuid,
        'Pilates', 60, 150.00, 10
    ),
    (
        '40000000-0000-4000-8000-000000000002'::uuid,
        '550e8400-e29b-41d4-a716-446655440000'::uuid,
        'Atendimento individual', 60, 150.00, 1
    ),
    (
        '40000000-0000-4000-8000-000000000003'::uuid,
        '550e8400-e29b-41d4-a716-446655440000'::uuid,
        'Turma de reabilitação', 60, 150.00, 3
    ),
    (
        '40000000-0000-4000-8000-000000000004'::uuid,
        '550e8400-e29b-41d4-a716-446655440000'::uuid,
        'Avaliação fisioterapêutica', 60, 100.00, 1
    )
ON CONFLICT DO NOTHING;

INSERT INTO PROFESSIONAL (
    id, clinic_id, name, available_week_days, unit_id, user_id, type
)
VALUES
    (
        '30000000-0000-4000-8000-000000000001'::uuid,
        '550e8400-e29b-41d4-a716-446655440000'::uuid,
        'Carla Profissional', '1,2,3,4,5,6,7',
        '60000000-0000-4000-8000-000000000002'::uuid, NULL, NULL
    ),
    (
        '30000000-0000-4000-8000-000000000002'::uuid,
        '550e8400-e29b-41d4-a716-446655440000'::uuid,
        'Diego Profissional', '1,2,3,4,5',
        '60000000-0000-4000-8000-000000000001'::uuid, NULL, NULL
    )
ON CONFLICT DO NOTHING;

INSERT INTO PROFESSIONAL_SERVICE (professional_id, service_id)
VALUES
    ('30000000-0000-4000-8000-000000000001'::uuid,
     '40000000-0000-4000-8000-000000000001'::uuid),
    ('30000000-0000-4000-8000-000000000001'::uuid,
     '40000000-0000-4000-8000-000000000002'::uuid),
    ('30000000-0000-4000-8000-000000000001'::uuid,
     '40000000-0000-4000-8000-000000000003'::uuid),
    ('30000000-0000-4000-8000-000000000002'::uuid,
     '40000000-0000-4000-8000-000000000001'::uuid),
    ('30000000-0000-4000-8000-000000000002'::uuid,
     '40000000-0000-4000-8000-000000000003'::uuid)
ON CONFLICT DO NOTHING;
