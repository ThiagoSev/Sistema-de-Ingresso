package br.com.ingressos.integration;

import br.com.ingressos.model.ResultadoAdicionarCarrinho;
import br.com.ingressos.service.CarrinhoService;
import br.com.ingressos.service.RegraNegocioException;
import br.com.ingressos.service.ExpiracaoService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
class CarrinhoIntegracaoTest extends BancoIntegracao {
    private CarrinhoService servico() { return new CarrinhoService(this::abrir, Duration.ofMinutes(15)); }

    @Test
    void somenteUmaCompraConsegueReservarUltimoIngresso() throws Exception {
        var executor = Executors.newFixedThreadPool(2);
        var largada = new CountDownLatch(1);
        try {
            var a = executor.submit(() -> tentarReservar(1, largada));
            var b = executor.submit(() -> tentarReservar(2, largada));
            largada.countDown();
            assertEquals(1, a.get(15, TimeUnit.SECONDS) + b.get(15, TimeUnit.SECONDS));
            assertEquals(1, numero("SELECT SUM(quantidade) FROM reserva WHERE status = 1"));
        } finally { executor.shutdownNow(); }
    }

    private int tentarReservar(long usuario, CountDownLatch largada) throws Exception {
        largada.await();
        try {
            servico().adicionarAoCarrinho(usuario, 1, 1, UUID.randomUUID());
            return 1;
        } catch (RegraNegocioException exception) {
            assertEquals("ESTOQUE_INSUFICIENTE", exception.getCodigo());
            return 0;
        }
    }

    @Test
    void repeticaoConcorrenteRetornaMesmaRespostaSemSomarQuantidade() throws Exception {
        UUID chave = UUID.randomUUID();
        var executor = Executors.newFixedThreadPool(2);
        var largada = new CountDownLatch(1);
        try {
            var a = executor.submit(() -> { largada.await(); return servico().adicionarAoCarrinho(1, 2, 2, chave); });
            var b = executor.submit(() -> { largada.await(); return servico().adicionarAoCarrinho(1, 2, 2, chave); });
            largada.countDown();
            assertEquals(a.get(15, TimeUnit.SECONDS), b.get(15, TimeUnit.SECONDS));
            assertEquals(2, numero("SELECT SUM(quantidade) FROM reserva"));
            assertEquals(1, numero("SELECT COUNT(*) FROM operacao_idempotente"));
        } finally { executor.shutdownNow(); }
    }

    @Test
    void adicionaNovamenteSemRenovarPrazoECalculaTotalNoServidor() throws Exception {
        ResultadoAdicionarCarrinho a = servico().adicionarAoCarrinho(1, 2, 2, UUID.randomUUID());
        ResultadoAdicionarCarrinho b = servico().adicionarAoCarrinho(1, 2, 1, UUID.randomUUID());
        assertEquals(a.reservaId(), b.reservaId());
        assertEquals(a.expiraEm(), b.expiraEm());
        assertEquals(3, b.quantidadeReservada());
        assertEquals(new BigDecimal("37.50"), b.totalCarrinho());
        assertTrue(servico().consultar(2).itens().isEmpty());
    }

    @Test
    void recusaMesmaChaveComOutroPayload() throws Exception {
        UUID chave = UUID.randomUUID();
        servico().adicionarAoCarrinho(1, 2, 1, chave);
        var error = assertThrows(RegraNegocioException.class,
                () -> servico().adicionarAoCarrinho(1, 2, 2, chave));
        assertEquals("CHAVE_REUTILIZADA", error.getCodigo());
        assertEquals(1, numero("SELECT SUM(quantidade) FROM reserva"));
    }

    @Test
    void estoqueInsuficienteFazRollbackSemGuardarSucesso() {
        assertThrows(RegraNegocioException.class, () -> servico().adicionarAoCarrinho(1, 1, 2, UUID.randomUUID()));
        assertDoesNotThrow(() -> {
            assertEquals(0, numero("SELECT COUNT(*) FROM reserva"));
            assertEquals(0, numero("SELECT COUNT(*) FROM operacao_idempotente"));
        });
    }

    @Test
    void rejeitaEventoCanceladoQuantidadeInvalidaETipoInexistente() throws Exception {
        executar("UPDATE evento SET status = 3");
        assertEquals("EVENTO_INDISPONIVEL", assertThrows(RegraNegocioException.class,
                () -> servico().adicionarAoCarrinho(1, 2, 1, UUID.randomUUID())).getCodigo());
        assertEquals(400, assertThrows(RegraNegocioException.class,
                () -> servico().adicionarAoCarrinho(1, 2, 0, UUID.randomUUID())).getStatusHttp());
        assertEquals(404, assertThrows(RegraNegocioException.class,
                () -> servico().adicionarAoCarrinho(1, 999, 1, UUID.randomUUID())).getStatusHttp());
    }

    @Test
    void removerLiberaEstoqueERecusaReservaDeOutroUsuario() throws Exception {
        var item = servico().adicionarAoCarrinho(1, 1, 1, UUID.randomUUID());
        assertEquals(404, assertThrows(RegraNegocioException.class,
                () -> servico().remover(2, item.reservaId())).getStatusHttp());
        servico().remover(1, item.reservaId());
        servico().remover(1, item.reservaId());
        assertDoesNotThrow(() -> servico().adicionarAoCarrinho(2, 1, 1, UUID.randomUUID()));
        assertEquals(1, numero("SELECT SUM(quantidade) FROM reserva WHERE status = 1"));
    }

    @Test
    void alteracaoUsaQuantidadeAbsolutaEPreservaPrazo() throws Exception {
        var item = servico().adicionarAoCarrinho(1, 2, 2, UUID.randomUUID());
        var alterado = servico().alterarQuantidade(1, item.reservaId(), 4);
        assertEquals(new BigDecimal("50.00"), alterado.total());
        assertEquals(item.expiraEm(), alterado.itens().get(0).expiraEm());
        assertEquals(4, servico().alterarQuantidade(1, item.reservaId(), 4).itens().get(0).quantidade());
        assertEquals(404, assertThrows(RegraNegocioException.class,
                () -> servico().alterarQuantidade(2, item.reservaId(), 1)).getStatusHttp());
    }

    @Test
    void reservaVencidaNaoBloqueiaEstoqueMesmoSemRotinaPeriodica() throws Exception {
        servico().adicionarAoCarrinho(1, 1, 1, UUID.randomUUID());
        executar("UPDATE reserva SET data_hora_criacao = clock_timestamp() - INTERVAL '20 minutes', "
                + "data_hora_expiracao = clock_timestamp() - INTERVAL '5 minutes'");
        assertDoesNotThrow(() -> servico().adicionarAoCarrinho(2, 1, 1, UUID.randomUUID()));
        assertEquals(1, new ExpiracaoService(this::abrir).executarLote());
        assertEquals(1, numero("SELECT COUNT(*) FROM reserva WHERE status = 3"));
        assertTrue(servico().consultar(1).itens().isEmpty());
    }

    @Test
    void aumentoSemEstoquePreservaQuantidadeAnterior() throws Exception {
        var item = servico().adicionarAoCarrinho(1, 1, 1, UUID.randomUUID());
        assertEquals("ESTOQUE_INSUFICIENTE", assertThrows(RegraNegocioException.class,
                () -> servico().alterarQuantidade(1, item.reservaId(), 2)).getCodigo());
        assertEquals(1, servico().consultar(1).itens().get(0).quantidade());
    }

    @Test
    void expiracaoDuranteAlteracaoRetornaConflitoEFazRollback() throws Exception {
        var item = servico().adicionarAoCarrinho(1, 2, 1, UUID.randomUUID());
        executar("""
                CREATE FUNCTION vencer_ao_alterar() RETURNS trigger LANGUAGE plpgsql AS $$
                BEGIN
                    NEW.data_hora_criacao := clock_timestamp() - INTERVAL '20 minutes';
                    NEW.data_hora_expiracao := clock_timestamp() - INTERVAL '1 second';
                    RETURN NEW;
                END $$;
                CREATE TRIGGER vencer_ao_alterar BEFORE UPDATE OF quantidade ON reserva
                    FOR EACH ROW EXECUTE FUNCTION vencer_ao_alterar();
                """);
        try {
            assertEquals("RESERVA_EXPIRADA", assertThrows(RegraNegocioException.class,
                    () -> servico().alterarQuantidade(1, item.reservaId(), 2)).getCodigo());
            var preservado = servico().consultar(1).itens().get(0);
            assertEquals(1, preservado.quantidade());
            assertEquals(item.expiraEm(), preservado.expiraEm());
        } finally {
            executar("DROP TRIGGER vencer_ao_alterar ON reserva; DROP FUNCTION vencer_ao_alterar()");
        }
    }

    @Test
    void consultaNaoEsperaBloqueiosDeCompra() throws Exception {
        servico().adicionarAoCarrinho(1, 2, 1, UUID.randomUUID());
        var executor = Executors.newSingleThreadExecutor();
        try (var connection = abrir(); var statement = connection.createStatement()) {
            connection.setAutoCommit(false);
            statement.execute("SELECT id FROM usuario WHERE id = 1 FOR UPDATE");
            statement.execute("SELECT id FROM evento WHERE id = 1 FOR UPDATE");
            statement.execute("SELECT id FROM tipo_ingresso WHERE id = 2 FOR UPDATE");
            try {
                var consulta = executor.submit(() -> servico().consultar(1));
                assertEquals(1, consulta.get(2, TimeUnit.SECONDS).itens().size());
            } finally { connection.rollback(); }
        } finally { executor.shutdownNow(); }
    }

    @Test
    void consultaFiltraVencidasSemAtualizarStatusEValidaUsuario() throws Exception {
        servico().adicionarAoCarrinho(1, 2, 1, UUID.randomUUID());
        executar("UPDATE reserva SET data_hora_criacao = clock_timestamp() - INTERVAL '20 minutes', "
                + "data_hora_expiracao = clock_timestamp() - INTERVAL '5 minutes'");
        assertTrue(servico().consultar(1).itens().isEmpty());
        assertEquals(1, numero("SELECT status FROM reserva"));
        assertEquals(401, assertThrows(RegraNegocioException.class,
                () -> servico().consultar(999)).getStatusHttp());
    }
}
