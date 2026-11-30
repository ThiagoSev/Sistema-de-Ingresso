package br.com.ingressos.dao;

import br.com.ingressos.model.Carrinho;
import br.com.ingressos.model.ItemCarrinho;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

public class ReservaDAO {
    private static final String CONSULTA_RESERVA = """
            SELECT r.id, r.id_tipo_ingresso, r.quantidade,
                   EXISTS (SELECT 1 FROM item_pedido i WHERE i.id_reserva = r.id),
                   r.status, r.data_hora_expiracao
            FROM reserva r WHERE r.id_usuario = ?
            """;

    public record Reserva(long id, long tipoId, int quantidade, boolean vinculada, int status, Instant expiraEm) { }

    public long criar(Connection connection, long usuarioId, long tipoId, int quantidade,
                      Instant criadaEm, Instant expiraEm) throws SQLException {
        return Sql.numero(connection, """
                INSERT INTO reserva(id_usuario, id_tipo_ingresso, quantidade, data_hora_criacao, data_hora_expiracao)
                VALUES (?, ?, ?, ?, ?) RETURNING id
                """, usuarioId, tipoId, quantidade, OffsetDateTime.ofInstant(criadaEm, ZoneOffset.UTC),
                OffsetDateTime.ofInstant(expiraEm, ZoneOffset.UTC));
    }

    public void alterarQuantidade(Connection connection, long reservaId, int quantidade) throws SQLException {
        Sql.atualizar(connection, "UPDATE reserva SET quantidade = ? WHERE id = ?", quantidade, reservaId);
    }

    public void cancelar(Connection connection, long reservaId) throws SQLException {
        // Repetir o cancelamento não altera reservas já encerradas.
        Sql.atualizar(connection, "UPDATE reserva SET status = 4 WHERE id = ? AND status = 1", reservaId);
    }

    public List<Long> tiposAtivos(Connection connection, long usuarioId) throws SQLException {
        List<Long> ids = new ArrayList<>();

        try (var statement = Sql.preparar(connection,
                "SELECT DISTINCT id_tipo_ingresso FROM reserva WHERE id_usuario = ? AND status = 1", usuarioId);
             var result = statement.executeQuery()) {
            while (result.next()) {
                ids.add(result.getLong(1));
            }
        }

        return ids;
    }

    public void expirarDoUsuario(Connection connection, long usuarioId) throws SQLException {
        Sql.atualizar(connection, """
                UPDATE pedido SET status = 4 WHERE id_usuario = ? AND status = 1
                    AND data_hora_expiracao <= clock_timestamp()
                """, usuarioId);
        Sql.atualizar(connection, """
                UPDATE reserva r SET status = 3 WHERE r.id_usuario = ? AND r.status = 1
                  AND (r.data_hora_expiracao <= clock_timestamp() OR EXISTS (
                    SELECT 1 FROM item_pedido i JOIN pedido p ON p.id = i.id_pedido
                    WHERE i.id_reserva = r.id AND p.status = 4))
                """, usuarioId);
        Sql.atualizar(connection, """
                UPDATE pagamento SET status = 4 WHERE status = 1
                  AND id_pedido IN (SELECT id FROM pedido WHERE id_usuario = ? AND status = 4)
                """, usuarioId);
    }

    public Reserva ativa(Connection connection, long usuarioId, long tipoId) throws SQLException {
        try (var statement = Sql.preparar(connection, CONSULTA_RESERVA
                + " AND r.id_tipo_ingresso = ? AND r.status = 1", usuarioId, tipoId);
             var result = statement.executeQuery()) {
            return lerReserva(result);
        }
    }

    public Reserva porId(Connection connection, long usuarioId, long reservaId) throws SQLException {
        try (var statement = Sql.preparar(connection, CONSULTA_RESERVA + " AND r.id = ?", usuarioId, reservaId);
             var result = statement.executeQuery()) {
            return lerReserva(result);
        }
    }

    private Reserva lerReserva(ResultSet result) throws SQLException {
        return result.next()
                ? new Reserva(
                        result.getLong(1),
                        result.getLong(2),
                        result.getInt(3),
                        result.getBoolean(4),
                        result.getInt(5),
                        result.getTimestamp(6).toInstant()
                )
                : null;
    }

    public Carrinho consultar(Connection connection, long usuarioId) throws SQLException {
        List<ItemCarrinho> itens = new ArrayList<>();

        try (var statement = Sql.preparar(connection, """
                SELECT r.id, t.id, e.id, e.nome, t.descricao, r.quantidade, t.preco, r.data_hora_expiracao
                FROM reserva r JOIN tipo_ingresso t ON t.id = r.id_tipo_ingresso
                JOIN evento e ON e.id = t.id_evento
                WHERE r.id_usuario = ? AND r.status = 1 AND r.data_hora_expiracao > clock_timestamp()
                    AND NOT EXISTS (SELECT 1 FROM item_pedido i WHERE i.id_reserva = r.id)
                ORDER BY r.id
                """, usuarioId);
             var result = statement.executeQuery()) {
            while (result.next()) {
                itens.add(new ItemCarrinho(
                        result.getLong(1),
                        result.getLong(2),
                        result.getLong(3),
                        result.getString(4),
                        result.getString(5),
                        result.getInt(6),
                        result.getBigDecimal(7),
                        result.getTimestamp(8).toInstant()
                ));
            }
        }

        return new Carrinho(itens);
    }
}
