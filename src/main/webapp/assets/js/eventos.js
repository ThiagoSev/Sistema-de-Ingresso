import { criarApiCompra } from "./compra-api.js";

const contexto = document.body.dataset.contextPath || "";
const apiCompra = criarApiCompra(contexto);
const $ = id => document.getElementById(id);
const moeda = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });
const formatoData = new Intl.DateTimeFormat("pt-BR", { dateStyle: "long" });
const formatoHora = new Intl.DateTimeFormat("pt-BR", { hour: "2-digit", minute: "2-digit" });
const simbolos = ["♫", "▻", "✳", "✦"];
let eventos = [];

function elemento(tag, classe, texto) {
    const node = document.createElement(tag);
    if (classe) node.className = classe;
    if (texto !== undefined && texto !== null) node.textContent = texto;
    return node;
}

function dadosEvento(evento) {
    const inicio = new Date(evento.inicio);
    const cidade = [evento.cidade, evento.estado].filter(Boolean).join(" – ");
    return {
        data: formatoData.format(inicio),
        hora: formatoHora.format(inicio),
        local: cidade || "Local a confirmar",
        arte: `art-${((evento.id - 1) % simbolos.length) + 1}`,
        simbolo: simbolos[(evento.id - 1) % simbolos.length]
    };
}

function criarArte(evento, classe) {
    const dados = dadosEvento(evento);
    const arte = elemento("div", `${classe} ${dados.arte}`);
    arte.append(
        elemento("span", "art-symbol", dados.simbolo),
        elemento("span", "art-caption", "VIVA ESSE MOMENTO")
    );
    return arte;
}

function criarCartao(evento) {
    const dados = dadosEvento(evento);
    const card = elemento("article", "event-card");
    card.tabIndex = 0;
    card.setAttribute("role", "button");
    card.setAttribute("aria-label", `Ver informações de ${evento.nome}`);
    card.append(criarArte(evento, "event-art"));

    const info = elemento("div", "event-info");
    info.append(
        elemento("span", "category", "EVENTO"),
        elemento("h3", "", evento.nome),
        elemento("p", "event-description", evento.descricao || "Confira os detalhes deste evento."),
    );
    const meta = elemento("div", "event-meta");
    meta.append(
        elemento("span", "meta-item", `▦ ${dados.data}`),
        elemento("span", "meta-item", `⌖ ${dados.local}`)
    );
    info.append(meta, elemento("span", "event-arrow", "Ver detalhes →"));
    card.append(info);
    card.addEventListener("click", () => mostrarDetalhes(evento.id));
    card.addEventListener("keydown", eventKey => {
        if (eventKey.key === "Enter" || eventKey.key === " ") {
            eventKey.preventDefault();
            mostrarDetalhes(evento.id);
        }
    });
    return card;
}

function renderizarEventos() {
    const grid = $("eventsGrid");
    grid.replaceChildren(...eventos.map(criarCartao));
    $("eventCount").textContent = String(eventos.length).padStart(2, "0");
    $("eventsMessage").hidden = eventos.length > 0;
    $("eventsMessage").textContent = eventos.length
        ? ""
        : "Ainda não há eventos publicados com ingressos disponíveis.";
}

function campoDetalhe(rotulo, valor) {
    const campo = elemento("div", "fact");
    campo.append(
        elemento("span", "fact-label", rotulo),
        elemento("span", "fact-value", valor)
    );
    return campo;
}

function mostrarErroCompra(container, erro) {
    container.replaceChildren();
    const texto = erro.status === 401
        ? "Entre na sua conta para reservar ingressos."
        : erro.message || "Não foi possível adicionar o ingresso ao carrinho.";
    container.append(elemento("span", "", texto));
    if (erro.status === 401) {
        const link = elemento("a", "", " Fazer login");
        link.href = `${contexto}/login`;
        container.append(link);
    }
}

function mostrarDetalhes(id) {
    const evento = eventos.find(item => item.id === id);
    if (!evento) return;

    const dados = dadosEvento(evento);
    const card = elemento("div", "detail-card");
    card.append(criarArte(evento, "detail-art"));
    const conteudo = elemento("div", "detail-content");
    conteudo.append(
        elemento("span", "category", "EVENTO"),
        elemento("h1", "", `${evento.nome}.`),
        elemento("p", "detail-description", evento.descricao || "Confira os tipos de ingresso disponíveis.")
    );

    const fatos = elemento("div", "detail-facts");
    fatos.append(campoDetalhe("Data", dados.data), campoDetalhe("Horário", dados.hora));
    conteudo.append(fatos);

    const local = elemento("div", "location-box");
    local.append(
        elemento("span", "location-pin", "⌖"),
        elemento("span", "", `Local do evento: ${dados.local}`)
    );
    conteudo.append(local);

    const tipoLabel = elemento("label", "ticket-type-label", "Tipo de ingresso");
    tipoLabel.htmlFor = "tipoIngresso";
    const tipoSelect = elemento("select", "ticket-type-select");
    tipoSelect.id = "tipoIngresso";
    for (const tipo of evento.tiposIngresso) {
        const option = elemento(
            "option",
            "",
            `${tipo.descricao} · ${moeda.format(tipo.preco)} · ${tipo.disponiveis} disponíveis`
        );
        option.value = tipo.id;
        option.dataset.disponiveis = tipo.disponiveis;
        tipoSelect.append(option);
    }
    conteudo.append(tipoLabel, tipoSelect);

    const compra = elemento("div", "purchase-controls");
    const quantidadeLabel = elemento("label", "quantity-label", "Quantidade");
    const quantidade = elemento("input", "quantity-input");
    quantidade.type = "number";
    quantidade.min = "1";
    quantidade.max = String(Math.min(10, evento.tiposIngresso[0].disponiveis));
    quantidade.value = "1";
    quantidadeLabel.append(quantidade);
    const botao = elemento("button", "primary-button", "Adicionar ao carrinho →");
    botao.type = "button";
    const mensagem = elemento("p", "purchase-message");
    mensagem.setAttribute("role", "status");
    compra.append(quantidadeLabel, botao);
    conteudo.append(compra, mensagem);
    card.append(conteudo);

    tipoSelect.addEventListener("change", () => {
        quantidade.max = String(Math.min(10, Number(tipoSelect.selectedOptions[0].dataset.disponiveis)));
    });
    botao.addEventListener("click", async () => {
        const tipoIngressoId = Number(tipoSelect.value);
        const numeroIngressos = Number(quantidade.value);
        if (!Number.isInteger(numeroIngressos) || numeroIngressos < 1
                || numeroIngressos > Number(quantidade.max)) {
            mensagem.textContent = `Escolha uma quantidade entre 1 e ${quantidade.max}.`;
            return;
        }
        botao.disabled = true;
        mensagem.textContent = "Adicionando ao carrinho…";
        try {
            await apiCompra.adicionarAoCarrinho(tipoIngressoId, numeroIngressos);
            window.location.assign(`${contexto}/meu-carrinho`);
        } catch (erro) {
            mostrarErroCompra(mensagem, erro);
        } finally {
            botao.disabled = false;
        }
    });

    $("eventsView").classList.add("hidden");
    $("detailView").classList.remove("hidden");
    $("eventDetail").replaceChildren(card);
    window.scrollTo({ top: 0, behavior: "smooth" });
}

function mostrarEventos() {
    $("detailView").classList.add("hidden");
    $("eventsView").classList.remove("hidden");
    window.scrollTo({ top: 0, behavior: "smooth" });
}

async function carregarEventos() {
    $("retryEvents").classList.add("hidden");
    $("eventsMessage").hidden = false;
    $("eventsMessage").textContent = "Carregando eventos…";
    try {
        const resposta = await fetch(`${contexto}/api/eventos`, { credentials: "same-origin" });
        let dados;
        try {
            dados = await resposta.json();
        } catch {
            throw new Error("O servidor retornou uma resposta inválida ao carregar os eventos.");
        }
        if (!resposta.ok) {
            throw new Error(dados.mensagem || "Não foi possível carregar os eventos.");
        }
        if (!Array.isArray(dados)) {
            throw new Error("Não foi possível interpretar o catálogo de eventos.");
        }
        eventos = dados;
        renderizarEventos();
    } catch (erro) {
        eventos = [];
        $("eventsGrid").replaceChildren();
        $("eventCount").textContent = "00";
        $("eventsMessage").textContent = erro instanceof TypeError
            ? "Não foi possível conectar. Verifique a conexão e tente novamente."
            : erro.message || "Não foi possível carregar os eventos.";
        $("eventsMessage").hidden = false;
        $("retryEvents").classList.remove("hidden");
    }
}

$("backButton").addEventListener("click", mostrarEventos);
$("cartButton").addEventListener("click", () => {
    window.location.assign(`${contexto}/meu-carrinho`);
});
$("retryEvents").addEventListener("click", carregarEventos);
carregarEventos();
