package br.com.ingressos.integration;

import br.com.ingressos.dao.EstoqueDAO;
import br.com.ingressos.dao.EventoDAO;
import br.com.ingressos.service.CarrinhoService;
import br.com.ingressos.service.PagamentoService;
import br.com.ingressos.service.PedidoService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import java.util.List;
import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "TEST_DB_URL", matches = ".+")
class EventoIntegracaoTest extends BancoIntegracao {
    @Test
    void catalogoDescontaIngressosEmitidosSemContarReservaConcluidaDuasVezes() throws Exception {
        var reserva = new CarrinhoService(this::abrir, Duration.ofMinutes(15))
                .adicionarAoCarrinho(1, 2, 2, UUID.randomUUID());
        var pedido = new PedidoService(this::abrir)
                .finalizar(1, reserva.totalCarrinho(), 1, UUID.randomUUID());
        new PagamentoService(this::abrir).simular(1, pedido.pedidoId(), true);
        try (var connection = abrir()) {
            connection.setAutoCommit(false);
            var estoque = new EstoqueDAO();
            var tipo = estoque.bloquear(connection, List.of(2L)).get(2L);
            var ingresso = new EventoDAO().listarDisponiveis(connection).get(0).tiposIngresso().stream()
                    .filter(item -> item.id() == 2).findFirst().orElseThrow();
            assertEquals(18, ingresso.disponiveis());
            assertEquals(estoque.disponivel(connection, tipo), ingresso.disponiveis());
            connection.rollback();
        }
    }

    @Test
    void catalogoECompraDescontamSomenteReservasAtivasNaoVencidas() throws Exception {
        executar("""
                INSERT INTO reserva(id_usuario,id_tipo_ingresso,quantidade,
                                    data_hora_criacao,data_hora_expiracao,status) VALUES
                    (1,2,3,clock_timestamp(),clock_timestamp() + interval '1 hour',1),
                    (2,2,4,clock_timestamp() - interval '2 hours',clock_timestamp() - interval '1 hour',1),
                    (1,2,5,clock_timestamp(),clock_timestamp() + interval '1 hour',4),
                    (2,2,6,clock_timestamp(),clock_timestamp() + interval '1 hour',3);
                """);
        try (var connection = abrir()) {
            connection.setAutoCommit(false);
            var estoque = new EstoqueDAO();
            var tipo = estoque.bloquear(connection, List.of(2L)).get(2L);
            var catalogo = new EventoDAO().listarDisponiveis(connection);
            var ingresso = catalogo.get(0).tiposIngresso().stream()
                    .filter(item -> item.id() == 2).findFirst().orElseThrow();
            assertEquals(17, ingresso.disponiveis());
            assertEquals(estoque.disponivel(connection, tipo), ingresso.disponiveis());
            connection.rollback();
        }
    }

    @Test
    void ocultaTiposEsgotadosEEventosIndisponiveis() throws Exception {
        executar("UPDATE tipo_ingresso SET quantidade_total = 0 WHERE id = 1");
        try (var connection = abrir()) {
            var eventos = new EventoDAO().listarDisponiveis(connection);
            assertEquals(1, eventos.size());
            assertEquals(List.of(2L), eventos.get(0).tiposIngresso().stream()
                    .map(EventoDAO.TipoIngresso::id).toList());
        }
        executar("UPDATE evento SET status = 1");
        try (var connection = abrir()) {
            assertTrue(new EventoDAO().listarDisponiveis(connection).isEmpty());
        }
        executar("UPDATE evento SET status = 2, data_hora_inicio = clock_timestamp() - interval '1 day'");
        try (var connection = abrir()) {
            assertTrue(new EventoDAO().listarDisponiveis(connection).isEmpty());
        }
    }
}
