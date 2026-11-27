package br.com.ingressos.controller;

import br.com.ingressos.service.RegraNegocioException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.UUID;

public final class SessaoHttp {
    public static final String USUARIO_ID = "usuarioId";
    private static final String CSRF = "compra.csrfToken";

    private SessaoHttp() { }

    /** O login chama este método SOMENTE depois de validar as credenciais. */
    public static void iniciarAutenticada(HttpServletRequest request, long usuarioId) {
        if (usuarioId <= 0) throw new IllegalArgumentException("Usuário inválido.");
        HttpSession session = request.getSession(true);
        request.changeSessionId();
        session.setAttribute(USUARIO_ID, usuarioId);
        session.removeAttribute(CSRF);
    }

    public static long usuario(HttpServletRequest request) {
        long usuarioId = usuarioOpcional(request);
        if (usuarioId == 0) {
            throw new RegraNegocioException(401, "NAO_AUTENTICADO", "Faça login para continuar.");
        }
        return usuarioId;
    }

    /** Zero representa um visitante sem acesso aos dados de uma conta. */
    public static long usuarioOpcional(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        Object id = session == null ? null : session.getAttribute(USUARIO_ID);
        return id instanceof Long usuarioId && usuarioId > 0 ? usuarioId : 0;
    }

    public static String token(HttpServletRequest request) {
        HttpSession session = request.getSession(true);
        synchronized (session) {
            String token = (String) session.getAttribute(CSRF);
            if (token == null) {
                token = UUID.randomUUID().toString();
                session.setAttribute(CSRF, token);
            }
            return token;
        }
    }

    public static void validarCsrf(HttpServletRequest request) {
        String recebido = request.getHeader("X-CSRF-Token");
        String esperado = token(request);
        if (recebido == null || !MessageDigest.isEqual(esperado.getBytes(StandardCharsets.UTF_8),
                recebido.getBytes(StandardCharsets.UTF_8))) {
            throw new RegraNegocioException(403, "CSRF_INVALIDO", "Atualize a página e tente novamente.");
        }
    }
}
