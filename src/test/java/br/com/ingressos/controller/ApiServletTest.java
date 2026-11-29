package br.com.ingressos.controller;

import br.com.ingressos.service.CarrinhoService;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

class ApiServletTest {
    @Test
    void finalizacaoAceitaContratoAtualEFormaDePagamentoLegadaSemUsaLa() throws Exception {
        var servlet = new PedidoServlet(new br.com.ingressos.service.PedidoService() {
            @Override public br.com.ingressos.model.Pedido finalizar(long usuarioId,
                    java.math.BigDecimal total, java.util.UUID chave) {
                assertEquals(1, usuarioId);
                assertEquals(0, new java.math.BigDecimal("25").compareTo(total));
                assertNotNull(chave);
                return new br.com.ingressos.model.Pedido(1, 2, total, java.time.Instant.now(),
                        java.util.List.of(), java.util.List.of(), null, false, null);
            }
        });
        for (String corpo : new String[]{"{\"totalEsperado\":25}",
                "{\"totalEsperado\":25,\"formaPagamento\":1}"}) {
            var troca = new HttpTroca("POST", "", corpo, true, true);
            troca.chamar(servlet);
            assertEquals(200, troca.status);
            assertTrue(troca.texto.toString().contains("\"status\":2"));
            assertTrue(troca.texto.toString().contains("\"pagamentoSimulado\":false"));
        }
    }

    @Test
    void compatibilidadeDoPedidoNaoAceitaCamposArbitrariosNemTotalAusente() throws Exception {
        for (String corpo : new String[]{"{\"formaPagamento\":1}",
                "{\"totalEsperado\":25,\"usuarioId\":2}",
                "{\"totalEsperado\":25,\"formaPagamento\":1,\"status\":2}"}) {
            var troca = new HttpTroca("POST", "", corpo, true, true);
            troca.chamar(new PedidoServlet());
            assertEquals(400, troca.status);
        }
    }

    @Test
    void rotasDePagamentoSimuladoEQrNaoEstaoDisponiveis() throws Exception {
        var servlet = new PedidoServlet();
        var pagamento = new HttpTroca("POST", "/1/pagamento-simulado", "{\"resultado\":\"APROVADO\"}", true, true);
        pagamento.chamar(servlet);
        assertEquals(404, pagamento.status);
        var qr = new HttpTroca("GET", "/1/qrcode", "", true, false);
        qr.chamar(servlet);
        assertEquals(404, qr.status);
    }

    private CarrinhoServlet semBanco() {
        return new CarrinhoServlet(new CarrinhoService(() -> {
            throw new AssertionError("A requisição inválida não deve acessar o banco.");
        }, Duration.ofMinutes(15)));
    }

    @Test
    void alteracoesDoCarrinhoContinuamExigindoConta() throws Exception {
        var troca = new HttpTroca("POST", "/itens", "{}", false, false);
        troca.chamar(semBanco());
        assertEquals(401, troca.status);
        assertTrue(troca.texto.toString().contains("NAO_AUTENTICADO"));
    }

    @Test
    void visitanteConsultaCarrinhoVazioSemLoginNemBanco() throws Exception {
        for (String caminho : new String[]{null, "", "/"}) {
            var troca = new HttpTroca("GET", caminho, "", false, false);
            troca.chamar(semBanco());
            assertEquals(200, troca.status);
            var dados = br.com.ingressos.util.Json.GSON.fromJson(troca.texto.toString(), com.google.gson.JsonObject.class);
            assertTrue(dados.getAsJsonArray("itens").isEmpty());
            assertEquals(0, dados.get("total").getAsBigDecimal().signum());
            assertFalse(troca.sessao.containsKey(SessaoHttp.USUARIO_ID));
            assertEquals("no-store", troca.respostaHeaders.get("Cache-Control"));
        }
    }

    @Test
    void visitanteRecebeTokenProprioDaSessaoSemLogin() throws Exception {
        var primeira = new HttpTroca("GET", "/csrf", "", false, false);
        var segunda = new HttpTroca("GET", "/csrf", "", false, false);
        primeira.chamar(semBanco());
        segunda.chamar(semBanco());
        assertEquals(200, primeira.status);
        assertEquals(200, segunda.status);
        assertTrue(primeira.texto.toString().contains(SessaoHttp.token(primeira.request)));
        assertNotEquals(SessaoHttp.token(primeira.request), SessaoHttp.token(segunda.request));
        assertFalse(primeira.sessao.containsKey(SessaoHttp.USUARIO_ID));
    }

    @Test
    void sessaoAnonimaNaoLiberaPedidosNemAlteracoes() throws Exception {
        for (String metodo : new String[]{"POST", "PUT", "DELETE"}) {
            var troca = new HttpTroca(metodo, "/itens/1", "{}", false, false);
            troca.headers.put("X-CSRF-Token", SessaoHttp.token(troca.request));
            troca.chamar(semBanco());
            assertEquals(401, troca.status);
        }
        var pedido = new HttpTroca("GET", "", "", false, false);
        pedido.headers.put("X-CSRF-Token", SessaoHttp.token(pedido.request));
        pedido.chamar(new PedidoServlet());
        assertEquals(401, pedido.status);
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
