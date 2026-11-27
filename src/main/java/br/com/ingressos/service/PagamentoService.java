package br.com.ingressos.service;

import br.com.ingressos.config.ConnectionFactory;
import br.com.ingressos.config.DatabaseConfig;
import br.com.ingressos.dao.EstoqueDAO;
import br.com.ingressos.dao.IngressoDAO;
import br.com.ingressos.dao.PagamentoDAO;
import br.com.ingressos.dao.PedidoDAO;
import br.com.ingressos.dao.Sql;
import br.com.ingressos.model.Pedido;

import java.sql.SQLException;
import java.util.List;

/** Simulação acadêmica: não envia cobranças e não integra instituições financeiras. */
public class PagamentoService {
    private final ContextoCompra contexto;
    private final PedidoDAO pedidos = new PedidoDAO();
    private final PagamentoDAO pagamentos = new PagamentoDAO();
    private final IngressoDAO ingressos = new IngressoDAO();
    private final EstoqueDAO estoque = new EstoqueDAO();

    public PagamentoService() { this(DatabaseConfig::getConnection); }
    public PagamentoService(ConnectionFactory conexoes) { contexto = new ContextoCompra(conexoes); }

    public Pedido simular(long usuarioId, long pedidoId, boolean aprovado) throws SQLException {
        RegraNegocioException.exigir(pedidoId > 0, "Pedido inválido.");
        return contexto.executar(usuarioId, List.of(), (connection, tipos) -> {
            Pedido pedido = pedidos.consultar(connection, usuarioId, pedidoId);
            if (pedido.status() == 2 && aprovado) return pedido;
            if (pedido.status() == 3 && !aprovado && pedido.pagamento().status() == 3) return pedido;
            if (pedido.status() != 1 || !pedido.expiraEm().isAfter(estoque.agora(connection))) {
                throw RegraNegocioException.conflito("PEDIDO_INDISPONIVEL", "O pedido não está disponível para pagamento.");
            }
            if (aprovado) {
                for (var item : pedido.itens()) {
                    var reserva = new br.com.ingressos.dao.ReservaDAO().porId(connection, usuarioId, item.reservaId());
                    if (reserva.status() != 1 || !reserva.expiraEm().isAfter(estoque.agora(connection))) {
                        throw RegraNegocioException.conflito("RESERVA_EXPIRADA", "Uma reserva deste pedido expirou.");
                    }
                    var tipo = tipos.get(item.tipoIngressoId());
                    CarrinhoService.validarEvento(tipo, estoque.agora(connection));
                    if (estoque.disponivel(connection, tipo) < 0) {
                        throw RegraNegocioException.conflito("ESTOQUE_INSUFICIENTE", "O estoque do evento foi alterado.");
                    }
                }
                ingressos.emitir(connection, usuarioId, pedido);
            }
            pagamentos.registrarResultado(connection, pedido, aprovado);
            Sql.atualizar(connection, "UPDATE pedido SET status = ? WHERE id = ?", aprovado ? 2 : 3, pedidoId);
            Sql.atualizar(connection, """
                    UPDATE reserva SET status = ? WHERE status = 1
                      AND id IN (SELECT id_reserva FROM item_pedido WHERE id_pedido = ?)
                    """, aprovado ? 2 : 4, pedidoId);
            return pedidos.consultar(connection, usuarioId, pedidoId);
        });
    }
}
