package br.com.ingressos.config;

import br.com.ingressos.service.ExpiracaoService;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

@WebListener
public class ExpiracaoListener implements ServletContextListener {
    private ScheduledExecutorService executor;

    @Override public void contextInitialized(ServletContextEvent event) {
        if (!Boolean.parseBoolean(System.getProperty("app.expiracao.habilitada", "true"))) return;
        executor = Executors.newSingleThreadScheduledExecutor(tarefa -> {
            Thread thread = new Thread(tarefa, "expiracao-reservas");
            thread.setDaemon(true);
            return thread;
        });
        var servico = new ExpiracaoService();
        executor.scheduleWithFixedDelay(() -> {
            try { servico.executarLote(); }
            catch (Exception exception) { event.getServletContext().log("Falha ao expirar reservas.", exception); }
        }, 30, 30, TimeUnit.SECONDS);
    }

    @Override public void contextDestroyed(ServletContextEvent event) {
        if (executor != null) {
            executor.shutdownNow();
            try { executor.awaitTermination(2, TimeUnit.SECONDS); }
            catch (InterruptedException exception) { Thread.currentThread().interrupt(); }
        }
    }
}
