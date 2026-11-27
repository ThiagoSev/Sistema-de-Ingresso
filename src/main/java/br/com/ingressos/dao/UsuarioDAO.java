package br.com.ingressos.dao;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;

public class UsuarioDAO {
    public record Credencial(long usuarioId, String nomeCompleto, String senhaHash) { }

    public Credencial buscarPorEmail(Connection connection, String email) throws SQLException {
        try (var statement = Sql.preparar(connection, """
                SELECT id, nome_completo, senha_hash FROM usuario
                WHERE LOWER(email) = ?
                """, email); var result = statement.executeQuery()) {
            return result.next() ? new Credencial(result.getLong(1), result.getString(2), result.getString(3)) : null;
        }
    }

    public boolean emailExiste(Connection connection, String email) throws SQLException {
        return Sql.numero(connection, "SELECT COUNT(*) FROM usuario WHERE LOWER(email) = ?", email) > 0;
    }

    public Long buscarIdPorGoogleSub(Connection connection, String googleSub) throws SQLException {
        try (var statement = Sql.preparar(connection,
                "SELECT id FROM usuario WHERE google_sub = ?", googleSub);
             var result = statement.executeQuery()) {
            return result.next() ? result.getLong(1) : null;
        }
    }

    public long criarGoogle(Connection connection, String email, String nome, String googleSub) throws SQLException {
        return Sql.numero(connection, """
                INSERT INTO usuario(email, nome_completo, google_sub)
                VALUES (?, ?, ?) RETURNING id
                """, email, nome, googleSub);
    }

    public boolean cpfExiste(Connection connection, String cpf) throws SQLException {
        return Sql.numero(connection, """
                SELECT COUNT(*) FROM usuario
                WHERE regexp_replace(cpf, '[^0-9]', '', 'g') = ?
                """, cpf) > 0;
    }

    public long criar(Connection connection, String email, String nome, String cpf,
                      LocalDate nascimento, String senhaHash) throws SQLException {
        return Sql.numero(connection, """
                INSERT INTO usuario(email, nome_completo, cpf, data_nascimento, senha_hash)
                VALUES (?, ?, ?, ?, ?) RETURNING id
                """, email, nome, cpf, nascimento, senhaHash);
    }
}
