package br.com.ingressos.controller;

import br.com.ingressos.service.CarrinhoService;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class ApiServletTest {
    private CarrinhoServlet semBanco() {
        return new CarrinhoServlet(new CarrinhoService(() -> {
            throw new AssertionError("A requisição inválida não deve acessar o banco.");
        }, Duration.ofMinutes(15)));
    }

    @Test
    void requerLoginAntesDeQualquerOperacao() throws Exception {
        var troca = new HttpTroca("POST", "/itens", "{}", false, false);
        troca.chamar(semBanco());
        assertEquals(401, troca.status);
        assertTrue(troca.texto.toString().contains("NAO_AUTENTICADO"));
    }

    @Test
    void recusaCsrfAusenteEIncorreto() throws Exception {
        for (String token : new String[]{null, "incorreto"}) {
            var troca = new HttpTroca("POST", "/itens", "{}", true, false);
            if (token != null) troca.headers.put("X-CSRF-Token", token);
            troca.chamar(semBanco());
            assertEquals(403, troca.status);
        }
    }

    @Test
    void consultaTokenSemPrecisarDeBanco() throws Exception {
        var troca = new HttpTroca("GET", "/csrf", "", true, false);
        troca.chamar(semBanco());
        assertEquals(200, troca.status);
        assertTrue(troca.texto.toString().contains(SessaoHttp.token(troca.request)));
        assertEquals("no-store", troca.respostaHeaders.get("Cache-Control"));
    }

    @Test
    void recusaJsonInvalidoCamposExtrasETiposIncorretos() throws Exception {
        for (String corpo : new String[]{"{", "null", "[]", "{}",
                "{\"tipoIngressoId\":1,\"quantidade\":1,\"usuarioId\":2}",
                "{\"tipoIngressoId\":1,\"quantidade\":1.5}",
                "{\"tipoIngressoId\":1,\"quantidade\":\"1\"}",
                "{\"tipoIngressoId\":null,\"quantidade\":1}"}) {
            var troca = new HttpTroca("POST", "/itens", corpo, true, true);
            troca.chamar(semBanco());
            assertEquals(400, troca.status, corpo);
        }
    }

    @Test
    void limitaCorpoETipoDeConteudo() throws Exception {
        var grande = new HttpTroca("POST", "/itens", " ".repeat(8193), true, true);
        grande.chamar(semBanco());
        assertEquals(413, grande.status);
        var formato = new HttpTroca("POST", "/itens", "{}", true, true);
        formato.contentType = "text/plain";
        formato.chamar(semBanco());
        assertEquals(415, formato.status);
    }

    @Test
    void exigeChaveUuidCanonica() throws Exception {
        for (String chave : new String[]{null, "invalida", "1-1-1-1-1"}) {
            var troca = new HttpTroca("POST", "/itens", "{\"tipoIngressoId\":1,\"quantidade\":1}", true, true);
            troca.headers.remove("Idempotency-Key");
            if (chave != null) troca.headers.put("Idempotency-Key", chave);
            troca.chamar(semBanco());
            assertEquals(400, troca.status);
        }
    }
}
