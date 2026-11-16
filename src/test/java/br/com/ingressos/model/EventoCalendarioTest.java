package br.com.ingressos.model;

import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.time.ZonedDateTime;

import static org.junit.jupiter.api.Assertions.*;

class EventoCalendarioTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    @Test
    void somaIngressosDoMesmoTipoEMantemAOrdemDeInclusao() {
        EventoCalendario evento = evento(0, em(14, 20, 0), null);
        evento.adicionarIngressos("Pista", 2);
        evento.adicionarIngressos("VIP", 1);
        evento.adicionarIngressos("Pista", 1);

        assertEquals(4, evento.getQuantidadeIngressos());
        assertEquals("[Pista, VIP]", evento.getIngressosPorTipo().keySet().toString());
        assertEquals(3, evento.getIngressosPorTipo().get("Pista"));
    }

    @Test
    void naoPermiteAlterarOsIngressosPeloMapaExposto() {
        EventoCalendario evento = evento(0, em(14, 20, 0), null);
        assertThrows(UnsupportedOperationException.class,
                () -> evento.getIngressosPorTipo().put("VIP", 1));
    }

    @Test
    void formataDataEmPortugues() {
        EventoCalendario evento = evento(0, em(14, 20, 0), null);

        assertEquals("14", evento.getDia());
        assertEquals("nov", evento.getMesAbreviado());
        assertEquals("sábado, 14 de novembro de 2026", evento.getDataFormatada());
        assertEquals("2026-11-14T20:00:00-03:00", evento.getInicioIso());
        assertEquals("20:00", evento.getHoraInicio());
    }

    @Test
    void formataOHorarioConformeOTermino() {
        assertEquals("20:00", evento(0, em(14, 20, 0), null).getHorario());
        assertEquals("20:00 às 23:30", evento(0, em(14, 20, 0), em(14, 23, 30)).getHorario());
        assertEquals("20:00 até 16/11 às 02:00", evento(0, em(14, 20, 0), em(16, 2, 0)).getHorario());
    }

    @Test
    void descreveAClassificacaoIndicativa() {
        assertEquals("Livre", evento(0, em(14, 20, 0), null).getClassificacao());
        assertEquals("16 anos", evento(16, em(14, 20, 0), null).getClassificacao());
    }

    @Test
    void descreveAContagemRegressiva() {
        EventoCalendario evento = evento(0, em(14, 20, 0), null);

        evento.setDiasParaInicio(-1);
        assertEquals("Em andamento", evento.getContagemRegressiva());
        evento.setDiasParaInicio(0);
        assertEquals("Hoje", evento.getContagemRegressiva());
        evento.setDiasParaInicio(1);
        assertEquals("Amanhã", evento.getContagemRegressiva());
        evento.setDiasParaInicio(12);
        assertEquals("Em 12 dias", evento.getContagemRegressiva());
    }

    private static ZonedDateTime em(int dia, int hora, int minuto) {
        return ZonedDateTime.of(2026, 11, dia, hora, minuto, 0, 0, FUSO);
    }

    private static EventoCalendario evento(int idadeMinima, ZonedDateTime inicio, ZonedDateTime fim) {
        return new EventoCalendario(1, "Show", idadeMinima, inicio, fim, null);
    }
}
