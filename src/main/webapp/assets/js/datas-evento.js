const fuso = "America/Sao_Paulo";
const formatoData = new Intl.DateTimeFormat("pt-BR", { dateStyle: "long", timeZone: fuso });
const formatoHora = new Intl.DateTimeFormat("pt-BR", {
    hour: "2-digit", minute: "2-digit", timeZone: fuso
});

/** Usa o mesmo fuso de apresentação do calendário pessoal. */
export function formatarInicioEvento(instante) {
    const inicio = new Date(instante);
    return { data: formatoData.format(inicio), hora: formatoHora.format(inicio) };
}
