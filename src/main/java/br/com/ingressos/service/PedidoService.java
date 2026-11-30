package br.com.ingressos.service;

import br.com.ingressos.config.ConnectionFactory;
import br.com.ingressos.config.DatabaseConfig;
import br.com.ingressos.dao.EstoqueDAO;
import br.com.ingressos.dao.IdempotenciaDAO;
import br.com.ingressos.dao.IngressoDAO;
import br.com.ingressos.dao.PagamentoDAO;
import br.com.ingressos.dao.PedidoDAO;
import br.com.ingressos.dao.ReservaDAO;
import br.com.ingressos.dao.Sql;
import br.com.ingressos.model.Pedido;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class PedidoService {
    private final ContextoCompra contexto;
    private final PedidoDAO pedidos = new PedidoDAO();
    private final ReservaDAO reservas = new ReservaDAO();
    private final EstoqueDAO estoque = new EstoqueDAO();
    private final PagamentoDAO pagamentos = new PagamentoDAO();
    private final IdempotenciaDAO idempotencia = new IdempotenciaDAO();
    private final IngressoDAO ingressos = new IngressoDAO();

    public PedidoService() {
        this(DatabaseConfig::getConnection);
    }

    public PedidoService(ConnectionFactory conexoes) {
        contexto = new ContextoCompra(conexoes);
    }

    /** totalEsperado confirma o valor visto pelo usuário; o total efetivo vem do banco. */
    public Pedido finalizar(long usuarioId, BigDecimal totalEsperado, UUID chave) throws SQLException {
        RegraNegocioException.exigir(totalEsperado != null && totalEsperado.signum() >= 0,
                "Informe o total exibido no carrinho.");

        BigDecimal confirmado;

        try {
            confirmado = totalEsperado.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new RegraNegocioException(400, "VALOR_INVALIDO", "O total deve ter no máximo duas casas decimais.");
        }

        RegraNegocioException.exigir(
                confirmado.compareTo(new BigDecimal("99999999.99")) <= 0,
                "Valor acima do limite permitido."
        );

        return contexto.executar(
                usuarioId,
                List.of(),
                (connection, tipos) -> idempotencia.executar(
                        connection,
                        usuarioId,
                        "FINALIZAR_PEDIDO",
                        chave,
                        confirmado.toPlainString(),
                        Pedido.class,
                        ignored -> {
                            var carrinho = reservas.consultar(connection, usuarioId);

                            if (carrinho.itens().isEmpty()) {
                                throw RegraNegocioException.conflito(
                                        "CARRINHO_VAZIO", "O carrinho está vazio ou suas reservas expiraram."
                                );
                            }

                            if (carrinho.total().compareTo(confirmado) != 0) {
                                throw RegraNegocioException.conflito(
                                        "TOTAL_ALTERADO", "O total mudou. Consulte o carrinho antes de finalizar."
                                );
                            }

                            var agora = estoque.agora(connection);
                            var expiraEm = carrinho.itens().stream()
                                    .map(i -> i.expiraEm())
                                    .min(java.time.Instant::compareTo)
                                    .orElseThrow();

                            if (!expiraEm.isAfter(agora)) {
                                throw RegraNegocioException.conflito("RESERVA_EXPIRADA", "Uma reserva expirou.");
                            }

                            for (var item : carrinho.itens()) {
                                var tipo = tipos.get(item.tipoIngressoId());
                                CarrinhoService.validarEvento(tipo, agora);

                                if (estoque.disponivel(connection, tipo) < 0) {
                                    throw RegraNegocioException.conflito(
                                            "ESTOQUE_INSUFICIENTE", "O estoque do evento foi alterado."
                                    );
                                }
                            }

                            long pedidoId = Sql.numero(connection, """
                                    INSERT INTO pedido(id_usuario, data_hora, data_hora_expiracao, valor_total)
                                    VALUES (?, ?, ?, ?) RETURNING id
                                    """, usuarioId, OffsetDateTime.ofInstant(agora, ZoneOffset.UTC),
                                    OffsetDateTime.ofInstant(expiraEm, ZoneOffset.UTC), carrinho.total());

                            for (var item : carrinho.itens()) {
                                Sql.atualizar(connection, """
                                        INSERT INTO item_pedido(id_pedido, id_usuario, id_reserva, id_tipo_ingresso, quantidade, preco_unitario)
                                        VALUES (?, ?, ?, ?, ?, ?)
                                        """,
                                        pedidoId,
                                        usuarioId,
                                        item.reservaId(),
                                        item.tipoIngressoId(),
                                        item.quantidade(),
                                        item.precoUnitario()
                                );

                                // Todas as reservas do pedido vencem juntas, na primeira expiração.
                                Sql.atualizar(connection, "UPDATE reserva SET data_hora_expiracao = ? WHERE id = ?",
                                        OffsetDateTime.ofInstant(expiraEm, ZoneOffset.UTC), item.reservaId());
                            }

                            ingressos.emitir(
                                    connection,
                                    usuarioId,
                                    pedidos.consultar(connection, usuarioId, pedidoId)
                            );

                            Sql.atualizar(connection, "UPDATE pedido SET status = 2 WHERE id = ?", pedidoId);
                            Sql.atualizar(connection, """
                                    UPDATE reserva SET status = 2 WHERE status = 1
                                      AND id IN (SELECT id_reserva FROM item_pedido WHERE id_pedido = ?)
                                    """, pedidoId);

                            return pedidos.consultar(connection, usuarioId, pedidoId);
                        }
                )
        );
    }

    public Pedido consultar(long usuarioId, long pedidoId) throws SQLException {
        RegraNegocioException.exigir(pedidoId > 0, "Pedido inválido.");

        return contexto.executar(
                usuarioId,
                List.of(),
                (connection, tipos) -> pedidos.consultar(connection, usuarioId, pedidoId)
        );
    }

    public List<Pedido> listar(long usuarioId) throws SQLException {
        return contexto.executar(usuarioId, List.of(), (connection, tipos) -> {
            List<Pedido> lista = new ArrayList<>();

            for (long id : pedidos.listarIds(connection, usuarioId)) {
                lista.add(pedidos.consultar(connection, usuarioId, id));
            }

            return List.copyOf(lista);
        });
    }

    public Pedido cancelar(long usuarioId, long pedidoId) throws SQLException {
        RegraNegocioException.exigir(pedidoId > 0, "Pedido inválido.");

        return contexto.executar(usuarioId, List.of(), (connection, tipos) -> {
            Pedido pedido = pedidos.consultar(connection, usuarioId, pedidoId);

            if (pedido.status() == 2) {
                throw RegraNegocioException.conflito(
                        "PEDIDO_CONCLUIDO", "O pedido já foi concluído e seus ingressos foram emitidos."
                );
            }

            if (pedido.status() == 1) {
                Sql.atualizar(connection, "UPDATE pedido SET status = 3 WHERE id = ?", pedidoId);
                Sql.atualizar(connection, """
                        UPDATE reserva SET status = 4 WHERE status = 1
                        AND id IN (SELECT id_reserva FROM item_pedido WHERE id_pedido = ?)
                        """, pedidoId);
                pagamentos.cancelarPendentes(connection, pedidoId);
            }

            return pedidos.consultar(connection, usuarioId, pedidoId);
        });
    }
}
