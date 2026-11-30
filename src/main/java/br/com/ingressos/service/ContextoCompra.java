package br.com.ingressos.service;

import br.com.ingressos.config.ConnectionFactory;
import br.com.ingressos.config.DatabaseConfig;
import br.com.ingressos.config.Transacoes;
import br.com.ingressos.dao.EstoqueDAO;
import br.com.ingressos.dao.ReservaDAO;
import br.com.ingressos.dao.Sql;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;

/** Serializa operações do mesmo usuário, depois adquire os bloqueios de estoque. */
public class ContextoCompra {
    private final Transacoes transacoes;
    private final EstoqueDAO estoque = new EstoqueDAO();
    private final ReservaDAO reservas = new ReservaDAO();

    public ContextoCompra() {
        this(DatabaseConfig::getConnection);
    }

    public ContextoCompra(ConnectionFactory conexoes) {
        transacoes = new Transacoes(conexoes);
    }

    @FunctionalInterface
    public interface Trabalho<T> {
        T executar(Connection connection, Map<Long, EstoqueDAO.Tipo> tipos) throws SQLException;
    }

    /** Consulta sem bloquear estoque nem persistir expirações. */
    public <T> T consultar(long usuarioId, Transacoes.Trabalho<T> trabalho) throws SQLException {
        RegraNegocioException.exigir(usuarioId > 0, "Usuário inválido.");

        return transacoes.executar(connection -> {
            exigirUsuario(connection, usuarioId, false);

            return trabalho.executar(connection);
        });
    }

    public <T> T executar(long usuarioId, Collection<Long> tiposExtras, Trabalho<T> trabalho) throws SQLException {
        RegraNegocioException.exigir(usuarioId > 0, "Usuário inválido.");

        return transacoes.executar(connection -> {
            exigirUsuario(connection, usuarioId, true);

            var ids = new ArrayList<>(reservas.tiposAtivos(connection, usuarioId));
            ids.addAll(tiposExtras);

            Map<Long, EstoqueDAO.Tipo> tipos = estoque.bloquear(connection, ids);
            reservas.expirarDoUsuario(connection, usuarioId);

            return trabalho.executar(connection, tipos);
        });
    }

    private void exigirUsuario(Connection connection, long usuarioId, boolean bloquear) throws SQLException {
        try (var statement = Sql.preparar(connection,
                "SELECT id FROM usuario WHERE id = ?" + (bloquear ? " FOR UPDATE" : ""), usuarioId);
             var result = statement.executeQuery()) {
            if (!result.next()) {
                throw new RegraNegocioException(401, "NAO_AUTENTICADO", "Faça login para continuar.");
            }
        }
    }
}
