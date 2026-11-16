package br.com.ingressos.model;

import java.util.List;

public class Calendario {

    private final String titulo;
    private final String mesAnterior;
    private final String mesSeguinte;
    private final boolean mostrandoMesAtual;
    private final int quantidadeEventosNoMes;
    private final List<List<DiaCalendario>> semanas;
    private final List<EventoCalendario> proximosEventos;

    /**
     * @param mesAnterior mês no formato yyyy-MM, ou {@code null} se não há para onde voltar
     * @param mesSeguinte mês no formato yyyy-MM, ou {@code null} se não há para onde avançar
     */
    public Calendario(String titulo, String mesAnterior, String mesSeguinte,
                      boolean mostrandoMesAtual, int quantidadeEventosNoMes,
                      List<List<DiaCalendario>> semanas, List<EventoCalendario> proximosEventos) {
        this.titulo = titulo;
        this.mesAnterior = mesAnterior;
        this.mesSeguinte = mesSeguinte;
        this.mostrandoMesAtual = mostrandoMesAtual;
        this.quantidadeEventosNoMes = quantidadeEventosNoMes;
        this.semanas = semanas;
        this.proximosEventos = List.copyOf(proximosEventos);
    }

    public String getTitulo() {
        return titulo;
    }

    public String getMesAnterior() {
        return mesAnterior;
    }

    public String getMesSeguinte() {
        return mesSeguinte;
    }

    public boolean isMostrandoMesAtual() {
        return mostrandoMesAtual;
    }

    public int getQuantidadeEventosNoMes() {
        return quantidadeEventosNoMes;
    }

    public List<List<DiaCalendario>> getSemanas() {
        return semanas;
    }

    public List<EventoCalendario> getProximosEventos() {
        return proximosEventos;
    }
}
