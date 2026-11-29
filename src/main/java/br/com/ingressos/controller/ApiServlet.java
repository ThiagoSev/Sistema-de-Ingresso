package br.com.ingressos.controller;

import br.com.ingressos.service.RegraNegocioException;
import br.com.ingressos.util.Json;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public abstract class ApiServlet extends HttpServlet {
    @Override protected final void service(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        request.setCharacterEncoding("UTF-8");
        response.setCharacterEncoding("UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.setHeader("X-Content-Type-Options", "nosniff");
        try {
            long usuarioId = identificarUsuario(request);
            if (!Set.of("GET", "POST", "PUT", "DELETE").contains(request.getMethod())) {
                throw new RegraNegocioException(405, "METODO_NAO_PERMITIDO", "Método não permitido.");
            }
            if (!request.getMethod().equals("GET")) SessaoHttp.validarCsrf(request);
            response.setHeader("X-CSRF-Token", SessaoHttp.token(request));
            atender(request, response, usuarioId);
        } catch (RegraNegocioException exception) {
            response.setStatus(exception.getStatusHttp());
            responder(response, Map.of("codigo", exception.getCodigo(), "mensagem", exception.getMessage()));
        } catch (SQLException | IllegalStateException exception) {
            registrarFalha(exception);
            response.setStatus(503);
            responder(response, Map.of("codigo", "SERVICO_INDISPONIVEL", "mensagem", "Serviço temporariamente indisponível. Tente novamente."));
        } catch (RuntimeException exception) {
            registrarFalha(exception);
            response.setStatus(500);
            responder(response, Map.of("codigo", "ERRO_INTERNO", "mensagem", "Não foi possível concluir a operação."));
        }
    }

    private void registrarFalha(Exception exception) {
        if (getServletConfig() != null) getServletContext().log("Falha na API de compra.", exception);
    }

    protected abstract void atender(HttpServletRequest request, HttpServletResponse response, long usuarioId)
            throws SQLException, IOException;

    protected long identificarUsuario(HttpServletRequest request) {
        return SessaoHttp.usuario(request);
    }

    protected static void responder(HttpServletResponse response, Object resultado) throws IOException {
        response.setContentType("application/json");
        response.getWriter().write(Json.GSON.toJson(resultado));
    }

    protected static String caminho(HttpServletRequest request) {
        String path = request.getPathInfo();
        return path == null || path.equals("/") ? "" : path;
    }

    protected static JsonObject corpo(HttpServletRequest request, String... campos) throws IOException {
        return corpo(request, Set.of(campos), Set.of());
    }

    protected static JsonObject corpo(HttpServletRequest request, Set<String> obrigatorios,
                                      Set<String> opcionais) throws IOException {
        String contentType = request.getContentType();
        if (contentType == null || !contentType.split(";", 2)[0].trim().equalsIgnoreCase("application/json")) {
            throw new RegraNegocioException(415, "FORMATO_INVALIDO", "Envie o corpo como application/json.");
        }
        char[] dados = new char[8193];
        int tamanho = 0;
        var reader = request.getReader();
        while (tamanho < dados.length) {
            int lidos = reader.read(dados, tamanho, dados.length - tamanho);
            if (lidos < 0) break;
            tamanho += lidos;
        }
        if (tamanho > 8192) throw new RegraNegocioException(413, "CORPO_MUITO_GRANDE", "Corpo da requisição acima do limite.");
        JsonObject objeto;
        try { objeto = Json.GSON.fromJson(new String(dados, 0, tamanho), JsonObject.class); }
        catch (JsonParseException exception) { throw invalido("JSON inválido."); }
        if (objeto == null || !objeto.keySet().containsAll(obrigatorios)
                || objeto.keySet().stream().anyMatch(campo -> !obrigatorios.contains(campo) && !opcionais.contains(campo))) {
            throw invalido("Informe exatamente os campos: " + String.join(", ", obrigatorios) + ".");
        }
        return objeto;
    }

    protected static BigDecimal decimal(JsonObject corpo, String campo) {
        var valor = corpo.get(campo);
        if (valor == null || !valor.isJsonPrimitive() || !valor.getAsJsonPrimitive().isNumber()) {
            throw invalido("O campo " + campo + " deve ser numérico.");
        }
        try { return valor.getAsBigDecimal(); }
        catch (NumberFormatException exception) { throw invalido("Número inválido."); }
    }

    protected static int inteiro(JsonObject corpo, String campo) {
        try { return decimal(corpo, campo).intValueExact(); }
        catch (ArithmeticException exception) { throw invalido("O campo " + campo + " deve ser um inteiro válido."); }
    }

    protected static long identificador(JsonObject corpo, String campo) {
        try {
            long id = decimal(corpo, campo).longValueExact();
            RegraNegocioException.exigir(id > 0, "Identificador inválido.");
            return id;
        } catch (ArithmeticException exception) { throw invalido("Identificador inválido."); }
    }

    protected static long identificador(String valor) {
        try {
            long id = Long.parseLong(valor);
            RegraNegocioException.exigir(id > 0, "Identificador inválido.");
            return id;
        } catch (NumberFormatException exception) { throw invalido("Identificador inválido."); }
    }

    protected static UUID chave(HttpServletRequest request) {
        String valor = request.getHeader("Idempotency-Key");
        try {
            UUID chave = UUID.fromString(valor == null ? "" : valor);
            if (!chave.toString().equalsIgnoreCase(valor)) throw new IllegalArgumentException();
            return chave;
        } catch (IllegalArgumentException exception) { throw invalido("Informe Idempotency-Key como UUID."); }
    }

    protected static RegraNegocioException invalido(String mensagem) {
        return new RegraNegocioException(400, "PARAMETROS_INVALIDOS", mensagem);
    }

    protected static void naoEncontrado() {
        throw new RegraNegocioException(404, "ROTA_NAO_ENCONTRADA", "Rota não encontrada.");
    }
}
