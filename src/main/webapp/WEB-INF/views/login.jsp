<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%
    Boolean autenticado = (Boolean) request.getAttribute("autenticado");
    String mensagem = (String) request.getAttribute("mensagem");
    Boolean erro = (Boolean) request.getAttribute("erro");
%>
<!doctype html>
<html lang="pt-BR">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <% if (Boolean.TRUE.equals(autenticado)) { %>
        <meta http-equiv="refresh" content="3;url=${pageContext.request.contextPath}/eventos">
    <% } %>
    <title>Entrar | Sistema de Ingressos</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/auth.css">
</head>
<body>
<main class="auth-shell">
    <section class="auth-visual" aria-label="Sistema de Ingressos">
        <a class="brand" href="${pageContext.request.contextPath}/login">ingressos<span>.</span></a>
        <div class="visual-copy">
            <p class="kicker">SEU PRÓXIMO MOMENTO</p>
            <h1>O lugar certo para viver o que vem por aí.</h1>
            <p>Entre para acompanhar seus pedidos e garantir seu lugar nos próximos eventos.</p>
        </div>
        <div class="visual-foot">Música, encontros e boas histórias começam aqui.</div>
    </section>

    <section class="auth-content">
        <div class="form-wrap">
            <p class="kicker">BEM-VINDO DE VOLTA</p>
            <% if (Boolean.TRUE.equals(autenticado)) { %>
                <h2>Você está conectado.</h2>
                <p class="lead">Sua sessão foi iniciada. Você já pode continuar usando o sistema.</p>
                <% if (mensagem != null) { %><p class="notice <%= Boolean.TRUE.equals(erro) ? "error" : "success" %>" role="status"><%= mensagem %></p><% } %>
                <form method="post" action="${pageContext.request.contextPath}/logout">
                    <input type="hidden" name="csrfToken" value="${csrfToken}">
                    <button class="button button-secondary" type="submit">Sair da conta</button>
                </form>
            <% } else { %>
                <h2>Entre na sua conta</h2>
                <p class="lead">Use seu e-mail e senha para continuar.</p>
                <% if (mensagem != null) { %><p class="notice <%= Boolean.TRUE.equals(erro) ? "error" : "success" %>" role="<%= Boolean.TRUE.equals(erro) ? "alert" : "status" %>"><%= mensagem %></p><% } %>
                <form method="post" action="${pageContext.request.contextPath}/login" class="auth-form">
                    <input type="hidden" name="csrfToken" value="${csrfToken}">
                    <label for="email">E-mail</label>
                    <input id="email" name="email" type="email" autocomplete="email" maxlength="255" required autofocus>

                    <label for="senha">Senha</label>
                    <input id="senha" name="senha" type="password" autocomplete="current-password" maxlength="128" required>

                    <button class="button" type="submit">Entrar</button>
                </form>
                <% if (Boolean.TRUE.equals(request.getAttribute("googleAtivo"))) { %>
                    <a class="button button-secondary google-button" href="${pageContext.request.contextPath}/google/login">Continuar com Google</a>
                <% } else { %>
                    <p class="field-hint">O login Google ainda não está configurado.</p>
                <% } %>
                <p class="switch-link">Ainda não tem uma conta? <a href="${pageContext.request.contextPath}/cadastro">Criar cadastro</a></p>
            <% } %>
            <p class="fine-print">Seus dados são usados para manter sua conta e seus ingressos protegidos.</p>
        </div>
    </section>
</main>
</body>
</html>
