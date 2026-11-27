package br.com.ingressos.controller;

import br.com.ingressos.service.AutenticacaoService;
import br.com.ingressos.service.GoogleOAuthService;
import br.com.ingressos.service.RegraNegocioException;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.util.Base64;

@WebServlet(urlPatterns = {"/google/login", "/google/callback"})
public class GoogleOAuthServlet extends HttpServlet {
    private static final String STATE = GoogleOAuthServlet.class.getName() + ".state";
    private static final String NONCE = GoogleOAuthServlet.class.getName() + ".nonce";
    private final GoogleOAuthService google = new GoogleOAuthService();
    private final AutenticacaoService autenticacao = new AutenticacaoService();
    private final SecureRandom random = new SecureRandom();

    @Override protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException, ServletException {
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");
        GoogleOAuthService.Config config = google.configuracao(request.getContextPath());
        if (config == null) {
            response.sendRedirect(request.getContextPath() + "/login?google=configuracao");
            return;
        }
        if (request.getServletPath().equals("/google/login")) {
            iniciar(request, response, config);
            return;
        }
        callback(request, response, config);
    }

    private void iniciar(HttpServletRequest request, HttpServletResponse response, GoogleOAuthService.Config config) throws IOException {
        String state = aleatorio();
        String nonce = aleatorio();
        request.getSession(true).setAttribute(STATE, state);
        request.getSession(false).setAttribute(NONCE, nonce);
        response.sendRedirect(google.urlAutorizacao(config, state, nonce));
    }

    private void callback(HttpServletRequest request, HttpServletResponse response, GoogleOAuthService.Config config)
            throws IOException, ServletException {
        var session = request.getSession(false);
        String expectedState = session == null ? null : (String) session.getAttribute(STATE);
        String nonce = session == null ? null : (String) session.getAttribute(NONCE);
        if (session != null) { session.removeAttribute(STATE); session.removeAttribute(NONCE); }
        String receivedState = request.getParameter("state");
        if (expectedState == null || receivedState == null || !MessageDigest.isEqual(
                expectedState.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                receivedState.getBytes(java.nio.charset.StandardCharsets.UTF_8))) {
            response.sendRedirect(request.getContextPath() + "/login?google=falha");
            return;
        }
        try {
            String error = request.getParameter("error");
            if (error != null) { response.sendRedirect(request.getContextPath() + "/login?google=cancelado"); return; }
            String code = request.getParameter("code");
            if (code == null || code.isBlank()) throw new GeneralSecurityException("Código Google ausente.");
            GoogleOAuthService.Perfil perfil = google.trocarCodigoEValidar(config, code, nonce);
            long usuarioId = autenticacao.entrarGoogle(perfil.subject(), perfil.email(), perfil.nome());
            SessaoHttp.iniciarAutenticada(request, usuarioId);
            response.sendRedirect(request.getContextPath() + "/login?autenticado=1");
        } catch (RegraNegocioException exception) {
            response.sendRedirect(request.getContextPath() + "/login?google=contaexistente");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            response.sendRedirect(request.getContextPath() + "/login?google=falha");
        } catch (IOException | GeneralSecurityException | SQLException exception) {
            getServletContext().log("Falha na autenticação Google.", exception);
            response.sendRedirect(request.getContextPath() + "/login?google=falha");
        }
    }

    private String aleatorio() {
        byte[] bytes = new byte[32]; random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
