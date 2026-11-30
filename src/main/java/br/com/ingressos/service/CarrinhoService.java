package br.com.ingressos.service;

import br.com.ingressos.config.ConnectionFactory;
import br.com.ingressos.config.DatabaseConfig;
import br.com.ingressos.dao.EstoqueDAO;
import br.com.ingressos.dao.IdempotenciaDAO;
import br.com.ingressos.dao.ReservaDAO;
import br.com.ingressos.model.Carrinho;
import br.com.ingressos.model.ResultadoAdicionarCarrinho;

import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public class CarrinhoService {
    public static final int LIMITE_POR_TIPO = 10;
    private final ContextoCompra contexto;
    private final Duration prazo;
    private final EstoqueDAO estoque = new EstoqueDAO();
    private final ReservaDAO reservas = new ReservaDAO();
    private final IdempotenciaDAO idempotencia = new IdempotenciaDAO();

    public CarrinhoService() {
        this(DatabaseConfig::getConnection, Duration.ofMinutes(15));
    }

    public CarrinhoService(ConnectionFactory conexoes, Duration prazo) {
        if (prazo == null || prazo.isNegative() || prazo.isZero() || prazo.compareTo(Duration.ofHours(1)) > 0) {
            throw new IllegalArgumentException("Prazo da reserva deve ser positivo e de no máximo uma hora.");
        }

        this.contexto = new ContextoCompra(conexoes);
        this.prazo = prazo;
    }

    /** Chamada única para a tela de eventos; quantidade representa o acréscimo desejado. */
    public ResultadoAdicionarCarrinho adicionarAoCarrinho(
            long usuarioId,
            long tipoIngressoId,
            int quantidade,
            UUID chaveIdempotencia
    ) throws SQLException {
        validarQuantidade(quantidade);
        RegraNegocioException.exigir(tipoIngressoId > 0, "Tipo de ingresso inválido.");

        return contexto.executar(
                usuarioId,
                List.of(tipoIngressoId),
                (connection, tipos) -> idempotencia.executar(
                        connection,
                        usuarioId,
                        "ADICIONAR_CARRINHO",
                        chaveIdempotencia,
                        tipoIngressoId + ":" + quantidade,
                        ResultadoAdicionarCarrinho.class,
                        ignored -> {
                            EstoqueDAO.Tipo tipo = tipos.get(tipoIngressoId);

                            if (tipo == null) {
                                throw new RegraNegocioException(
                                        404, "TIPO_NAO_ENCONTRADO", "Tipo de ingresso inexistente."
                                );
                            }

                            validarEvento(tipo, estoque.agora(connection));
                            ReservaDAO.Reserva atual = reservas.ativa(connection, usuarioId, tipoIngressoId);
 
                            //verifica pedido em andamento
                            if (atual != null && atual.vinculada()) {
                                throw RegraNegocioException.conflito(
                                        "RESERVA_EM_PEDIDO", "Já existe um pedido pendente para este tipo de ingresso."
                                );
                            }

                            int novaQuantidade = quantidade + (atual == null ? 0 : atual.quantidade());
                            validarQuantidade(novaQuantidade);

                            //verifica se há ingressos
                            if (estoque.disponivel(connection, tipo) < quantidade) {
                                throw RegraNegocioException.conflito(
                                        "ESTOQUE_INSUFICIENTE", "Não há ingressos suficientes disponíveis."
                                );
                            }

                            long reservaId;

                            if (atual == null) {
                                Instant agora = estoque.agora(connection);
                                reservaId = reservas.criar(connection, usuarioId, tipoIngressoId, quantidade,
                                        agora, agora.plus(prazo));
                            } else {
                                reservaId = atual.id();
                                reservas.alterarQuantidade(connection, reservaId, novaQuantidade);
                            }

                            Carrinho carrinho = reservas.consultar(connection, usuarioId);
                            var item = carrinho.itens().stream()
                                    .filter(i -> i.reservaId() == reservaId)
                                    .findFirst()
                                    .orElseThrow(() -> RegraNegocioException.conflito(
                                            "RESERVA_EXPIRADA", "A reserva expirou. Tente novamente."
                                    ));

                            return new ResultadoAdicionarCarrinho(
                                    reservaId,
                                    tipoIngressoId,
                                    novaQuantidade,
                                    item.precoUnitario(),
                                    item.subtotal(),
                                    item.expiraEm(),
                                    carrinho.total()
                            );
                        }
                )
        );
    }

    public Carrinho consultar(long usuarioId) throws SQLException {
        return contexto.consultar(usuarioId, connection -> reservas.consultar(connection, usuarioId));
    }

    /** Quantidade absoluta; repetir esta operação não soma ingressos. */
    public Carrinho alterarQuantidade(long usuarioId, long reservaId, int quantidade) throws SQLException {
        validarQuantidade(quantidade);
        RegraNegocioException.exigir(reservaId > 0, "Reserva inválida.");

        return contexto.executar(usuarioId, List.of(), (connection, tipos) -> {
            var reserva = reservas.porId(connection, usuarioId, reservaId);
            validarEditavel(reserva, estoque.agora(connection));

            var tipo = tipos.get(reserva.tipoId());
            validarEvento(tipo, estoque.agora(connection));

            int acrescimo = quantidade - reserva.quantidade();

            if (acrescimo > 0 && estoque.disponivel(connection, tipo) < acrescimo) {
                throw RegraNegocioException.conflito(
                        "ESTOQUE_INSUFICIENTE", "Não há ingressos suficientes disponíveis."
                );
            }

            reservas.alterarQuantidade(connection, reservaId, quantidade);
            Carrinho carrinho = reservas.consultar(connection, usuarioId);

            if (carrinho.itens().stream().noneMatch(item -> item.reservaId() == reservaId)) {
                throw RegraNegocioException.conflito("RESERVA_EXPIRADA", "A reserva expirou. Tente novamente.");
            }

            return carrinho;
        });
    }

    public Carrinho remover(long usuarioId, long reservaId) throws SQLException {
        RegraNegocioException.exigir(reservaId > 0, "Reserva inválida.");

        return contexto.executar(usuarioId, List.of(), (connection, tipos) -> {
            var reserva = reservas.porId(connection, usuarioId, reservaId);

            if (reserva == null) {
                throw new RegraNegocioException(404, "RESERVA_NAO_ENCONTRADA", "Reserva não encontrada.");
            }

            if (reserva.vinculada()) {
                throw RegraNegocioException.conflito(
                        "RESERVA_EM_PEDIDO", "Cancele o pedido para liberar esta reserva."
                );
            }

            reservas.cancelar(connection, reservaId);

            return reservas.consultar(connection, usuarioId);
        });
    }

    private void validarEditavel(ReservaDAO.Reserva reserva, Instant agora) {
        if (reserva == null) {
            throw new RegraNegocioException(404, "RESERVA_NAO_ENCONTRADA", "Reserva não encontrada.");
        }

        if (reserva.status() != 1 || !reserva.expiraEm().isAfter(agora)) {
            throw RegraNegocioException.conflito("RESERVA_EXPIRADA", "Esta reserva não está mais ativa.");
        }

        if (reserva.vinculada()) {
            throw RegraNegocioException.conflito("RESERVA_EM_PEDIDO", "Esta reserva pertence a um pedido pendente.");
        }
    }

    static void validarQuantidade(int quantidade) {
        RegraNegocioException.exigir(quantidade > 0 && quantidade <= LIMITE_POR_TIPO,
                "A quantidade por tipo deve estar entre 1 e " + LIMITE_POR_TIPO + ".");
    }

    static void validarEvento(EstoqueDAO.Tipo tipo, Instant agora) {
        if (tipo.statusEvento() != 2 || !tipo.inicio().isAfter(agora)) {
            throw RegraNegocioException.conflito("EVENTO_INDISPONIVEL", "O evento não está disponível para compra.");
        }
    }
}
