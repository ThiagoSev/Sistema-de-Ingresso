<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>

<!DOCTYPE html>

<html lang="pt-BR">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>ingressos. | Eventos</title>

<link rel="preconnect" href="https://fonts.googleapis.com">
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link href="https://fonts.googleapis.com/css2?family=DM+Sans:wght@400;500;600;700;800&display=swap" rel="stylesheet">

<link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/eventos.css">


</head>
<body data-context-path="${pageContext.request.contextPath}">

<header class="topbar">
    <div class="topbar-inner">
        <a class="brand" href="${pageContext.request.contextPath}/" id="brandHome" aria-label="Página inicial">
            <span class="brand-mark">▧</span>
            <span>ingressos<span class="brand-dot">.</span></span>
        </a>

        <span class="tagline">Seu próximo momento começa aqui</span>

        <button class="cart-button" type="button" id="cartButton">
            <span class="ticket-icon">▤</span>
            Meu carrinho
        </button>
    </div>
</header>

<main class="page-shell">

    <section id="eventsView">
        <div class="intro-row">
            <div>
                <span class="eyebrow">DESCUBRA EXPERIÊNCIAS</span>
                <h1>Encontre seu próximo evento<span class="blue-dot">.</span></h1>
                <p class="subtitle">Momentos especiais começam com a escolha certa.</p>
            </div>

            <div class="event-count">
                <strong id="eventCount">00</strong>
                <span>eventos disponíveis</span>
            </div>
        </div>

        <div class="section-heading">
            <div>
                <h2>Eventos em destaque</h2>
                <p>Escolha um evento para conferir todos os detalhes.</p>
            </div>

            <span class="sort-label">
                <span class="sort-dot"></span>
                Todos os eventos
            </span>
        </div>

        <p id="eventsMessage" class="events-message" role="status" aria-live="polite">Carregando eventos…</p>
        <button id="retryEvents" class="retry-events hidden" type="button">Tentar novamente</button>
        <div class="events-grid" id="eventsGrid"></div>

        <footer class="page-footer">
            <span class="footer-ticket">▤</span>
            Grandes experiências começam com um ingresso.
        </footer>
    </section>

    <section id="detailView" class="hidden">
        <button class="back-link" id="backButton" type="button">
            <span>←</span>
            Voltar para eventos
        </button>

        <div id="eventDetail"></div>

        <footer class="page-footer">
            <span class="footer-ticket">▤</span>
            Grandes experiências começam com um ingresso.
        </footer>
    </section>

</main>

<script type="module" src="${pageContext.request.contextPath}/assets/js/eventos.js"></script>


</body>
</html>
