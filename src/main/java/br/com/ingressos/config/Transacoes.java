package br.com.ingressos.config;

import java.sql.Connection;
import java.sql.SQLException;

/** Cada operação usa uma conexão independente, inclusive entre threads. */
public final class Transacoes {
    private final ConnectionFactory conexoes;

    public Transacoes(ConnectionFactory conexoes) {
        this.conexoes = conexoes;
    }

    @FunctionalInterface
    public interface Trabalho<T> {
        T executar(Connection connection) throws SQLException;
    }

    public <T> T executar(Trabalho<T> trabalho) throws SQLException {
        try (Connection connection = conexoes.abrir()) {
            connection.setTransactionIsolation(Connection.TRANSACTION_READ_COMMITTED);
            connection.setAutoCommit(false);

            try {
                try (var statement = connection.createStatement()) {
                    statement.execute("SET LOCAL lock_timeout = '5s'");
                    statement.execute("SET LOCAL statement_timeout = '15s'");
                }

                T resultado = trabalho.executar(connection);
                connection.commit();

                return resultado;
            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollback) {
                    exception.addSuppressed(rollback);
                }

                throw exception;
            }
        }
    }
}
