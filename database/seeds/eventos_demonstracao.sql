-- Dados fictícios para demonstração; não executar em produção.
-- Em caso de conflito, interrompe sem alterar registros existentes.
BEGIN;

DO $$
DECLARE
    organizador_id BIGINT;
    endereco_id BIGINT;
    evento_id BIGINT;
    evento_demo RECORD;
BEGIN
    PERFORM pg_advisory_xact_lock(73510482);
    IF EXISTS (SELECT 1 FROM empresa WHERE cnpj = '00.000.000/0000-00')
       OR EXISTS (
           SELECT 1 FROM evento WHERE nome IN (
               'Festival Som & Cidade',
               'Noite de Cinema ao Ar Livre',
               'Feira Criativa & Arte',
               'Festival Sabores do Brasil'
           )
       ) THEN
        RAISE EXCEPTION 'Já existem registros com o CNPJ ou nomes dos eventos de demonstração; nenhuma alteração foi feita.';
    END IF;

    INSERT INTO empresa (cnpj, razao_social)
    VALUES ('00.000.000/0000-00', 'Organizadora fictícia - demonstração')
    RETURNING id INTO organizador_id;

    FOR evento_demo IN
        SELECT * FROM (VALUES
            ('Festival Som & Cidade',
             'Prepare-se para uma experiência cheia de música e energia! O Festival Som & Cidade reúne artistas de diferentes estilos em uma programação especial, com apresentações ao vivo, espaço gastronômico e atividades para aproveitar com os amigos. Local: Parque de Eventos.',
             'Campinas', '2027-04-18 16:00:00-03'::timestamptz, '2027-04-18 23:00:00-03'::timestamptz, 60.00::numeric, 500),
            ('Noite de Cinema ao Ar Livre',
             'Assista a um filme ao ar livre e aproveite uma noite diferente, com área de convivência, opções de alimentação e uma sessão em tela gigante. Local: Praça Central.',
             'Paulínia', '2027-04-25 19:00:00-03'::timestamptz, '2027-04-25 22:00:00-03'::timestamptz, 25.00::numeric, 250),
            ('Feira Criativa & Arte',
             'Conheça artistas independentes, produtos autorais e projetos criativos da região. Explore ilustrações, decoração, moda independente e trabalhos locais. Local: Espaço Cultural.',
             'Hortolândia', '2027-05-09 10:00:00-03'::timestamptz, '2027-05-09 18:00:00-03'::timestamptz, 15.00::numeric, 300),
            ('Festival Sabores do Brasil',
             'Descubra a diversidade da culinária brasileira com pratos típicos de diferentes regiões, sobremesas, bebidas não alcoólicas e apresentações culturais. Local: Centro de Convivência.',
             'Campinas', '2027-05-22 11:00:00-03'::timestamptz, '2027-05-22 20:00:00-03'::timestamptz, 35.00::numeric, 400)
        ) AS dados(nome, descricao, cidade, inicio, fim, preco, capacidade)
    LOOP
        INSERT INTO endereco (pais, estado, cidade)
        VALUES ('Brasil', 'SP', evento_demo.cidade)
        RETURNING id INTO endereco_id;

        INSERT INTO evento (id_endereco, id_empresa, nome, descricao, data_hora_inicio, data_hora_fim, status)
        VALUES (endereco_id, organizador_id, evento_demo.nome, evento_demo.descricao,
                evento_demo.inicio, evento_demo.fim, 2)
        RETURNING id INTO evento_id;

        INSERT INTO tipo_ingresso (id_evento, descricao, preco, quantidade_total)
        VALUES (evento_id, 'Ingresso de demonstração', evento_demo.preco, evento_demo.capacidade);
    END LOOP;
END
$$;

COMMIT;
