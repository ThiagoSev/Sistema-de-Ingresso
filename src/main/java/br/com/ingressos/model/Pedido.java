package br.com.ingressos.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record Pedido(long pedidoId, int status, BigDecimal valorTotal, Instant expiraEm,
                     List<Item> itens, List<Ingresso> ingressos, Pagamento pagamento,
                     boolean pagamentoSimulado, String qrCodeConteudo) {

    public record Item(long itemId, long reservaId, long tipoIngressoId, int quantidade,
                       BigDecimal precoUnitario, BigDecimal subtotal) { }

    public record Ingresso(long ingressoId, long tipoIngressoId, String codigo, boolean utilizado) { }

    public record Pagamento(long pagamentoId, int formaPagamento, int status) { }

    public Pedido {
        itens = List.copyOf(itens);
        ingressos = List.copyOf(ingressos);
        pagamentoSimulado = pagamento != null;
        qrCodeConteudo = pagamentoSimulado ? "DEMONSTRACAO_SEM_VALOR_FINANCEIRO|PEDIDO=" + pedidoId : null;
    }
}
