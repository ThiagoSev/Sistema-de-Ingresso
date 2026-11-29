package br.com.ingressos.controller;

import br.com.ingressos.service.PedidoService;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Set;

@WebServlet(urlPatterns = {"/pedidos", "/pedidos/*"})
public class PedidoServlet extends ApiServlet {
    private final PedidoService pedidos;

    public PedidoServlet() { this(new PedidoService()); }
    public PedidoServlet(PedidoService pedidos) {
        this.pedidos = pedidos;
    }

    @Override protected void atender(HttpServletRequest request, HttpServletResponse response, long usuarioId)
            throws SQLException, IOException {
        String path = caminho(request);
        String metodo = request.getMethod();
        if (path.isEmpty() && metodo.equals("GET")) {
            responder(response, pedidos.listar(usuarioId));
        } else if (path.isEmpty() && metodo.equals("POST")) {
            // Clientes anteriores podem continuar abertos com o contrato antigo em cache.
            // O campo legado é ignorado: a finalização continua sem pagamento.
            var dados = corpo(request, Set.of("totalEsperado"), Set.of("formaPagamento"));
            responder(response, pedidos.finalizar(usuarioId, decimal(dados, "totalEsperado"),
                    chave(request)));
        } else if (path.matches("/[1-9][0-9]*") && metodo.equals("GET")) {
            responder(response, pedidos.consultar(usuarioId, identificador(path.substring(1))));
        } else if (path.matches("/[1-9][0-9]*/cancelamento") && metodo.equals("POST")) {
            responder(response, pedidos.cancelar(usuarioId, idPedido(path)));
        } else { naoEncontrado(); }
    }

    private long idPedido(String path) { return identificador(path.split("/")[1]); }
}
