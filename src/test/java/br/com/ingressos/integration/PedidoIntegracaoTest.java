package br.com.ingressos.integration;

import br.com.ingressos.model.Pedido;
import br.com.ingressos.service.CarrinhoService;
import br.com.ingressos.service.ExpiracaoService;
import br.com.ingressos.service.PedidoService;
import br.com.ingressos.service.RegraNegocioException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
class PedidoIntegracaoTest extends BancoIntegracao {
    private CarrinhoService carrinho() { return new CarrinhoService(this::abrir, Duration.ofMinutes(15)); }
    private PedidoService pedidos() { return new PedidoService(this::abrir); }

    private Pedido criar(long tipoId, int quantidade) throws Exception {
        var resultado = carrinho().adicionarAoCarrinho(1, tipoId, quantidade, UUID.randomUUID());
        return pedidos().finalizar(1, resultado.totalCarrinho(), UUID.randomUUID());
    }

    @Test
    void finalizarConcluiPedidoEEmiteIngressosSemPagamento() throws Exception {
        Pedido pedido = criar(1, 1);
        assertEquals(2, pedido.status());
        assertFalse(pedido.pagamentoSimulado());
        assertNull(pedido.pagamento());
        assertNull(pedido.qrCodeConteudo());
        assertEquals(1, pedido.ingressos().size());
        assertTrue(carrinho().consultar(1).itens().isEmpty());
        assertEquals(2, numero("SELECT status FROM reserva"));
        assertEquals(0, numero("SELECT COUNT(*) FROM pagamento"));
        assertEquals(0, numero("SELECT COUNT(*) FROM notificacao_pagamento"));
        assertEquals(1, numero("SELECT COUNT(*) FROM ingresso WHERE id_dono = 1"));
        assertThrows(RegraNegocioException.class, () -> carrinho().remover(1, pedido.itens().get(0).reservaId()));
    }

    @Test
    void finalizarComMesmaChaveNaoCriaOutroPedidoNemIngresso() throws Exception {
        carrinho().adicionarAoCarrinho(1, 2, 2, UUID.randomUUID());
        UUID chave = UUID.randomUUID();
        Pedido a = pedidos().finalizar(1, new BigDecimal("25.00"), chave);
        Pedido b = pedidos().finalizar(1, new BigDecimal("25.0"), chave);
        assertEquals(a, b);
        assertEquals(1, numero("SELECT COUNT(*) FROM pedido"));
        assertEquals(2, numero("SELECT COUNT(*) FROM ingresso"));
        assertEquals(0, numero("SELECT COUNT(*) FROM pagamento"));
        assertEquals("CHAVE_REUTILIZADA", assertThrows(RegraNegocioException.class,
                () -> pedidos().finalizar(1, new BigDecimal("12.50"), chave)).getCodigo());
    }

    @Test
    void finalizacoesConcorrentesEmitemUmaUnicaVez() throws Exception {
        carrinho().adicionarAoCarrinho(1, 2, 2, UUID.randomUUID());
        UUID chave = UUID.randomUUID();
        var executor = Executors.newFixedThreadPool(2);
        var largada = new CountDownLatch(1);
        try {
            var a = executor.submit(() -> { largada.await(); return pedidos().finalizar(1, new BigDecimal("25.00"), chave); });
            var b = executor.submit(() -> { largada.await(); return pedidos().finalizar(1, new BigDecimal("25.00"), chave); });
            largada.countDown();
            Pedido concluido = a.get(15, TimeUnit.SECONDS);
            assertEquals(concluido, b.get(15, TimeUnit.SECONDS));
            assertEquals(2, concluido.ingressos().size());
            assertEquals(2, numero("SELECT COUNT(DISTINCT codigo) FROM ingresso"));
            assertEquals(1, numero("SELECT COUNT(*) FROM pedido"));
        } finally { executor.shutdownNow(); }
    }

    @Test
    void ingressoEmitidoContinuaOcupandoEstoqueAposReservaConcluida() throws Exception {
        Pedido pedido = criar(1, 1);
        assertEquals("ESTOQUE_INSUFICIENTE", assertThrows(RegraNegocioException.class,
                () -> carrinho().adicionarAoCarrinho(2, 1, 1, UUID.randomUUID())).getCodigo());
        assertEquals("PEDIDO_CONCLUIDO", assertThrows(RegraNegocioException.class,
                () -> pedidos().cancelar(1, pedido.pedidoId())).getCodigo());
    }

    @Test
    void reservaConcluidaPermiteNovaCompraComEstoqueRestante() throws Exception {
        Pedido primeiro = criar(2, 2);
        Pedido segundo = criar(2, 1);
        assertNotEquals(primeiro.pedidoId(), segundo.pedidoId());
        assertEquals(3, numero("SELECT COUNT(*) FROM ingresso"));
        assertEquals(2, numero("SELECT COUNT(*) FROM reserva WHERE status = 2"));
    }

    @Test
    void protegePropriedadeDoPedido() throws Exception {
        Pedido pedido = criar(1, 1);
        assertEquals(404, assertThrows(RegraNegocioException.class,
                () -> pedidos().consultar(2, pedido.pedidoId())).getStatusHttp());
        assertEquals(404, assertThrows(RegraNegocioException.class,
                () -> pedidos().cancelar(2, pedido.pedidoId())).getStatusHttp());
    }

    @Test
    void reservaExpiradaNaoCriaPedidoNemEmiteIngresso() throws Exception {
        carrinho().adicionarAoCarrinho(1, 1, 1, UUID.randomUUID());
        executar("UPDATE reserva SET data_hora_criacao = clock_timestamp() - INTERVAL '20 minutes', "
                + "data_hora_expiracao = clock_timestamp() - INTERVAL '5 minutes'");
        assertThrows(RegraNegocioException.class,
                () -> pedidos().finalizar(1, new BigDecimal("10.00"), UUID.randomUUID()));
        assertEquals(0, numero("SELECT COUNT(*) FROM ingresso"));
        assertEquals(0, numero("SELECT COUNT(*) FROM pedido"));
        new ExpiracaoService(this::abrir).executarLote();
        assertDoesNotThrow(() -> carrinho().adicionarAoCarrinho(2, 1, 1, UUID.randomUUID()));
    }

    @Test
    void alteracaoDePrecoExigeConfirmarNovoTotalEPreservaPrecoDoPedido() throws Exception {
        carrinho().adicionarAoCarrinho(1, 2, 2, UUID.randomUUID());
        executar("UPDATE tipo_ingresso SET preco = 15 WHERE id = 2");
        assertEquals("TOTAL_ALTERADO", assertThrows(RegraNegocioException.class,
                () -> pedidos().finalizar(1, new BigDecimal("25.00"), UUID.randomUUID())).getCodigo());
        assertEquals(0, numero("SELECT COUNT(*) FROM pedido"));
        Pedido pedido = pedidos().finalizar(1, new BigDecimal("30.00"), UUID.randomUUID());
        executar("UPDATE tipo_ingresso SET preco = 99 WHERE id = 2");
        Pedido concluido = pedidos().consultar(1, pedido.pedidoId());
        assertEquals(new BigDecimal("30.00"), concluido.valorTotal());
        assertEquals(new BigDecimal("15.00"), concluido.itens().get(0).precoUnitario());
    }

    @Test
    void falhaNaEmissaoFazRollbackDoPedidoEPreservaCarrinhoParaRepeticao() throws Exception {
        carrinho().adicionarAoCarrinho(1, 2, 2, UUID.randomUUID());
        UUID chave = UUID.randomUUID();
        executar("ALTER TABLE ingresso ADD CONSTRAINT teste_falha_emissao CHECK (numero_item < 2)");
        try {
            assertThrows(SQLException.class, () -> pedidos().finalizar(1, new BigDecimal("25.00"), chave));
            assertEquals(0, numero("SELECT COUNT(*) FROM ingresso"));
            assertEquals(0, numero("SELECT COUNT(*) FROM pedido"));
            assertEquals(0, numero("SELECT COUNT(*) FROM item_pedido"));
            assertEquals(0, numero("SELECT COUNT(*) FROM operacao_idempotente WHERE operacao = 'FINALIZAR_PEDIDO'"));
            assertEquals(1, numero("SELECT status FROM reserva"));
            assertEquals(1, carrinho().consultar(1).itens().size());
        } finally { executar("ALTER TABLE ingresso DROP CONSTRAINT teste_falha_emissao"); }
        assertEquals(2, pedidos().finalizar(1, new BigDecimal("25.00"), chave).ingressos().size());
    }

    @Test
    void pedidoComVariosTiposEmiteTodosOsIngressos() throws Exception {
        var a = carrinho().adicionarAoCarrinho(1, 1, 1, UUID.randomUUID());
        carrinho().adicionarAoCarrinho(1, 2, 2, UUID.randomUUID());
        Pedido pedido = pedidos().finalizar(1, new BigDecimal("35.00"), UUID.randomUUID());
        assertEquals(a.expiraEm(), pedido.expiraEm());
        assertEquals(3, pedido.ingressos().size());
        assertEquals(2, numero("SELECT COUNT(*) FROM reserva WHERE status = 2"));
    }

    @Test
    void pedidoConcluidoNaoExpiraNemLiberaEstoque() throws Exception {
        Pedido pedido = criar(1, 1);
        executar("UPDATE pedido SET data_hora = clock_timestamp() - INTERVAL '20 minutes', "
                + "data_hora_expiracao = clock_timestamp() - INTERVAL '5 minutes'; "
                + "UPDATE reserva SET data_hora_criacao = clock_timestamp() - INTERVAL '20 minutes', "
                + "data_hora_expiracao = clock_timestamp() - INTERVAL '5 minutes'");
        new ExpiracaoService(this::abrir).executarLote();
        assertEquals(2, pedidos().consultar(1, pedido.pedidoId()).status());
        assertEquals(1, numero("SELECT COUNT(*) FROM ingresso"));
        assertThrows(RegraNegocioException.class, () -> carrinho().adicionarAoCarrinho(2, 1, 1, UUID.randomUUID()));
    }
}
