package br.com.ingressos.controller;

import br.com.ingressos.integration.BancoIntegracao;
import br.com.ingressos.service.CarrinhoService;
import br.com.ingressos.service.PedidoService;
import br.com.ingressos.util.Json;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
class ApiIntegracaoTest extends BancoIntegracao {
    @Test
    void rotasExecutamCicloDeCompraComIdentidadeDaSessao() throws Exception {
        var carrinho = new CarrinhoServlet(new CarrinhoService(this::abrir, Duration.ofMinutes(15)));
        var pedidos = new PedidoServlet(new PedidoService(this::abrir));
        var adicionar = new HttpTroca("POST", "/itens", "{\"tipoIngressoId\":2,\"quantidade\":2}", true, true);
        adicionar.chamar(carrinho);
        assertEquals(200, adicionar.status);
        assertEquals(25, Json.GSON.fromJson(adicionar.texto.toString(), com.google.gson.JsonObject.class).get("totalCarrinho").getAsInt());
        var finalizar = new HttpTroca("POST", "", "{\"totalEsperado\":25}", true, true);
        finalizar.chamar(pedidos);
        assertEquals(200, finalizar.status);
        var pedido = Json.GSON.fromJson(finalizar.texto.toString(), com.google.gson.JsonObject.class);
        assertEquals(2, pedido.get("status").getAsInt());
        assertEquals(2, pedido.getAsJsonArray("ingressos").size());
        assertFalse(pedido.get("pagamentoSimulado").getAsBoolean());
        assertEquals(2, numero("SELECT COUNT(*) FROM ingresso"));
        assertEquals(0, numero("SELECT COUNT(*) FROM pagamento"));
        assertEquals(1, numero("SELECT COUNT(*) FROM pedido WHERE id_usuario = 1 AND status = 2"));
    }

    @Test
    void indisponibilidadeDoBancoRetornaErroSemExporDetalhes() throws Exception {
        var servlet = new CarrinhoServlet(new CarrinhoService(() -> {
            throw new java.sql.SQLException("detalhe-privado-do-banco");
        }, Duration.ofMinutes(15)));
        var troca = new HttpTroca("GET", "", "", true, false);
        troca.chamar(servlet);
        assertEquals(503, troca.status);
        assertFalse(troca.texto.toString().contains("detalhe-privado"));
    }
}
