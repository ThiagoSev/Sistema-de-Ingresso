package br.com.ingressos.integration;

import br.com.ingressos.dao.Sql;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestInstance;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;
import java.util.UUID;

/** Usa apenas TEST_DB_*, nunca o .env. Cada classe recebe seu próprio schema descartável. */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
public abstract class BancoIntegracao {
    private final String schema = "teste_compra_" + UUID.randomUUID().toString().replace("-", "");

    private Connection conectar(boolean selecionarSchema) throws SQLException {
        Properties properties = new Properties();
        properties.setProperty("user", System.getenv().getOrDefault("TEST_DB_USER", "schema_check"));
        properties.setProperty("password", System.getenv().getOrDefault("TEST_DB_PASSWORD", ""));
        if (selecionarSchema) properties.setProperty("currentSchema", schema);
        return DriverManager.getConnection(System.getenv("TEST_DB_URL"), properties);
    }

    protected Connection abrir() throws SQLException { return conectar(true); }

    @BeforeAll
    void criarSchema() throws Exception {
        try (var connection = conectar(false); var statement = connection.createStatement()) {
            statement.execute("CREATE SCHEMA " + schema);
        }
        try (var connection = abrir(); var statement = connection.createStatement()) {
            statement.execute(Files.readString(Path.of("banco.sql")));
        }
    }

    @AfterAll
    void removerSchema() throws Exception {
        if (!schema.matches("teste_compra_[a-f0-9]{32}")) throw new IllegalStateException("Schema de teste inválido.");
        try (var connection = conectar(false); var statement = connection.createStatement()) {
            statement.execute("DROP SCHEMA IF EXISTS " + schema + " CASCADE");
        }
    }

    @BeforeEach
    void prepararDados() throws Exception {
        try (var connection = abrir(); var statement = connection.createStatement()) {
            statement.execute("""
                    TRUNCATE usuario, endereco, empresa, evento, tipo_ingresso, pedido, reserva,
                        item_pedido, pagamento, notificacao_pagamento, ingresso, operacao_idempotente
                    RESTART IDENTITY CASCADE;
                    INSERT INTO usuario(email,nome_completo,senha_hash)
                        VALUES ('a@example.test','A','hash'),('b@example.test','B','hash');
                    INSERT INTO empresa(cnpj,razao_social) VALUES ('00000000000000','Empresa teste');
                    INSERT INTO evento(id_empresa,nome,data_hora_inicio,status)
                        VALUES (1,'Evento teste',clock_timestamp() + INTERVAL '1 day',2);
                    INSERT INTO tipo_ingresso(id_evento,descricao,preco,quantidade_total)
                        VALUES (1,'Último ingresso',10,1),(1,'Pista',12.50,20);
                    """);
        }
    }

    protected long numero(String sql) throws SQLException {
        try (var connection = abrir()) { return Sql.numero(connection, sql); }
    }

    protected void executar(String sql) throws SQLException {
        try (var connection = abrir(); var statement = connection.createStatement()) { statement.execute(sql); }
    }
}
