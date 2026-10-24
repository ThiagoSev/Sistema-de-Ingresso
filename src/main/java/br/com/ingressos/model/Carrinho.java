package br.com.ingressos.model;

import java.math.BigDecimal;
import java.util.List;

/** Retrato das reservas válidas ainda não vinculadas a pedidos. */
public record Carrinho(List<ItemCarrinho> itens, BigDecimal total) {
    public Carrinho {
        itens = List.copyOf(itens);
        total = itens.stream().map(ItemCarrinho::subtotal)
                .reduce(new BigDecimal("0.00"), BigDecimal::add);
    }

    public Carrinho(List<ItemCarrinho> itens) { this(itens, null); }
}
