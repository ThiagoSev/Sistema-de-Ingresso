package br.com.ingressos.controller;

import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.PrintWriter;
import java.io.StringReader;
import java.io.StringWriter;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Dublê apenas do transporte HTTP; os testes de integração usam serviços/JDBC reais. */
public class HttpTroca {
    public final Map<String, Object> sessao = new HashMap<>();
    public final Map<String, String> headers = new HashMap<>();
    public final Map<String, String> respostaHeaders = new HashMap<>();
    public final StringWriter texto = new StringWriter();
    public final ByteArrayOutputStream binario = new ByteArrayOutputStream();
    public final HttpServletRequest request;
    public final HttpServletResponse response;
    public String contentType = "application/json";
    public String respostaContentType;
    public int status = 200;

    public HttpTroca(String metodo, String caminho, String corpo, boolean autenticado, boolean csrfValido) {
        if (autenticado) sessao.put(SessaoHttp.USUARIO_ID, 1L);
        boolean[] temSessao = {autenticado};
        HttpSession session = (HttpSession) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{HttpSession.class},
                (proxy, method, args) -> {
                    return switch (method.getName()) {
                        case "getAttribute" -> sessao.get(args[0]);
                        case "setAttribute" -> { sessao.put((String) args[0], args[1]); yield null; }
                        case "removeAttribute" -> { sessao.remove(args[0]); yield null; }
                        default -> padrao(method.getReturnType());
                    };
                });
        request = (HttpServletRequest) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{HttpServletRequest.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "getMethod" -> metodo;
                    case "getPathInfo" -> caminho;
                    case "getContentType" -> contentType;
                    case "getHeader" -> headers.get(args[0]);
                    case "getSession" -> {
                        if (args == null || args.length == 0 || Boolean.TRUE.equals(args[0])) temSessao[0] = true;
                        yield temSessao[0] ? session : null;
                    }
                    case "getReader" -> new BufferedReader(new StringReader(corpo == null ? "" : corpo));
                    default -> padrao(method.getReturnType());
                });
        response = (HttpServletResponse) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[]{HttpServletResponse.class},
                (proxy, method, args) -> switch (method.getName()) {
                    case "setStatus" -> { status = (int) args[0]; yield null; }
                    case "setContentType" -> { respostaContentType = (String) args[0]; yield null; }
                    case "setHeader" -> { respostaHeaders.put((String) args[0], (String) args[1]); yield null; }
                    case "getWriter" -> new PrintWriter(texto);
                    case "getOutputStream" -> new ServletOutputStream() {
                        @Override public boolean isReady() { return true; }
                        @Override public void setWriteListener(WriteListener listener) { }
                        @Override public void write(int valor) { binario.write(valor); }
                    };
                    default -> padrao(method.getReturnType());
                });
        if (autenticado && csrfValido) headers.put("X-CSRF-Token", SessaoHttp.token(request));
        headers.put("Idempotency-Key", UUID.randomUUID().toString());
    }

    public void chamar(ApiServlet servlet) throws Exception { servlet.service(request, response); }

    private static Object padrao(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        return null;
    }
}
