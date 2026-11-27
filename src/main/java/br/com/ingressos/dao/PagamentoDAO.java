package br.com.ingressos.dao;

import br.com.ingressos.model.Pedido;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.UUID;

public class PagamentoDAO {
    public void criarSimulado(Connection connection, long pedidoId, int forma, java.math.BigDecimal valor)
            throws SQLException {
        Sql.atualizar(connection, """
                INSERT INTO pagamento(id_pedido, forma_pagamento, valor, provedor, id_externo)
                VALUES (?, ?, ?, 'SIMULADOR', ?)
                """, pedidoId, forma, valor, "sim-" + UUID.randomUUID());
    }

    public void registrarResultado(Connection connection, Pedido pedido, boolean aprovado) throws SQLException {
        Sql.atualizar(connection, """
                INSERT INTO notificacao_pagamento(id_pagamento, provedor, id_evento_externo)
                VALUES (?, 'SIMULADOR', ?)
                """, pedido.pagamento().pagamentoId(), (aprovado ? "aprovacao-" : "recusa-") + pedido.pedidoId());
        Sql.atualizar(connection, "UPDATE pagamento SET status = ? WHERE id = ? AND status = 1",
                aprovado ? 2 : 3, pedido.pagamento().pagamentoId());
    }

    public void cancelarPendentes(Connection connection, long pedidoId) throws SQLException {
        Sql.atualizar(connection, "UPDATE pagamento SET status = 4 WHERE id_pedido = ? AND status = 1", pedidoId);
    }
}
