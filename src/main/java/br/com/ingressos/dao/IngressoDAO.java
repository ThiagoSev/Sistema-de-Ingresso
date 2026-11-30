package br.com.ingressos.dao;

import br.com.ingressos.model.Pedido;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

public class IngressoDAO {
    public void emitir(Connection connection, long usuarioId, Pedido pedido) throws SQLException {
        try (var statement = Sql.preparar(connection, """
                INSERT INTO ingresso(id_dono, id_tipo_ingresso, id_pedido, id_item_pedido, numero_item, codigo)
                VALUES (?, ?, ?, ?, ?, ?)
                """)) {
            for (var item : pedido.itens()) {
                for (int numero = 1; numero <= item.quantidade(); numero++) {
                    statement.setLong(1, usuarioId);
                    statement.setLong(2, item.tipoIngressoId());
                    statement.setLong(3, pedido.pedidoId());
                    statement.setLong(4, item.itemId());
                    statement.setInt(5, numero);
                    statement.setString(6, UUID.randomUUID().toString());
                    statement.addBatch();
                }
            }

            statement.executeBatch();
        }
    }
}
