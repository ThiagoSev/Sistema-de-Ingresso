<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!DOCTYPE html>
<html lang="pt-BR">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Meu carrinho | Ingressos</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/carrinho.css">
    <script type="module" src="${pageContext.request.contextPath}/assets/js/carrinho.js"></script>
</head>
<body data-context-path="${pageContext.request.contextPath}">
    <svg class="icon-library" xmlns="http://www.w3.org/2000/svg" aria-hidden="true">
        <symbol id="ticket" viewBox="0 0 24 24"><path d="M4 5h16a1 1 0 0 1 1 1v4a2 2 0 0 0 0 4v4a1 1 0 0 1-1 1H4a1 1 0 0 1-1-1v-4a2 2 0 0 0 0-4V6a1 1 0 0 1 1-1Z"/><path d="M15 5v3m0 3v2m0 3v3"/></symbol>
        <symbol id="arrow" viewBox="0 0 24 24"><path d="m9 5 7 7-7 7M4 12h12"/></symbol>
        <symbol id="clock" viewBox="0 0 24 24"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/></symbol>
        <symbol id="trash" viewBox="0 0 24 24"><path d="M3 6h18M9 6V3h6v3M5 6l1 15h12l1-15M10 10v7m4-7v7"/></symbol>
        <symbol id="check" viewBox="0 0 24 24"><path d="m5 12 4 4L19 6"/></symbol>
    </svg>
    <header class="site-header">
        <div class="header-inner">
            <a class="brand" href="${pageContext.request.contextPath}/" aria-label="Ingressos, início"><span class="brand-icon"><svg class="icon"><use href="#ticket"/></svg></span>ingressos<span class="brand-dot">.</span></a>
            <span class="header-label">Seu próximo momento começa aqui</span>
            <span class="cart-pill"><svg class="icon"><use href="#ticket"/></svg> Meu carrinho</span>
        </div>
    </header>
    <main class="container">
        <a class="back-link" href="${pageContext.request.contextPath}/"><span aria-hidden="true">←</span> Continuar explorando</a>
        <div class="page-heading"><p class="eyebrow">QUASE LÁ</p><h1>Meu carrinho<span>.</span></h1><p>Confira seus ingressos e prepare-se para viver bons momentos.</p></div>
        <div id="mensagem" class="message" role="status" aria-live="polite" hidden></div>
        <div class="cart-layout">
            <section class="tickets-panel" aria-labelledby="tickets-title" aria-busy="true" id="painel-ingressos">
                <div class="section-heading"><h2 id="tickets-title" tabindex="-1">Seus ingressos <span id="contador" class="count">0</span></h2><span class="section-note">Escolhidos por você</span></div>
                <div id="itens"><div class="placeholder" role="status"><span class="loading-dot"></span> Carregando seu carrinho…</div></div>
                <button id="tentar-novamente" class="button button-secondary retry" type="button" hidden>Tentar novamente</button>
                <div id="reserva" class="reservation" hidden><svg class="icon"><use href="#clock"/></svg><div><strong>Seus ingressos estão reservados</strong><p id="tempo-reserva"></p></div></div>
            </section>
            <aside class="summary" aria-labelledby="summary-title">
                <span class="summary-label">TUDO PRONTO?</span><h2 id="summary-title">Resumo do pedido</h2>
                <div class="summary-row"><span id="subtotal-label">Ingressos (0)</span><span id="subtotal">R$ 0,00</span></div>
                <div class="summary-total"><span>Total</span><strong id="total">R$ 0,00</strong></div>
                <p class="currency-note">Valores em reais (BRL)</p>
                <button id="finalizar" class="button button-primary" type="button" disabled>Finalizar pedido <svg class="icon"><use href="#arrow"/></svg></button>
                <p class="demo-note">Ambiente de demonstração. O pagamento é simulado, sem cobrança real.</p>
                <div class="summary-footer"><svg class="icon"><use href="#check"/></svg> Revise tudo antes de finalizar</div>
            </aside>
        </div>
        <div class="bottom-note"><svg class="icon"><use href="#ticket"/></svg><span>Grandes experiências começam com um ingresso.</span></div>
    </main>
    <footer class="site-footer"><span>ingressos.</span><span>Mais momentos. Mais histórias.</span></footer>
    <template id="item-template">
        <article class="ticket-card">
            <div class="ticket-art" aria-hidden="true"><svg><use href="#ticket"/></svg><span>VIVA ESSE MOMENTO</span></div>
            <div class="ticket-info"><span class="ticket-label">SEU PRÓXIMO EVENTO</span><h3></h3><p class="ticket-type"></p><p class="unit-price"></p></div>
            <div class="ticket-actions"><strong class="item-total"></strong><div class="quantity" role="group"><button type="button" data-action="diminuir" aria-label="Diminuir quantidade">−</button><span class="quantity-value"></span><button type="button" data-action="aumentar" aria-label="Aumentar quantidade">+</button></div><button class="remove" type="button" data-action="remover"><svg class="icon"><use href="#trash"/></svg> Remover</button></div>
        </article>
    </template>
</body>
</html>
