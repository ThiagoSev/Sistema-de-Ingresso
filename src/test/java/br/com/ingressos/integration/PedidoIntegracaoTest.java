package br.com.ingressos.integration;

import br.com.ingressos.model.Pedido;
import br.com.ingressos.service.CarrinhoService;
import br.com.ingressos.service.ExpiracaoService;
import br.com.ingressos.service.PagamentoService;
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
    private PagamentoService pagamentos() { return new PagamentoService(this::abrir); }

    private Pedido criar(long tipoId, int quantidade) throws Exception {
        var resultado = carrinho().adicionarAoCarrinho(1, tipoId, quantidade, UUID.randomUUID());
        return pedidos().finalizar(1, resultado.totalCarrinho(), 1, UUID.randomUUID());
    }

    @Test
    void finalizarMantemReservaEImpedeEditarItensDoPedido() throws Exception {
        Pedido pedido = criar(1, 1);
        assertEquals(1, pedido.status());
        assertTrue(pedido.pagamentoSimulado());
        assertTrue(pedido.ingressos().isEmpty());
        assertTrue(carrinho().consultar(1).itens().isEmpty());
        assertEquals(1, numero("SELECT COUNT(*) FROM reserva WHERE status = 1"));
        assertEquals("RESERVA_EM_PEDIDO", assertThrows(RegraNegocioException.class,
                () -> carrinho().adicionarAoCarrinho(1, 1, 1, UUID.randomUUID())).getCodigo());
        assertThrows(RegraNegocioException.class, () -> carrinho().remover(1, pedido.itens().get(0).reservaId()));
        assertThrows(RegraNegocioException.class, () -> carrinho().adicionarAoCarrinho(2, 1, 1, UUID.randomUUID()));
    }

    @Test
    void finalizarComMesmaChaveNaoCriaOutroPedido() throws Exception {
        carrinho().adicionarAoCarrinho(1, 2, 2, UUID.randomUUID());
        UUID chave = UUID.randomUUID();
        Pedido a = pedidos().finalizar(1, new BigDecimal("25.00"), 1, chave);
        Pedido b = pedidos().finalizar(1, new BigDecimal("25.0"), 1, chave);
        assertEquals(a, b);
        assertEquals(1, numero("SELECT COUNT(*) FROM pedido"));
        assertEquals(1, numero("SELECT COUNT(*) FROM pagamento"));
    }

    @Test
    void confirmacoesConcorrentesEmitemUmaUnicaVez() throws Exception {
        Pedido pedido = criar(2, 2);
        var executor = Executors.newFixedThreadPool(2);
        var largada = new CountDownLatch(1);
        try {
            var a = executor.submit(() -> { largada.await(); return pagamentos().simular(1, pedido.pedidoId(), true); });
            var b = executor.submit(() -> { largada.await(); return pagamentos().simular(1, pedido.pedidoId(), true); });
            largada.countDown();
            Pedido pago = a.get(15, TimeUnit.SECONDS);
            assertEquals(pago, b.get(15, TimeUnit.SECONDS));
            assertEquals(2, pago.status());
            assertEquals(2, pago.ingressos().size());
            assertEquals(2, numero("SELECT COUNT(DISTINCT codigo) FROM ingresso"));
            assertEquals(1, numero("SELECT COUNT(*) FROM notificacao_pagamento"));
            assertEquals(2, numero("SELECT status FROM reserva"));
        } finally { executor.shutdownNow(); }
    }

    @Test
    void ingressoEmitidoContinuaOcupandoEstoqueAposReservaConcluida() throws Exception {
        Pedido pedido = criar(1, 1);
        pagamentos().simular(1, pedido.pedidoId(), true);
        assertEquals("ESTOQUE_INSUFICIENTE", assertThrows(RegraNegocioException.class,
                () -> carrinho().adicionarAoCarrinho(2, 1, 1, UUID.randomUUID())).getCodigo());
        assertThrows(RegraNegocioException.class, () -> pedidos().cancelar(1, pedido.pedidoId()));
    }

    @Test
    void recusaLiberaEstoqueSemEmitirIngresso() throws Exception {
        Pedido pedido = criar(1, 1);
        Pedido recusado = pagamentos().simular(1, pedido.pedidoId(), false);
        assertEquals(3, recusado.status());
        assertEquals(3, recusado.pagamento().status());
        assertTrue(recusado.ingressos().isEmpty());
        assertEquals(recusado, pagamentos().simular(1, pedido.pedidoId(), false));
        assertDoesNotThrow(() -> carrinho().adicionarAoCarrinho(2, 1, 1, UUID.randomUUID()));
    }

    @Test
    void cancelamentoLiberaEstoqueEProtegePropriedadeDoPedido() throws Exception {
        Pedido pedido = criar(1, 1);
        assertEquals(404, assertThrows(RegraNegocioException.class,
                () -> pedidos().consultar(2, pedido.pedidoId())).getStatusHttp());
        assertThrows(RegraNegocioException.class, () -> pagamentos().simular(2, pedido.pedidoId(), true));
        assertThrows(RegraNegocioException.class, () -> pedidos().cancelar(2, pedido.pedidoId()));
        assertEquals(3, pedidos().cancelar(1, pedido.pedidoId()).status());
        assertEquals(4, numero("SELECT status FROM pagamento"));
        assertDoesNotThrow(() -> carrinho().adicionarAoCarrinho(2, 1, 1, UUID.randomUUID()));
    }

    @Test
    void pagamentoAposExpiracaoNaoEmiteIngresso() throws Exception {
        Pedido pedido = criar(1, 1);
        executar("UPDATE pedido SET data_hora = clock_timestamp() - INTERVAL '20 minutes', "
                + "data_hora_expiracao = clock_timestamp() - INTERVAL '5 minutes'; "
                + "UPDATE reserva SET data_hora_criacao = clock_timestamp() - INTERVAL '20 minutes', "
                + "data_hora_expiracao = clock_timestamp() - INTERVAL '5 minutes'");
        assertThrows(RegraNegocioException.class, () -> pagamentos().simular(1, pedido.pedidoId(), true));
        assertEquals(0, numero("SELECT COUNT(*) FROM ingresso"));
        new ExpiracaoService(this::abrir).executarLote();
        assertEquals(4, pedidos().consultar(1, pedido.pedidoId()).status());
        assertEquals(4, numero("SELECT status FROM pagamento"));
        assertDoesNotThrow(() -> carrinho().adicionarAoCarrinho(2, 1, 1, UUID.randomUUID()));
    }

    @Test
    void alteracaoDePrecoExigeConfirmarNovoTotalEPreservaPrecoDoPedido() throws Exception {
        carrinho().adicionarAoCarrinho(1, 2, 2, UUID.randomUUID());
        executar("UPDATE tipo_ingresso SET preco = 15 WHERE id = 2");
        assertEquals("TOTAL_ALTERADO", assertThrows(RegraNegocioException.class,
                () -> pedidos().finalizar(1, new BigDecimal("25.00"), 1, UUID.randomUUID())).getCodigo());
        assertEquals(0, numero("SELECT COUNT(*) FROM pedido"));
        Pedido pedido = pedidos().finalizar(1, new BigDecimal("30.00"), 1, UUID.randomUUID());
        executar("UPDATE tipo_ingresso SET preco = 99 WHERE id = 2");
        Pedido pago = pagamentos().simular(1, pedido.pedidoId(), true);
        assertEquals(new BigDecimal("30.00"), pago.valorTotal());
        assertEquals(new BigDecimal("15.00"), pago.itens().get(0).precoUnitario());
    }

    @Test
    void falhaNaEmissaoFazRollbackDoPagamentoEDosIngressos() throws Exception {
        Pedido pedido = criar(2, 2);
        executar("ALTER TABLE ingresso ADD CONSTRAINT teste_falha_emissao CHECK (numero_item < 2)");
        try {
            assertThrows(SQLException.class, () -> pagamentos().simular(1, pedido.pedidoId(), true));
            assertEquals(0, numero("SELECT COUNT(*) FROM ingresso"));
            assertEquals(0, numero("SELECT COUNT(*) FROM notificacao_pagamento"));
            assertEquals(1, numero("SELECT status FROM pagamento"));
            assertEquals(1, numero("SELECT status FROM pedido"));
            assertEquals(1, numero("SELECT status FROM reserva"));
        } finally { executar("ALTER TABLE ingresso DROP CONSTRAINT teste_falha_emissao"); }
    }

    @Test
    void pedidoComVariosTiposUsaPrimeiroPrazoDeExpiracao() throws Exception {
        var a = carrinho().adicionarAoCarrinho(1, 1, 1, UUID.randomUUID());
        carrinho().adicionarAoCarrinho(1, 2, 2, UUID.randomUUID());
        Pedido pedido = pedidos().finalizar(1, new BigDecimal("35.00"), 1, UUID.randomUUID());
        assertEquals(a.expiraEm(), pedido.expiraEm());
        assertEquals(1, numero("SELECT COUNT(DISTINCT data_hora_expiracao) FROM reserva"));
        assertEquals(3, pagamentos().simular(1, pedido.pedidoId(), true).ingressos().size());
    }
}
