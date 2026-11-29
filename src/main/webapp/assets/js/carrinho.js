import { criarApiCompra } from "./compra-api.js?v=finalizacao-2";

const contextPath = document.body.dataset.contextPath || "";
const api = criarApiCompra(contextPath);
const $ = id => document.getElementById(id);
const moeda = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });
let carrinho = { itens: [], total: 0 };
let ocupado = false;
let carregado = false;
let chavePedido;
let expiracao = Infinity;

function mensagem(texto, erro = false) {
    $("mensagem").textContent = texto;
    $("mensagem").classList.toggle("error", erro);
    $("mensagem").hidden = !texto;
}

function atualizarControles() {
    $("painel-ingressos").setAttribute("aria-busy", String(ocupado));
    $("finalizar").disabled = ocupado || !carregado || !carrinho.itens.length || Date.now() >= expiracao;
    $("tentar-novamente").disabled = ocupado;
    document.querySelectorAll(".ticket-card").forEach(card => {
        const item = carrinho.itens.find(i => String(i.reservaId) === card.dataset.reservaId);
        card.querySelector('[data-action="diminuir"]').disabled = ocupado || item.quantidade <= 1;
        card.querySelector('[data-action="aumentar"]').disabled = ocupado || item.quantidade >= 10;
        card.querySelector('[data-action="remover"]').disabled = ocupado;
    });
}

function placeholder(titulo, descricao, explorar = false) {
    const bloco = document.createElement("div");
    bloco.className = "placeholder";
    // Estrutura fixa; dados da API são inseridos apenas como texto.
    bloco.innerHTML = '<svg class="icon" aria-hidden="true"><use href="#ticket"/></svg><h3></h3><p></p>';
    bloco.querySelector("h3").textContent = titulo;
    bloco.querySelector("p").textContent = descricao;
    if (explorar) {
        const link = document.createElement("a");
        link.className = "button button-secondary";
        link.href = `${contextPath}/eventos`;
        link.textContent = "Explorar eventos →";
        bloco.append(link);
    }
    $("itens").replaceChildren(bloco);
}

function renderizar(dados) {
    carrinho = dados;
    carregado = true;
    $("itens").replaceChildren();
    const quantidade = dados.itens.reduce((total, item) => total + item.quantidade, 0);
    $("contador").textContent = quantidade;
    $("subtotal-label").textContent = `Ingressos (${quantidade})`;
    $("subtotal").textContent = moeda.format(dados.total);
    $("total").textContent = moeda.format(dados.total);
    for (const item of dados.itens) {
        const card = $("item-template").content.firstElementChild.cloneNode(true);
        card.dataset.reservaId = item.reservaId;
        card.querySelector("h3").textContent = item.eventoNome;
        card.querySelector(".ticket-type").textContent = item.descricao;
        card.querySelector(".unit-price").textContent = `${moeda.format(item.precoUnitario)} por ingresso`;
        card.querySelector(".item-total").textContent = moeda.format(item.subtotal);
        card.querySelector(".quantity-value").textContent = item.quantidade;
        card.querySelector(".quantity").setAttribute("aria-label", `Quantidade para ${item.eventoNome}, ${item.descricao}`);
        card.querySelector(".remove").setAttribute("aria-label", `Remover ${item.eventoNome}, ${item.descricao}`);
        $("itens").append(card);
    }
    if (!dados.itens.length) placeholder("Seu carrinho está esperando por você", "Encontre um evento especial e adicione seus ingressos por aqui.", true);
    expiracao = dados.itens.length ? Math.min(...dados.itens.map(item => new Date(item.expiraEm).getTime())) : Infinity;
    $("reserva").hidden = !dados.itens.length;
    atualizarTempo();
}

function atualizarTempo() {
    if (!Number.isFinite(expiracao)) return;
    const segundos = Math.max(0, Math.ceil((expiracao - Date.now()) / 1000));
    $("tempo-reserva").textContent = segundos
        ? `Finalize em até ${Math.floor(segundos / 60)}min ${String(segundos % 60).padStart(2, "0")}s. Após esse prazo, a disponibilidade será consultada novamente.`
        : "O prazo de uma reserva terminou. Atualize o carrinho para conferir os ingressos disponíveis.";
    if (!segundos) {
        $("finalizar").disabled = true;
        $("tentar-novamente").hidden = false;
    }
}

function tratarErro(erro) {
    const texto = erro.status === 401
        ? "Entre na sua conta para consultar e finalizar seu carrinho."
        : erro instanceof TypeError
            ? "Não foi possível conectar. Verifique sua conexão e tente novamente."
            : erro.mensagem || erro.message || "Não foi possível atualizar o carrinho.";
    mensagem(texto, true);
    $("tentar-novamente").hidden = false;
}

async function carregar() {
    if (ocupado) return;
    ocupado = true;
    atualizarControles();
    mensagem("");
    try {
        renderizar(await api.consultarCarrinho());
        $("tentar-novamente").hidden = Date.now() < expiracao;
    } catch (erro) {
        carregado = false;
        placeholder("Não foi possível carregar seus ingressos", "Tente novamente em instantes.");
        tratarErro(erro);
    } finally {
        ocupado = false;
        atualizarControles();
    }
}

$("itens").addEventListener("click", async evento => {
    const botao = evento.target.closest("button[data-action]");
    if (!botao || ocupado || botao.disabled) return;
    const card = botao.closest(".ticket-card");
    const item = carrinho.itens.find(i => String(i.reservaId) === card.dataset.reservaId);
    const acao = botao.dataset.action;
    ocupado = true;
    atualizarControles();
    mensagem("");
    try {
        const dados = acao === "remover"
            ? await api.removerItem(item.reservaId)
            : await api.alterarQuantidade(item.reservaId, item.quantidade + (acao === "aumentar" ? 1 : -1));
        chavePedido = undefined;
        renderizar(dados);
        mensagem(acao === "remover" ? "Ingresso removido do carrinho." : "Quantidade atualizada.");
        $("tentar-novamente").hidden = Date.now() < expiracao;
    } catch (erro) {
        tratarErro(erro);
    } finally {
        ocupado = false;
        atualizarControles();
        const novoCard = [...document.querySelectorAll(".ticket-card")].find(c => c.dataset.reservaId === String(item.reservaId));
        const destino = novoCard?.querySelector(`[data-action="${acao}"]`);
        if (destino && !destino.disabled) destino.focus();
        else $("tickets-title").focus();
    }
});

$("finalizar").addEventListener("click", async () => {
    if (ocupado || $("finalizar").disabled) return;
    ocupado = true;
    atualizarControles();
    mensagem("Concluindo seu pedido…");
    try {
        // Reutiliza a chave em novas tentativas se a resposta da rede for perdida.
        chavePedido ??= crypto.randomUUID();
        const pedido = await api.finalizarPedido(Number(carrinho.total), chavePedido);
        renderizar({ itens: [], total: 0 });
        placeholder("Pedido concluído!", `Pedido nº ${pedido.pedidoId}. Seus ${pedido.ingressos.length} ingresso(s) foram emitidos e já aparecem no calendário. Não é necessário realizar pagamento.`, true);
        mensagem("Pedido concluído com sucesso! Seus ingressos já estão disponíveis.");
        $("tentar-novamente").hidden = true;
        chavePedido = undefined;
    } catch (erro) {
        tratarErro(erro);
    } finally {
        ocupado = false;
        atualizarControles();
    }
});

$("tentar-novamente").addEventListener("click", carregar);
setInterval(atualizarTempo, 1000);
carregar();
