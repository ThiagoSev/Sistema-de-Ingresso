-- Índices necessários para normalizar e manter únicos e-mail e CPF
-- em bancos criados antes da implementação do cadastro.
BEGIN;

CREATE UNIQUE INDEX uq_usuario_email_normalizado ON usuario (LOWER(email));
CREATE UNIQUE INDEX uq_usuario_cpf_normalizado
    ON usuario (regexp_replace(cpf, '[^0-9]', '', 'g'))
    WHERE cpf IS NOT NULL AND BTRIM(cpf) <> '';

COMMIT;
