package br.com.ingressos.controller;

import br.com.ingressos.service.PagamentoService;
import br.com.ingressos.service.PedidoService;
import br.com.ingressos.service.RegraNegocioException;
import br.com.ingressos.util.QrCodeDemo;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;

@WebServlet(urlPatterns = {"/pedidos", "/pedidos/*"})
public class PedidoServlet extends ApiServlet {
    private final PedidoService pedidos;
    private final PagamentoService pagamentos;

    public PedidoServlet() { this(new PedidoService(), new PagamentoService()); }
    public PedidoServlet(PedidoService pedidos, PagamentoService pagamentos) {
        this.pedidos = pedidos;
        this.pagamentos = pagamentos;
    }

    @Override protected void atender(HttpServletRequest request, HttpServletResponse response, long usuarioId)
            throws SQLException, IOException {
        String path = caminho(request);
        String metodo = request.getMethod();
        if (path.isEmpty() && metodo.equals("GET")) {
            responder(response, pedidos.listar(usuarioId));
        } else if (path.isEmpty() && metodo.equals("POST")) {
            var dados = corpo(request, "totalEsperado", "formaPagamento");
            responder(response, pedidos.finalizar(usuarioId, decimal(dados, "totalEsperado"),
                    inteiro(dados, "formaPagamento"), chave(request)));
        } else if (path.matches("/[1-9][0-9]*") && metodo.equals("GET")) {
            responder(response, pedidos.consultar(usuarioId, identificador(path.substring(1))));
        } else if (path.matches("/[1-9][0-9]*/cancelamento") && metodo.equals("POST")) {
            responder(response, pedidos.cancelar(usuarioId, idPedido(path)));
        } else if (path.matches("/[1-9][0-9]*/pagamento-simulado") && metodo.equals("POST")) {
            var dados = corpo(request, "resultado");
            var resultado = dados.get("resultado");
            if (!resultado.isJsonPrimitive() || !resultado.getAsJsonPrimitive().isString()
                    || !(resultado.getAsString().equals("APROVADO") || resultado.getAsString().equals("RECUSADO"))) {
                throw invalido("O resultado deve ser APROVADO ou RECUSADO.");
            }
            responder(response, pagamentos.simular(usuarioId, idPedido(path), resultado.getAsString().equals("APROVADO")));
        } else if (path.matches("/[1-9][0-9]*/qrcode") && metodo.equals("GET")) {
            var pedido = pedidos.consultar(usuarioId, idPedido(path));
            if (pedido.status() != 1) throw RegraNegocioException.conflito("PEDIDO_INDISPONIVEL", "O pedido não está pendente.");
            byte[] png = QrCodeDemo.png(pedido.qrCodeConteudo());
            response.setContentType("image/png");
            response.setHeader("Content-Disposition", "inline; filename=demonstracao-pedido-" + pedido.pedidoId() + ".png");
            response.setContentLength(png.length);
            response.getOutputStream().write(png);
        } else { naoEncontrado(); }
    }

    private long idPedido(String path) { return identificador(path.split("/")[1]); }
}
