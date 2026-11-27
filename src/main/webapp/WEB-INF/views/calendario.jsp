<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<%--
  Tela do calendário do usuário. Rota: /calendario (CalendarioServlet).
  Recebe o atributo "calendario" (br.com.ingressos.model.Calendario) ou, em caso
  de falha, o atributo "erro" (mensagem para o usuário). Sem SQL nem regras aqui.
--%>
<c:set var="raiz" value="${pageContext.request.contextPath}" />
<!DOCTYPE html>
<html lang="pt-BR">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Meu calendário</title>
    <link rel="stylesheet" href="${raiz}/assets/css/calendario.css">
</head>
<body>
<jsp:include page="/WEB-INF/views/components/header.jsp">
    <jsp:param name="ativo" value="calendario" />
</jsp:include>

<main class="cal-pagina">
    <div class="cal-conteudo">
        <h1 class="cal-titulo">Meu calendário</h1>

        <c:choose>
            <c:when test="${not empty erro}">
                <div class="cal-aviso" role="alert">
                    <p><c:out value="${erro}" /></p>
                    <a class="cal-botao" href="${raiz}/calendario">Tentar novamente</a>
                </div>
            </c:when>

            <c:otherwise>
                <div class="cal-layout">

                    <%-- Grade do mês --%>
                    <section class="cal-mes" aria-labelledby="cal-mes-titulo">
                        <div class="cal-mes__topo">
                            <div>
                                <h2 class="cal-mes__titulo" id="cal-mes-titulo">${calendario.titulo}</h2>
                                <p class="cal-mes__resumo">
                                    <c:choose>
                                        <c:when test="${calendario.quantidadeEventosNoMes == 0}">Nenhum evento neste mês</c:when>
                                        <c:when test="${calendario.quantidadeEventosNoMes == 1}">1 evento neste mês</c:when>
                                        <c:otherwise>${calendario.quantidadeEventosNoMes} eventos neste mês</c:otherwise>
                                    </c:choose>
                                </p>
                            </div>

                            <nav class="cal-nav" aria-label="Navegar entre os meses">
                                <c:if test="${not calendario.mostrandoMesAtual}">
                                    <a class="cal-nav__hoje" href="${raiz}/calendario">Hoje</a>
                                </c:if>
                                <c:choose>
                                    <c:when test="${not empty calendario.mesAnterior}">
                                        <a class="cal-nav__seta" rel="prev" aria-label="Mês anterior"
                                           href="${raiz}/calendario?mes=${calendario.mesAnterior}">
                                            <svg viewBox="0 0 16 16" width="16" height="16" aria-hidden="true" focusable="false"><path d="M10 3 5 8l5 5" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg>
                                        </a>
                                    </c:when>
                                    <c:otherwise>
                                        <span class="cal-nav__seta cal-nav__seta--inativa" aria-hidden="true">
                                            <svg viewBox="0 0 16 16" width="16" height="16" focusable="false"><path d="M10 3 5 8l5 5" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg>
                                        </span>
                                    </c:otherwise>
                                </c:choose>
                                <c:choose>
                                    <c:when test="${not empty calendario.mesSeguinte}">
                                        <a class="cal-nav__seta" rel="next" aria-label="Próximo mês"
                                           href="${raiz}/calendario?mes=${calendario.mesSeguinte}">
                                            <svg viewBox="0 0 16 16" width="16" height="16" aria-hidden="true" focusable="false"><path d="m6 3 5 5-5 5" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg>
                                        </a>
                                    </c:when>
                                    <c:otherwise>
                                        <span class="cal-nav__seta cal-nav__seta--inativa" aria-hidden="true">
                                            <svg viewBox="0 0 16 16" width="16" height="16" focusable="false"><path d="m6 3 5 5-5 5" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/></svg>
                                        </span>
                                    </c:otherwise>
                                </c:choose>
                            </nav>
                        </div>

                        <table class="cal-grade">
                            <caption class="cal-oculto">Calendário de ${calendario.titulo}</caption>
                            <thead>
                            <tr>
                                <th scope="col"><abbr title="domingo">Dom</abbr></th>
                                <th scope="col"><abbr title="segunda-feira">Seg</abbr></th>
                                <th scope="col"><abbr title="terça-feira">Ter</abbr></th>
                                <th scope="col"><abbr title="quarta-feira">Qua</abbr></th>
                                <th scope="col"><abbr title="quinta-feira">Qui</abbr></th>
                                <th scope="col"><abbr title="sexta-feira">Sex</abbr></th>
                                <th scope="col"><abbr title="sábado">Sáb</abbr></th>
                            </tr>
                            </thead>
                            <tbody>
                            <c:forEach items="${calendario.semanas}" var="semana">
                                <tr>
                                    <c:forEach items="${semana}" var="dia">
                                        <td class="cal-dia ${dia.doMesExibido ? '' : 'cal-dia--fora'} ${dia.hoje ? 'cal-dia--hoje' : ''}"
                                            <c:if test="${dia.hoje}">aria-current="date"</c:if>>
                                            <time class="cal-dia__numero" datetime="${dia.iso}">${dia.numero}</time>
                                            <c:if test="${not empty dia.eventos}">
                                                <ul class="cal-dia__eventos">
                                                    <c:forEach items="${dia.eventosVisiveis}" var="evento">
                                                        <li>
                                                            <a class="cal-chip" href="#evento-${evento.id}"
                                                               title="<c:out value="${evento.nome}" /> às ${evento.horaInicio}">
                                                                <span class="cal-chip__nome"><c:out value="${evento.nome}" /></span>
                                                            </a>
                                                        </li>
                                                    </c:forEach>
                                                    <c:if test="${dia.quantidadeOcultos > 0}">
                                                        <li class="cal-dia__mais">+${dia.quantidadeOcultos}<span class="cal-oculto"> eventos neste dia</span></li>
                                                    </c:if>
                                                </ul>
                                            </c:if>
                                        </td>
                                    </c:forEach>
                                </tr>
                            </c:forEach>
                            </tbody>
                        </table>
                    </section>

                    <%-- Lista dos próximos eventos --%>
                    <section class="cal-proximos" aria-labelledby="cal-proximos-titulo">
                        <h2 class="cal-proximos__titulo" id="cal-proximos-titulo">Próximos eventos</h2>

                        <c:choose>
                            <c:when test="${empty calendario.proximosEventos}">
                                <div class="cal-vazio">
                                    <p class="cal-vazio__titulo">Você ainda não tem eventos por vir</p>
                                    <p>Os eventos dos ingressos que você comprar aparecem aqui e no calendário.</p>
                                    <a class="cal-botao" href="${raiz}/eventos">Ver eventos disponíveis</a>
                                </div>
                            </c:when>

                            <c:otherwise>
                                <ol class="cal-lista">
                                    <c:forEach items="${calendario.proximosEventos}" var="evento">
                                        <li class="cal-ingresso ${evento.diasParaInicio le 0 ? 'cal-ingresso--agora' : ''}"
                                            id="evento-${evento.id}">
                                            <div class="cal-ingresso__canhoto">
                                                <span class="cal-ingresso__dia">${evento.dia}</span>
                                                <span class="cal-ingresso__mes">${evento.mesAbreviado}</span>
                                                <span class="cal-ingresso__quando">${evento.contagemRegressiva}</span>
                                            </div>
                                            <div class="cal-ingresso__corpo">
                                                <h3 class="cal-ingresso__nome"><c:out value="${evento.nome}" /></h3>
                                                <p class="cal-ingresso__quando-detalhe">
                                                    <time datetime="${evento.inicioIso}">${evento.dataFormatada}</time>,
                                                    ${evento.horario}
                                                </p>
                                                <c:if test="${not empty evento.local}">
                                                    <p class="cal-ingresso__local"><c:out value="${evento.local}" /></p>
                                                </c:if>
                                                <ul class="cal-ingresso__tipos">
                                                    <c:forEach items="${evento.ingressosPorTipo}" var="tipo">
                                                        <li><strong>${tipo.value}&times;</strong> <c:out value="${tipo.key}" /></li>
                                                    </c:forEach>
                                                </ul>
                                                <p class="cal-ingresso__classificacao">Classificação: ${evento.classificacao}</p>
                                            </div>
                                        </li>
                                    </c:forEach>
                                </ol>
                            </c:otherwise>
                        </c:choose>
                    </section>

                </div>
            </c:otherwise>
        </c:choose>
    </div>
</main>

<jsp:include page="/WEB-INF/views/components/footer.jsp" />
</body>
</html>
