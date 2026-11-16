package br.com.ingressos.model;

import java.time.LocalDate;
import java.util.Collections;
import java.util.List;


public class DiaCalendario {

   
    public static final int LIMITE_VISIVEL = 2;

    private final LocalDate data;
    private final boolean doMesExibido;
    private final boolean hoje;
    private final List<EventoCalendario> eventos;

    public DiaCalendario(LocalDate data, boolean doMesExibido, boolean hoje,
                         List<EventoCalendario> eventos) {
        this.data = data;
        this.doMesExibido = doMesExibido;
        this.hoje = hoje;
        this.eventos = List.copyOf(eventos);
    }

    public LocalDate getData() {
        return data;
    }

    public int getNumero() {
        return data.getDayOfMonth();
    }

    public String getIso() {
        return data.toString();
    }

    public boolean isDoMesExibido() {
        return doMesExibido;
    }

    public boolean isHoje() {
        return hoje;
    }

    public List<EventoCalendario> getEventos() {
        return eventos;
    }

    public List<EventoCalendario> getEventosVisiveis() {
        return eventos.size() <= LIMITE_VISIVEL
                ? eventos
                : Collections.unmodifiableList(eventos.subList(0, LIMITE_VISIVEL));
    }

    public int getQuantidadeOcultos() {
        return Math.max(0, eventos.size() - LIMITE_VISIVEL);
    }
}
