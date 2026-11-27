package br.com.ingressos.controller;

import br.com.ingressos.config.DatabaseConfig;
import br.com.ingressos.dao.EventoDAO;
import br.com.ingressos.util.Json;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;

@WebServlet(urlPatterns = {"/eventos", "/api/eventos"})
public class EventoServlet extends HttpServlet {
    private final EventoDAO eventos;

    public EventoServlet() {
        this(new EventoDAO());
    }

    public EventoServlet(EventoDAO eventos) {
        this.eventos = eventos;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");

        if (request.getServletPath().equals("/eventos")) {
            request.getRequestDispatcher("/WEB-INF/views/eventos.jsp").forward(request, response);
            return;
        }

        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json");
        try (var connection = DatabaseConfig.getConnection()) {
            response.getWriter().write(Json.GSON.toJson(eventos.listarDisponiveis(connection)));
        } catch (SQLException | IllegalStateException exception) {
            getServletContext().log("Falha ao carregar o catálogo de eventos.", exception);
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            response.getWriter().write("{\"codigo\":\"SERVICO_INDISPONIVEL\",\"mensagem\":\"Não foi possível carregar os eventos. Tente novamente.\"}");
        }
    }
}
