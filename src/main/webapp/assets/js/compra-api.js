/** Integração com a API no mesmo domínio, após autenticação. */
export function criarApiCompra(contextPath = "") {
    const base = contextPath.replace(/\/$/, "");
    let csrfToken;
    const adicoesPendentes = new Map();

    async function lerResposta(response) {
        const dados = await response.json();
        if (!response.ok) {
            const erro = new Error(dados.mensagem || "Não foi possível concluir a operação.");
            erro.codigo = dados.codigo;
            erro.status = response.status;
            throw erro;
        }
        return dados;
    }

    async function token() {
        if (!csrfToken) {
            const response = await fetch(`${base}/carrinho/csrf`, { credentials: "same-origin" });
            csrfToken = (await lerResposta(response)).csrfToken;
        }
        return csrfToken;
    }

    async function chamar(caminho, metodo = "GET", dados, chave) {
        const headers = {};
        if (metodo !== "GET") headers["X-CSRF-Token"] = await token();
        if (dados !== undefined) headers["Content-Type"] = "application/json";
        if (chave) headers["Idempotency-Key"] = chave;
        const opcoes = { method: metodo, headers, credentials: "same-origin" };
        if (dados !== undefined) opcoes.body = JSON.stringify(dados);
        async function enviar() {
            const response = await fetch(`${base}${caminho}`, opcoes);
            if (response.status === 401 || response.status === 403) csrfToken = undefined;
            return lerResposta(response);
        }
        try { return await enviar(); }
        catch (erro) {
            // Inclui falhas de rede durante a leitura do corpo da resposta.
            if (!chave || !(erro instanceof TypeError) || erro.status !== undefined) throw erro;
            return enviar();
        }
    }

    async function adicionarAoCarrinho(tipoIngressoId, quantidade, chave) {
        if (chave !== undefined) {
            return chamar("/carrinho/itens", "POST", { tipoIngressoId, quantidade }, chave);
        }
        const operacao = JSON.stringify({ tipoIngressoId, quantidade });
        if (!adicoesPendentes.has(operacao)) adicoesPendentes.set(operacao, crypto.randomUUID());
        try {
            const resultado = await chamar("/carrinho/itens", "POST",
                { tipoIngressoId, quantidade }, adicoesPendentes.get(operacao));
            adicoesPendentes.delete(operacao);
            return resultado;
        } catch (erro) {
            // Rede, JSON interrompido e erros 5xx não confirmam se houve commit.
            // Um novo clique deve consultar a mesma operação idempotente.
            if (erro.status >= 400 && erro.status < 500) adicoesPendentes.delete(operacao);
            throw erro;
        }
    }

    return {
        adicionarAoCarrinho,
        consultarCarrinho: () => chamar("/carrinho"),
        alterarQuantidade: (reservaId, quantidade) => chamar(`/carrinho/itens/${reservaId}`, "PUT", { quantidade }),
        removerItem: reservaId => chamar(`/carrinho/itens/${reservaId}`, "DELETE"),
        finalizarPedido: (totalEsperado, formaPagamento = 1, chave = crypto.randomUUID()) =>
            chamar("/pedidos", "POST", { totalEsperado, formaPagamento }, chave),
        consultarPedido: pedidoId => chamar(`/pedidos/${pedidoId}`),
        listarPedidos: () => chamar("/pedidos"),
        cancelarPedido: pedidoId => chamar(`/pedidos/${pedidoId}/cancelamento`, "POST"),
        simularPagamento: (pedidoId, resultado = "APROVADO") =>
            chamar(`/pedidos/${pedidoId}/pagamento-simulado`, "POST", { resultado }),
        qrCodeUrl: pedidoId => `${base}/pedidos/${encodeURIComponent(pedidoId)}/qrcode`
    };
}
