<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%
    String mensagem = (String) request.getAttribute("mensagem");
    Boolean erro = (Boolean) request.getAttribute("erro");
%>
<!doctype html>
<html lang="pt-BR">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Criar conta | Sistema de Ingressos</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/auth.css">
    <script defer src="${pageContext.request.contextPath}/assets/js/auth.js"></script>
</head>
<body>
<main class="auth-shell register-shell">
    <section class="auth-visual" aria-label="Sistema de Ingressos">
        <a class="brand" href="${pageContext.request.contextPath}/login">ingressos<span>.</span></a>
        <div class="visual-copy">
            <p class="kicker">FAÇA PARTE</p>
            <h1>Crie sua conta e chegue mais perto dos eventos que você ama.</h1>
            <p>Com seu cadastro, seus pedidos e ingressos ficam reunidos em um só lugar.</p>
        </div>
        <div class="visual-foot">Uma conta. Mais momentos para lembrar.</div>
    </section>

    <section class="auth-content">
        <div class="form-wrap register-form-wrap">
            <p class="kicker">NOVO POR AQUI?</p>
            <h2>Criar sua conta</h2>
            <p class="lead">Preencha seus dados para começar.</p>
            <% if (mensagem != null) { %><p class="notice <%= Boolean.TRUE.equals(erro) ? "error" : "success" %>" role="<%= Boolean.TRUE.equals(erro) ? "alert" : "status" %>"><%= mensagem %></p><% } %>
            <form method="post" action="${pageContext.request.contextPath}/cadastro" class="auth-form">
                <input type="hidden" name="csrfToken" value="${csrfToken}">
                <label for="nomeCompleto">Nome completo</label>
                <input id="nomeCompleto" name="nomeCompleto" type="text" autocomplete="name" maxlength="120" required>

                <div class="field-grid">
                    <div>
                        <label for="email">E-mail</label>
                        <input id="email" name="email" type="email" autocomplete="email" maxlength="255" required>
                    </div>
                    <div>
                        <label for="cpf">CPF</label>
                        <input id="cpf" name="cpf" type="text" inputmode="numeric" autocomplete="off"
                               placeholder="000.000.000-00" maxlength="14" required>
                    </div>
                </div>

                <label for="dataNascimento">Data de nascimento <span class="optional">opcional</span></label>
                <input id="dataNascimento" name="dataNascimento" type="date" autocomplete="bday">

                <div class="field-grid">
                    <div>
                        <label for="senha">Senha</label>
                        <input id="senha" name="senha" type="password" autocomplete="new-password" minlength="8" maxlength="128" required>
                    </div>
                    <div>
                        <label for="confirmarSenha">Confirmar senha</label>
                        <input id="confirmarSenha" name="confirmarSenha" type="password" autocomplete="new-password" minlength="8" maxlength="128" required>
                    </div>
                </div>
                <p class="field-hint">Use de 8 a 128 caracteres. A senha será armazenada protegida.</p>
                <button class="button" type="submit">Criar conta</button>
            </form>
            <% if (Boolean.TRUE.equals(request.getAttribute("googleAtivo"))) { %>
                <a class="button button-secondary google-button" href="${pageContext.request.contextPath}/google/login">Cadastrar com Google</a>
            <% } else { %>
                <p class="field-hint">O cadastro Google ainda não está configurado.</p>
            <% } %>
            <p class="switch-link">Já tem cadastro? <a href="${pageContext.request.contextPath}/login">Entrar</a></p>
            <p class="fine-print">Ao criar sua conta, seus dados são usados para identificar seus pedidos e ingressos.</p>
        </div>
    </section>
</main>
</body>
</html>
