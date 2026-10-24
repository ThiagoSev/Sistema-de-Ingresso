import { test, afterEach } from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";

const codigo = await readFile(new URL("../../main/webapp/assets/js/compra-api.js", import.meta.url), "utf8");
const { criarApiCompra } = await import(`data:text/javascript;base64,${Buffer.from(codigo).toString("base64")}`);
const fetchOriginal = globalThis.fetch;
afterEach(() => { globalThis.fetch = fetchOriginal; });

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
