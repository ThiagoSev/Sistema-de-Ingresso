<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ page import="br.com.ingressos.controller.SessaoHttp" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%
    if (SessaoHttp.usuarioOpcional(request) > 0) {
        pageContext.setAttribute("logoutCsrfToken", SessaoHttp.token(request));
        response.setHeader("Cache-Control", "no-store");
    }
%>
<%--
  Barra superior compartilhada (logo, navegação e saída da conta autenticada).

  Uso, no início do <body> de cada página:
    <jsp:include page="/WEB-INF/views/components/header.jsp">
        <jsp:param name="ativo" value="calendario" />
    </jsp:include>
  O parâmetro "ativo" (eventos, calendario ou carrinho) destaca a página atual; é opcional.

  Os estilos vêm de assets/css/header.css, carregado aqui mesmo para que qualquer página
  que inclua o cabeçalho já o exiba corretamente.
--%>
<c:set var="raiz" value="${pageContext.request.contextPath}" />

<%-- Rotas dos links: ajuste aqui se alguma mudar. --%>
<c:set var="rotaInicio" value="${raiz}/" />
<c:set var="rotaEventos" value="${raiz}/eventos" />
<c:set var="rotaCalendario" value="${raiz}/calendario" />
<c:set var="rotaCarrinho" value="${raiz}/meu-carrinho" />

<link rel="stylesheet" href="${raiz}/assets/css/header.css?v=2">

<header class="topo">
    <div class="topo__conteudo">
        <a class="topo__logo" href="${rotaInicio}" aria-label="Ingressos, ir para a página inicial">
            <span class="topo__logo-icone" aria-hidden="true">
                <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" focusable="false"><path d="M2 9a3 3 0 0 1 0 6v2a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-2a3 3 0 0 1 0-6V7a2 2 0 0 0-2-2H4a2 2 0 0 0-2 2Z"/><path d="M13 5v2"/><path d="M13 17v2"/><path d="M13 11v2"/></svg>
            </span>
            <span class="topo__logo-texto">ingressos<span class="topo__logo-ponto">.</span></span>
        </a>

        <span class="topo__divisor" aria-hidden="true"></span>
        <p class="topo__slogan">Seu próximo momento começa aqui</p>

        <nav class="topo__nav" aria-label="Principal">
            <a class="topo__botao ${param.ativo eq 'eventos' ? 'topo__botao--ativo' : ''}"
               href="${rotaEventos}"
               <c:if test="${param.ativo eq 'eventos'}">aria-current="page"</c:if>>
                <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M3 5h18v14H3z"/><path d="M7 9h10M7 13h6"/></svg>
                <span class="topo__botao-texto">Eventos</span>
            </a>
            <a class="topo__botao ${param.ativo eq 'calendario' ? 'topo__botao--ativo' : ''}"
               href="${rotaCalendario}"
               <c:if test="${param.ativo eq 'calendario'}">aria-current="page"</c:if>>
                <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M8 2v4"/><path d="M16 2v4"/><rect width="18" height="18" x="3" y="4" rx="2"/><path d="M3 10h18"/></svg>
                <span class="topo__botao-texto">Calendário</span>
            </a>
            <a class="topo__botao ${param.ativo eq 'carrinho' ? 'topo__botao--ativo' : ''}"
               href="${rotaCarrinho}"
               <c:if test="${param.ativo eq 'carrinho'}">aria-current="page"</c:if>>
                <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M2 9a3 3 0 0 1 0 6v2a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2v-2a3 3 0 0 1 0-6V7a2 2 0 0 0-2-2H4a2 2 0 0 0-2 2Z"/><path d="M13 5v2"/><path d="M13 17v2"/><path d="M13 11v2"/></svg>
                <span class="topo__botao-texto">Meu carrinho</span>
            </a>
            <c:if test="${not empty logoutCsrfToken}">
                <form class="topo__logout" method="post" action="${raiz}/logout">
                    <input type="hidden" name="csrfToken" value="${logoutCsrfToken}">
                    <button class="topo__botao" type="submit" title="Sair da conta">
                        <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M9 5H5v14h4"/><path d="m16 8 4 4-4 4M10 12h10"/></svg>
                        <span class="topo__botao-texto">Sair</span>
                    </button>
                </form>
            </c:if>
        </nav>
    </div>
</header>
