import { test } from "node:test";
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";

const codigo = await readFile(new URL("../../main/webapp/assets/js/datas-evento.js", import.meta.url), "utf8");
const { formatarInicioEvento } = await import(`data:text/javascript;base64,${Buffer.from(codigo).toString("base64")}`);

test("exibe o dia e o horario de Sao Paulo mesmo em outros fusos", () => {
    const fusoOriginal = process.env.TZ;
    try {
        for (const fuso of ["America/Sao_Paulo", "Europe/Lisbon", "Asia/Tokyo"]) {
            process.env.TZ = fuso;
            assert.deepEqual(formatarInicioEvento("2027-04-18T02:30:00Z"), {
                data: "17 de abril de 2027", hora: "23:30"
            }, fuso);
            assert.deepEqual(formatarInicioEvento("2027-04-18T19:00:00Z"), {
                data: "18 de abril de 2027", hora: "16:00"
            }, fuso);
        }
    } finally {
        if (fusoOriginal === undefined) delete process.env.TZ;
        else process.env.TZ = fusoOriginal;
    }
});
