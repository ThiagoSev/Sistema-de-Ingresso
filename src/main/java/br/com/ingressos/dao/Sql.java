package br.com.ingressos.dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.stream.Collectors;

/** Statements sempre parametrizados; a conexão pertence ao serviço. */
public final class Sql {
    private Sql() { }

    public static PreparedStatement preparar(Connection connection, String sql, Object... valores)
            throws SQLException {
        PreparedStatement statement = connection.prepareStatement(sql);
        try {
            for (int i = 0; i < valores.length; i++) statement.setObject(i + 1, valores[i]);
            return statement;
        } catch (SQLException exception) {
            statement.close();
            throw exception;
        }
    }

    public static int atualizar(Connection connection, String sql, Object... valores) throws SQLException {
        try (var statement = preparar(connection, sql, valores)) { return statement.executeUpdate(); }
    }

    public static long numero(Connection connection, String sql, Object... valores) throws SQLException {
        try (var statement = preparar(connection, sql, valores); var result = statement.executeQuery()) {
            if (!result.next()) throw new SQLException("Consulta não retornou o registro esperado.");
            return result.getLong(1);
        }
    }

    public static String marcadores(int quantidade) {
        return Arrays.stream(new String[quantidade]).map(ignored -> "?").collect(Collectors.joining(","));
    }
}
