import { test, afterEach } from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";

const codigo = await readFile(new URL("../../main/webapp/assets/js/compra-api.js", import.meta.url), "utf8");
const { criarApiCompra } = await import(`data:text/javascript;base64,${Buffer.from(codigo).toString("base64")}`);
const fetchOriginal = globalThis.fetch;
afterEach(() => { globalThis.fetch = fetchOriginal; });

test("finaliza sem forma de pagamento e repete com a mesma chave", async () => {
    const chamadas = [];
    globalThis.fetch = async (url, opcoes) => {
        if (url.endsWith("/csrf")) return Response.json({ csrfToken: "csrf" });
        chamadas.push({ url, opcoes });
        if (chamadas.length === 1) throw new TypeError("Resposta perdida");
        return Response.json({ pedidoId: 1, status: 2, ingressos: [{ codigo: "ingresso" }] });
    };
    const chave = crypto.randomUUID();
    const pedido = await criarApiCompra("/sistema-ingressos").finalizarPedido(25, chave);
    assert.equal(pedido.status, 2);
    assert.equal(pedido.ingressos.length, 1);
    assert.equal(chamadas[0].url, "/sistema-ingressos/pedidos");
    assert.deepEqual(JSON.parse(chamadas[0].opcoes.body), { totalEsperado: 25 });
    assert.equal(chamadas[0].opcoes.headers["Idempotency-Key"], chave);
    assert.deepEqual(chamadas[0].opcoes, chamadas[1].opcoes);
});

test("novo clique apos respostas perdidas recupera a reserva sem somar ingressos", async () => {
    const confirmadas = new Map();
    let quantidadeReservada = 0;
    let chamadas = 0;
    globalThis.fetch = async (url, opcoes) => {
        if (url.endsWith("/csrf")) return Response.json({ csrfToken: "csrf" });
        const chave = opcoes.headers["Idempotency-Key"];
        if (!confirmadas.has(chave)) {
            quantidadeReservada += JSON.parse(opcoes.body).quantidade;
            confirmadas.set(chave, { quantidadeReservada });
        }
        if (++chamadas <= 2) throw new TypeError("Resposta perdida após o commit");
        return Response.json(confirmadas.get(chave));
    };
    const api = criarApiCompra();
    await assert.rejects(api.adicionarAoCarrinho(1, 2), TypeError);
    assert.equal((await api.adicionarAoCarrinho(1, 2)).quantidadeReservada, 2);
    assert.equal(quantidadeReservada, 2);
    assert.equal(confirmadas.size, 1);
    // Depois da confirmação, a mesma quantidade pode ser adicionada intencionalmente.
    await api.adicionarAoCarrinho(1, 2);
    assert.equal(quantidadeReservada, 4);
    assert.equal(confirmadas.size, 2);
});

test("preserva a chave apos erro 503 ou resposta JSON invalida", async () => {
    for (const respostaIncerta of [
        () => Response.json({ mensagem: "Indisponível" }, { status: 503 }),
        () => new Response("{", { headers: { "Content-Type": "application/json" } })
    ]) {
        const chaves = [];
        globalThis.fetch = async (url, opcoes) => {
            if (url.endsWith("/csrf")) return Response.json({ csrfToken: "csrf" });
            chaves.push(opcoes.headers["Idempotency-Key"]);
            return chaves.length === 1 ? respostaIncerta() : Response.json({});
        };
        const api = criarApiCompra();
        await assert.rejects(api.adicionarAoCarrinho(1, 1));
        await api.adicionarAoCarrinho(1, 1);
        assert.equal(chaves[0], chaves[1]);
    }
});

test("libera nova chave quando o servidor rejeita definitivamente a adicao", async () => {
    const chaves = [];
    globalThis.fetch = async (url, opcoes) => {
        if (url.endsWith("/csrf")) return Response.json({ csrfToken: "csrf" });
        chaves.push(opcoes.headers["Idempotency-Key"]);
        return chaves.length === 1
            ? Response.json({ codigo: "ESTOQUE_INSUFICIENTE" }, { status: 409 })
            : Response.json({});
    };
    const api = criarApiCompra();
    await assert.rejects(api.adicionarAoCarrinho(1, 1));
    await api.adicionarAoCarrinho(1, 1);
    assert.notEqual(chaves[0], chaves[1]);
});

test("repete falha de rede mantendo corpo, chave e token", async () => {
    const chamadas = [];
    let falhou = false;
    globalThis.fetch = async (url, opcoes) => {
        chamadas.push({ url, opcoes });
        if (url.endsWith("/csrf")) return Response.json({ csrfToken: "csrf" });
        if (!falhou) { falhou = true; throw new TypeError("Falha de rede"); }
        return Response.json({ quantidadeReservada: 2 });
    };
    const api = criarApiCompra("/sistema-ingressos/");
    assert.equal((await api.adicionarAoCarrinho(12, 2)).quantidadeReservada, 2);
    assert.equal(chamadas.length, 3);
    assert.equal(chamadas[1].url, "/sistema-ingressos/carrinho/itens");
    assert.equal(chamadas[1].opcoes.headers["X-CSRF-Token"], "csrf");
    assert.deepEqual(chamadas[1].opcoes, chamadas[2].opcoes);
    assert.deepEqual(JSON.parse(chamadas[1].opcoes.body), { tipoIngressoId: 12, quantidade: 2 });
});

test("novas adições intencionais usam chaves diferentes", async () => {
    const chaves = [];
    globalThis.fetch = async (url, opcoes) => {
        if (url.endsWith("/csrf")) return Response.json({ csrfToken: "csrf" });
        chaves.push(opcoes.headers["Idempotency-Key"]);
        return Response.json({});
    };
    const api = criarApiCompra();
    await api.adicionarAoCarrinho(1, 1);
    await api.adicionarAoCarrinho(1, 1);
    assert.notEqual(chaves[0], chaves[1]);
});

test("erros de negócio são propagados sem repetir a alteração", async () => {
    let adicoes = 0;
    globalThis.fetch = async url => {
        if (url.endsWith("/csrf")) return Response.json({ csrfToken: "csrf" });
        adicoes++;
        return Response.json({ codigo: "ESTOQUE_INSUFICIENTE", mensagem: "Esgotado" }, { status: 409 });
    };
    await assert.rejects(criarApiCompra().adicionarAoCarrinho(1, 1), erro => {
        assert.equal(erro.codigo, "ESTOQUE_INSUFICIENTE");
        assert.equal(erro.status, 409);
        return true;
    });
    assert.equal(adicoes, 1);
});

test("repete resposta interrompida sem reaplicar a adição confirmada", async () => {
    const processadas = new Map();
    const chamadas = [];
    let quantidade = 0;
    globalThis.fetch = async (url, opcoes) => {
        if (url.endsWith("/csrf")) return Response.json({ csrfToken: "csrf" });
        chamadas.push(opcoes);
        const chave = opcoes.headers["Idempotency-Key"];
        if (!processadas.has(chave)) {
            quantidade += JSON.parse(opcoes.body).quantidade;
            processadas.set(chave, { quantidadeReservada: quantidade });
            return { status: 200, ok: true, json: async () => { throw new TypeError("Conexão interrompida"); } };
        }
        return Response.json(processadas.get(chave));
    };
    const resultado = await criarApiCompra().adicionarAoCarrinho(1, 2);
    assert.equal(resultado.quantidadeReservada, 2);
    assert.equal(quantidade, 2);
    assert.equal(chamadas.length, 2);
    assert.deepEqual(chamadas[0], chamadas[1]);
});

test("não repete JSON inválido nem falha de leitura sem chave", async () => {
    for (const comChave of [true, false]) {
        let chamadas = 0;
        globalThis.fetch = async url => {
            if (url.endsWith("/csrf")) return Response.json({ csrfToken: "csrf" });
            chamadas++;
            if (comChave) return new Response("JSON inválido");
            return { status: 200, ok: true, json: async () => { throw new TypeError("Conexão interrompida"); } };
        };
        const api = criarApiCompra();
        await assert.rejects(comChave ? api.adicionarAoCarrinho(1, 1) : api.alterarQuantidade(1, 2),
            comChave ? SyntaxError : TypeError);
        assert.equal(chamadas, 1);
    }
});

test("limita a uma repetição quando a leitura continua falhando", async () => {
    let chamadas = 0;
    globalThis.fetch = async url => {
        if (url.endsWith("/csrf")) return Response.json({ csrfToken: "csrf" });
        chamadas++;
        return { status: 200, ok: true, json: async () => { throw new TypeError("Conexão interrompida"); } };
    };
    await assert.rejects(criarApiCompra().adicionarAoCarrinho(1, 1), TypeError);
    assert.equal(chamadas, 2);
});
