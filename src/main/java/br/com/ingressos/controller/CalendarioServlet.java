package br.com.ingressos.controller;

import br.com.ingressos.model.Calendario;
import br.com.ingressos.service.CalendarioService;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.sql.SQLException;

/**
 * Exibe o calendário com os eventos futuros dos ingressos do usuário logado.
 * Rota: GET /calendario, com o parâmetro opcional mes=yyyy-MM.
 */
@WebServlet("/calendario")
public class CalendarioServlet extends HttpServlet {

    /**
     * Atributo de sessão com o ID (Long) do usuário autenticado. É o contrato esperado
     * do login: quando a autenticação definir outro nome, basta ajustar esta constante.
     */
    static final String ATRIBUTO_SESSAO_USUARIO_ID = "usuarioId";

    private static final String VIEW = "/WEB-INF/views/calendario.jsp";

    // Sem estado por usuário: pode ser compartilhado entre as requisições.
    private final CalendarioService calendarioService = new CalendarioService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Long idUsuario = obterIdUsuario(request.getSession(false));
        if (idUsuario == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return;
        }

        try {
            Calendario calendario =
                    calendarioService.montarCalendario(idUsuario, request.getParameter("mes"));
            request.setAttribute("calendario", calendario);
        } catch (SQLException | IllegalStateException erro) {
            // Diagnóstico só no log do servidor; o usuário recebe uma mensagem genérica.
            log("Falha ao carregar o calendário do usuário " + idUsuario, erro);
            request.setAttribute("erro",
                    "Não foi possível carregar seus eventos agora. Tente novamente em instantes.");
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }

        request.getRequestDispatcher(VIEW).forward(request, response);
    }

    private static Long obterIdUsuario(HttpSession sessao) {
        if (sessao == null) {
            return null;
        }
        Object valor = sessao.getAttribute(ATRIBUTO_SESSAO_USUARIO_ID);
        return valor instanceof Number numero ? numero.longValue() : null;
    }
}
