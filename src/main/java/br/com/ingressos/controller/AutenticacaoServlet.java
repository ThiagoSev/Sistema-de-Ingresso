package br.com.ingressos.controller;

import br.com.ingressos.service.AutenticacaoService;
import br.com.ingressos.service.RegraNegocioException;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@WebServlet(urlPatterns = {"/login", "/cadastro", "/logout"})
public class AutenticacaoServlet extends HttpServlet {
    private final AutenticacaoService autenticacao;

    public AutenticacaoServlet() { this(new AutenticacaoService()); }
    public AutenticacaoServlet(AutenticacaoService autenticacao) { this.autenticacao = autenticacao; }

    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        configurar(request, response);
        if (request.getServletPath().equals("/logout")) {
            response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
            return;
        }
        if (request.getServletPath().equals("/cadastro")
                && request.getSession(false) != null
                && request.getSession(false).getAttribute(SessaoHttp.USUARIO_ID) instanceof Long) {
            response.sendRedirect(request.getContextPath() + "/login?autenticado=1");
            return;
        }
        String mensagem = null;
        if ("sucesso".equals(request.getParameter("cadastro"))) mensagem = "Cadastro concluído. Você já está conectado.";
        else if ("1".equals(request.getParameter("autenticado"))) mensagem = "Você já está conectado.";
        else if ("1".equals(request.getParameter("logout"))) mensagem = "Você saiu da sua conta.";
        else if ("configuracao".equals(request.getParameter("google"))) mensagem = "Login Google ainda não configurado pelo administrador.";
        else if ("contaexistente".equals(request.getParameter("google"))) mensagem = "Este e-mail já possui cadastro. Entre com sua senha para acessar a conta.";
        else if ("cancelado".equals(request.getParameter("google"))) mensagem = "Login Google cancelado.";
        else if ("falha".equals(request.getParameter("google"))) mensagem = "Não foi possível entrar com o Google. Tente novamente.";
        mostrar(request, response, request.getServletPath().equals("/cadastro")
                ? "/WEB-INF/views/cadastro.jsp" : "/WEB-INF/views/login.jsp", mensagem, 200);
    }

    @Override protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        configurar(request, response);
        request.getSession(true);
        if (!validarCsrf(request)) {
            mostrar(request, response, paginaAtual(request), "A sessão do formulário expirou. Atualize a página e tente novamente.", 403);
            return;
        }

        try {
            switch (request.getServletPath()) {
                case "/login" -> entrar(request, response);
                case "/cadastro" -> cadastrar(request, response);
                case "/logout" -> sair(request, response);
                default -> response.sendError(HttpServletResponse.SC_NOT_FOUND);
            }
        } catch (RegraNegocioException exception) {
            mostrar(request, response, paginaAtual(request), exception.getMessage(), exception.getStatusHttp());
        } catch (SQLException | IllegalStateException exception) {
            getServletContext().log("Falha no serviço de autenticação.", exception);
            mostrar(request, response, paginaAtual(request),
                    "Não foi possível concluir a operação agora. Tente novamente. " + exception, 503);
        }
    }

    private void entrar(HttpServletRequest request, HttpServletResponse response) throws IOException, SQLException {
        long usuarioId = autenticacao.entrar(request.getParameter("email"), request.getParameter("senha"));
        SessaoHttp.iniciarAutenticada(request, usuarioId);
        response.sendRedirect(request.getContextPath() + "/login?autenticado=1");
    }

    private void cadastrar(HttpServletRequest request, HttpServletResponse response) throws IOException, SQLException {
        String nascimentoInformado = request.getParameter("dataNascimento");
        LocalDate nascimento = null;
        if (nascimentoInformado != null && !nascimentoInformado.isBlank()) {
            try { nascimento = LocalDate.parse(nascimentoInformado); }
            catch (DateTimeParseException exception) {
                throw new RegraNegocioException(400, "DATA_NASCIMENTO_INVALIDA", "Informe uma data de nascimento válida.");
            }
        }
        long usuarioId = autenticacao.cadastrar(request.getParameter("nomeCompleto"),
                request.getParameter("email"), request.getParameter("cpf"), nascimento,
                request.getParameter("senha"), request.getParameter("confirmarSenha"));
        SessaoHttp.iniciarAutenticada(request, usuarioId);
        response.sendRedirect(request.getContextPath() + "/login?cadastro=sucesso");
    }

    private void sair(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var session = request.getSession(false);
        if (session != null) session.invalidate();
        response.sendRedirect(request.getContextPath() + "/login?logout=1");
    }

    private void configurar(HttpServletRequest request, HttpServletResponse response) throws IOException {
        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");
    }

    private boolean validarCsrf(HttpServletRequest request) {
        String recebido = request.getParameter("csrfToken");
        String esperado = SessaoHttp.token(request);
        return recebido != null && MessageDigest.isEqual(esperado.getBytes(StandardCharsets.UTF_8),
                recebido.getBytes(StandardCharsets.UTF_8));
    }

    private void mostrar(HttpServletRequest request, HttpServletResponse response,
                         String view, String mensagem, int status) throws ServletException, IOException {
        request.getSession(true);
        request.setAttribute("csrfToken", SessaoHttp.token(request));
        if (mensagem != null) request.setAttribute("mensagem", mensagem);
        request.setAttribute("erro", status >= 400);
        request.setAttribute("autenticado", request.getSession(false).getAttribute(SessaoHttp.USUARIO_ID) instanceof Long);
        request.setAttribute("googleAtivo", new br.com.ingressos.service.GoogleOAuthService().configuracao(request.getContextPath()) != null);
        response.setStatus(status);
        request.getRequestDispatcher(view).forward(request, response);
    }

    private String paginaAtual(HttpServletRequest request) {
        return request.getServletPath().equals("/cadastro")
                ? "/WEB-INF/views/cadastro.jsp" : "/WEB-INF/views/login.jsp";
    }
}
