package br.com.ingressos.dao;

import br.com.ingressos.model.Pedido;
import br.com.ingressos.service.RegraNegocioException;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class PedidoDAO {
    public Pedido consultar(Connection connection, long usuarioId, long pedidoId) throws SQLException {
        int status;
        java.math.BigDecimal valor;
        java.time.Instant expiraEm;
        try (var statement = Sql.preparar(connection,
                "SELECT status, valor_total, data_hora_expiracao FROM pedido WHERE id = ? AND id_usuario = ?",
                pedidoId, usuarioId); var result = statement.executeQuery()) {
            if (!result.next()) throw new RegraNegocioException(404, "PEDIDO_NAO_ENCONTRADO", "Pedido não encontrado.");
            status = result.getInt(1);
            valor = result.getBigDecimal(2);
            expiraEm = result.getTimestamp(3).toInstant();
        }
        List<Pedido.Item> itens = new ArrayList<>();
        try (var statement = Sql.preparar(connection, """
                SELECT id, id_reserva, id_tipo_ingresso, quantidade, preco_unitario, subtotal
                FROM item_pedido WHERE id_pedido = ? ORDER BY id
                """, pedidoId); var result = statement.executeQuery()) {
            while (result.next()) itens.add(new Pedido.Item(result.getLong(1), result.getLong(2),
                    result.getLong(3), result.getInt(4), result.getBigDecimal(5), result.getBigDecimal(6)));
        }
        List<Pedido.Ingresso> ingressos = new ArrayList<>();
        try (var statement = Sql.preparar(connection, """
                SELECT id, id_tipo_ingresso, codigo, utilizado FROM ingresso WHERE id_pedido = ? ORDER BY id
                """, pedidoId); var result = statement.executeQuery()) {
            while (result.next()) ingressos.add(new Pedido.Ingresso(result.getLong(1), result.getLong(2),
                    result.getString(3), result.getBoolean(4)));
        }
        Pedido.Pagamento pagamento = null;
        try (var statement = Sql.preparar(connection, """
                SELECT id, forma_pagamento, status FROM pagamento WHERE id_pedido = ? ORDER BY id DESC LIMIT 1
                """, pedidoId); var result = statement.executeQuery()) {
            if (result.next()) pagamento = new Pedido.Pagamento(result.getLong(1), result.getInt(2), result.getInt(3));
        }
        return new Pedido(pedidoId, status, valor, expiraEm, itens, ingressos, pagamento, true, null);
    }

    public List<Long> listarIds(Connection connection, long usuarioId) throws SQLException {
        List<Long> ids = new ArrayList<>();
        try (var statement = Sql.preparar(connection,
                "SELECT id FROM pedido WHERE id_usuario = ? ORDER BY id DESC LIMIT 100", usuarioId);
             var result = statement.executeQuery()) {
            while (result.next()) ids.add(result.getLong(1));
        }
        return ids;
    }
}
