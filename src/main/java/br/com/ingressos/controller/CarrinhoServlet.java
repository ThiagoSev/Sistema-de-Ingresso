package br.com.ingressos.controller;

import br.com.ingressos.service.CarrinhoService;
import br.com.ingressos.model.Carrinho;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.util.Map;
import java.util.List;

@WebServlet(urlPatterns = {"/carrinho", "/carrinho/*"})
public class CarrinhoServlet extends ApiServlet {
    private final CarrinhoService carrinho;

    public CarrinhoServlet() { this(new CarrinhoService()); }
    public CarrinhoServlet(CarrinhoService carrinho) { this.carrinho = carrinho; }

    @Override protected long identificarUsuario(HttpServletRequest request) {
        String path = caminho(request);
        if (request.getMethod().equals("GET") && (path.isEmpty() || path.equals("/csrf"))) {
            return SessaoHttp.usuarioOpcional(request);
        }
        return super.identificarUsuario(request);
    }

    @Override protected void atender(HttpServletRequest request, HttpServletResponse response, long usuarioId)
            throws SQLException, IOException {
        String path = caminho(request);
        String metodo = request.getMethod();
        if (metodo.equals("GET") && path.isEmpty()) {
            responder(response, usuarioId == 0 ? new Carrinho(List.of()) : carrinho.consultar(usuarioId));
        } else if (metodo.equals("GET") && path.equals("/csrf")) {
            responder(response, Map.of("csrfToken", SessaoHttp.token(request)));
        } else if (metodo.equals("POST") && path.equals("/itens")) {
            var dados = corpo(request, "tipoIngressoId", "quantidade");
            responder(response, carrinho.adicionarAoCarrinho(usuarioId,
                    identificador(dados, "tipoIngressoId"), inteiro(dados, "quantidade"), chave(request)));
        } else if (path.matches("/itens/[1-9][0-9]*") && metodo.equals("PUT")) {
            var dados = corpo(request, "quantidade");
            responder(response, carrinho.alterarQuantidade(usuarioId, identificador(path.substring(7)), inteiro(dados, "quantidade")));
        } else if (path.matches("/itens/[1-9][0-9]*") && metodo.equals("DELETE")) {
            responder(response, carrinho.remover(usuarioId, identificador(path.substring(7))));
        } else { naoEncontrado(); }
    }
}
