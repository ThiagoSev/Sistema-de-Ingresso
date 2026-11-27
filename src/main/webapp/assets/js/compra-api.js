/** Integração com a API no mesmo domínio, após autenticação. */
export function criarApiCompra(contextPath = "") {
    const base = contextPath.replace(/\/$/, "");
    let csrfToken;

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

    return {
        adicionarAoCarrinho: (tipoIngressoId, quantidade, chave = crypto.randomUUID()) =>
            chamar("/carrinho/itens", "POST", { tipoIngressoId, quantidade }, chave),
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
