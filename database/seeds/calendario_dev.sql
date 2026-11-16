-----------------------------------------------------------------------------------------------
-- DADOS FICTÍCIOS PARA TESTAR A TELA DE CALENDÁRIO (/calendario)
-- Requer o esquema do banco.sql já criado. Somente para desenvolvimento.
--
-- Cria dois usuários:
--   calendario.dev@exemplo.com  -> tem ingressos; use o ID dele no atributo de sessão "usuarioId"
--   outro.dev@exemplo.com       -> tem um ingresso num evento; NÃO deve aparecer no calendário do primeiro
--
-- As datas são relativas a hoje (fuso America/Sao_Paulo), então o seed não "envelhece".
-- Também cria casos que NÃO devem aparecer: evento já encerrado e evento cancelado.
-- Pode ser executado de novo: se o usuário de teste já existir, nada é feito.
-- Ao final, o ID do usuário de teste é exibido (RAISE NOTICE) e uma consulta mostra os
-- eventos que o calendário desse usuário vai exibir (devem ser 8 linhas / 7 eventos).
--
-- No pgAdmin: abra o Query Tool no banco certo, cole TODO este arquivo e execute com F5
-- (sem nenhum texto selecionado, senão só a seleção é executada).
-----------------------------------------------------------------------------------------------

BEGIN;

-- Cria tipo de ingresso, pedido PAGO, reserva CONCLUIDA, item, pagamento APROVADO e os
-- ingressos emitidos. Retorna o ID do tipo de ingresso.
CREATE FUNCTION pg_temp.seed_comprar(p_usuario BIGINT, p_evento BIGINT, p_tipo VARCHAR,
                                     p_preco NUMERIC, p_qtd INT) RETURNS BIGINT AS $$
DECLARE
    v_tipo BIGINT;
    v_pedido BIGINT;
    v_reserva BIGINT;
    v_item BIGINT;
    v_compra TIMESTAMPTZ := CURRENT_TIMESTAMP - INTERVAL '1 day';
BEGIN
    INSERT INTO tipo_ingresso (id_evento, descricao, preco, quantidade_total)
    VALUES (p_evento, p_tipo, p_preco, 500)
    RETURNING id INTO v_tipo;

    INSERT INTO pedido (id_usuario, data_hora, data_hora_expiracao, valor_total, status)
    VALUES (p_usuario, v_compra, v_compra + INTERVAL '15 minutes', p_preco * p_qtd, 2)
    RETURNING id INTO v_pedido;

    INSERT INTO reserva (id_usuario, id_tipo_ingresso, quantidade,
                         data_hora_criacao, data_hora_expiracao, status)
    VALUES (p_usuario, v_tipo, p_qtd, v_compra, v_compra + INTERVAL '15 minutes', 2)
    RETURNING id INTO v_reserva;

    INSERT INTO item_pedido (id_pedido, id_usuario, id_reserva, id_tipo_ingresso, quantidade, preco_unitario)
    VALUES (v_pedido, p_usuario, v_reserva, v_tipo, p_qtd, p_preco)
    RETURNING id INTO v_item;

    INSERT INTO pagamento (id_pedido, forma_pagamento, valor, data_hora, status)
    VALUES (v_pedido, 1, p_preco * p_qtd, v_compra, 2);

    INSERT INTO ingresso (id_dono, id_tipo_ingresso, id_pedido, id_item_pedido, numero_item, codigo, data_emissao)
    SELECT p_usuario, v_tipo, v_pedido, v_item, n, 'SEED-CAL-' || v_item || '-' || n, v_compra
      FROM generate_series(1, p_qtd) AS n;

    RETURN v_tipo;
END;
$$ LANGUAGE plpgsql;

DO $$
DECLARE
    -- Meia-noite de hoje no horário de São Paulo, como "hora local" sem fuso.
    v_hoje TIMESTAMP := date_trunc('day', CURRENT_TIMESTAMP AT TIME ZONE 'America/Sao_Paulo');
    v_usuario BIGINT;
    v_outro BIGINT;
    v_empresa BIGINT;
    v_end BIGINT;
    v_evento BIGINT;
BEGIN
    IF EXISTS (SELECT 1 FROM usuario WHERE email = 'calendario.dev@exemplo.com') THEN
        RAISE NOTICE 'Seed do calendário já aplicado; nada a fazer.';
        RETURN;
    END IF;

    INSERT INTO usuario (email, nome_completo, senha_hash, data_nascimento)
    VALUES ('calendario.dev@exemplo.com', 'Pessoa de Teste', 'hash-de-desenvolvimento-nao-usar', DATE '1995-05-20')
    RETURNING id INTO v_usuario;

    INSERT INTO usuario (email, nome_completo, senha_hash, data_nascimento)
    VALUES ('outro.dev@exemplo.com', 'Outra Pessoa de Teste', 'hash-de-desenvolvimento-nao-usar', DATE '1990-01-10')
    RETURNING id INTO v_outro;

    INSERT INTO endereco (pais, estado, cidade, bairro, rua, numero)
    VALUES ('Brasil', 'SP', 'São Paulo', 'Sede', 'Rua da Empresa', '100')
    RETURNING id INTO v_end;
    INSERT INTO empresa (cnpj, razao_social, id_endereco)
    VALUES ('00.000.000/0001-00', 'Produtora Fictícia LTDA', v_end)
    RETURNING id INTO v_empresa;

    -- 1) Hoje à noite (aparece destacado como "Hoje")
    INSERT INTO endereco (pais, estado, cidade, bairro, rua, numero)
    VALUES ('Brasil', 'SP', 'São Paulo', 'Consolação', 'Rua Augusta', '1200') RETURNING id INTO v_end;
    INSERT INTO evento (id_endereco, id_empresa, nome, idade_minima, data_hora_inicio, data_hora_fim, status)
    VALUES (v_end, v_empresa, 'Sarau Literário', 0,
            (v_hoje + INTERVAL '23 hours') AT TIME ZONE 'America/Sao_Paulo',
            (v_hoje + INTERVAL '23 hours 59 minutes') AT TIME ZONE 'America/Sao_Paulo', 2)
    RETURNING id INTO v_evento;
    PERFORM pg_temp.seed_comprar(v_usuario, v_evento, 'Entrada', 30.00, 1);

    -- 2) Daqui a 3 dias, dois ingressos do mesmo tipo
    INSERT INTO endereco (pais, estado, cidade, bairro, rua, numero)
    VALUES ('Brasil', 'SP', 'São Paulo', 'Pinheiros', 'Rua dos Pinheiros', '1200') RETURNING id INTO v_end;
    INSERT INTO evento (id_endereco, id_empresa, nome, idade_minima, data_hora_inicio, data_hora_fim, status)
    VALUES (v_end, v_empresa, 'Noite de Jazz no Casarão', 18,
            (v_hoje + INTERVAL '3 days 20 hours') AT TIME ZONE 'America/Sao_Paulo',
            (v_hoje + INTERVAL '3 days 23 hours') AT TIME ZONE 'America/Sao_Paulo', 2)
    RETURNING id INTO v_evento;
    PERFORM pg_temp.seed_comprar(v_usuario, v_evento, 'Pista', 80.00, 2);
    -- O outro usuário também comprou: não pode aparecer para o primeiro.
    PERFORM pg_temp.seed_comprar(v_outro, v_evento, 'Camarote', 200.00, 1);

    -- 3) Três eventos no mesmo dia (daqui a 6 dias): testa o "+1" da célula
    INSERT INTO evento (id_empresa, nome, idade_minima, data_hora_inicio, data_hora_fim, status)
    VALUES (v_empresa, 'Feira Gastronômica', 0,
            (v_hoje + INTERVAL '6 days 12 hours') AT TIME ZONE 'America/Sao_Paulo',
            (v_hoje + INTERVAL '6 days 18 hours') AT TIME ZONE 'America/Sao_Paulo', 2)
    RETURNING id INTO v_evento;   -- sem endereço: o card não mostra local
    PERFORM pg_temp.seed_comprar(v_usuario, v_evento, 'Entrada', 20.00, 3);

    INSERT INTO evento (id_empresa, nome, idade_minima, data_hora_inicio, data_hora_fim, status)
    VALUES (v_empresa, 'Cinema ao Ar Livre', 0,
            (v_hoje + INTERVAL '6 days 19 hours') AT TIME ZONE 'America/Sao_Paulo',
            (v_hoje + INTERVAL '6 days 22 hours') AT TIME ZONE 'America/Sao_Paulo', 2)
    RETURNING id INTO v_evento;
    PERFORM pg_temp.seed_comprar(v_usuario, v_evento, 'Pista', 25.00, 2);

    INSERT INTO evento (id_empresa, nome, idade_minima, data_hora_inicio, status)  -- sem data de fim
    VALUES (v_empresa, 'Stand-up Comedy Night', 16,
            (v_hoje + INTERVAL '6 days 21 hours') AT TIME ZONE 'America/Sao_Paulo', 2)
    RETURNING id INTO v_evento;
    PERFORM pg_temp.seed_comprar(v_usuario, v_evento, 'Plateia', 60.00, 1);

    -- 4) Festival de três dias, com dois tipos de ingresso para o mesmo evento
    INSERT INTO evento (id_endereco, id_empresa, nome, idade_minima, data_hora_inicio, data_hora_fim, status)
    VALUES (v_end, v_empresa, 'Festival Aurora', 16,
            (v_hoje + INTERVAL '12 days 14 hours') AT TIME ZONE 'America/Sao_Paulo',
            (v_hoje + INTERVAL '14 days 2 hours') AT TIME ZONE 'America/Sao_Paulo', 2)
    RETURNING id INTO v_evento;
    PERFORM pg_temp.seed_comprar(v_usuario, v_evento, 'Passaporte 3 dias', 450.00, 1);
    PERFORM pg_temp.seed_comprar(v_usuario, v_evento, 'Camping', 120.00, 1);

    -- 5) Mais adiante, em outro mês (testa a navegação)
    INSERT INTO evento (id_empresa, nome, idade_minima, data_hora_inicio, status)
    VALUES (v_empresa, 'Corrida de Rua 10K', 0,
            (v_hoje + INTERVAL '45 days 7 hours') AT TIME ZONE 'America/Sao_Paulo', 2)
    RETURNING id INTO v_evento;
    PERFORM pg_temp.seed_comprar(v_usuario, v_evento, 'Kit corrida', 110.00, 1);

    -- Casos que NÃO devem aparecer ---------------------------------------------------------
    -- Já encerrado (5 dias atrás), mesmo com status PUBLICADO
    INSERT INTO evento (id_empresa, nome, idade_minima, data_hora_inicio, data_hora_fim, status)
    VALUES (v_empresa, 'Evento Passado (não deve aparecer)', 0,
            (v_hoje - INTERVAL '5 days' + INTERVAL '20 hours') AT TIME ZONE 'America/Sao_Paulo',
            (v_hoje - INTERVAL '5 days' + INTERVAL '23 hours') AT TIME ZONE 'America/Sao_Paulo', 2)
    RETURNING id INTO v_evento;
    PERFORM pg_temp.seed_comprar(v_usuario, v_evento, 'Pista', 50.00, 1);

    -- Cancelado (status 3), no futuro
    INSERT INTO evento (id_empresa, nome, idade_minima, data_hora_inicio, data_hora_fim, status)
    VALUES (v_empresa, 'Evento Cancelado (não deve aparecer)', 0,
            (v_hoje + INTERVAL '8 days 20 hours') AT TIME ZONE 'America/Sao_Paulo',
            (v_hoje + INTERVAL '8 days 23 hours') AT TIME ZONE 'America/Sao_Paulo', 3)
    RETURNING id INTO v_evento;
    PERFORM pg_temp.seed_comprar(v_usuario, v_evento, 'Pista', 50.00, 1);

    RAISE NOTICE 'Seed aplicado. ID do usuário de teste (calendario.dev@exemplo.com): %', v_usuario;
END;
$$;

COMMIT;

-- Conferência: o que o calendário do usuário de teste vai mostrar (mesmas regras da consulta
-- do CalendarioDAO: ingresso do usuário, pedido PAGO, evento PUBLICADO e ainda não encerrado).
SELECT e.nome AS evento,
       e.data_hora_inicio AT TIME ZONE 'America/Sao_Paulo' AS inicio_sao_paulo,
       t.descricao AS tipo_ingresso,
       COUNT(i.id) AS quantidade,
       (SELECT id FROM usuario WHERE email = 'calendario.dev@exemplo.com') AS id_usuario_teste
  FROM ingresso i
  JOIN pedido p ON p.id = i.id_pedido
  JOIN tipo_ingresso t ON t.id = i.id_tipo_ingresso
  JOIN evento e ON e.id = t.id_evento
 WHERE i.id_dono = (SELECT id FROM usuario WHERE email = 'calendario.dev@exemplo.com')
   AND p.status = 2
   AND e.status = 2
   AND COALESCE(e.data_hora_fim, e.data_hora_inicio) >= CURRENT_TIMESTAMP
 GROUP BY e.id, t.id
 ORDER BY e.data_hora_inicio, e.id, t.id;
