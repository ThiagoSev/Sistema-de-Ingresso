package br.com.ingressos.config;

import java.sql.Connection;
import java.sql.SQLException;

@FunctionalInterface
public interface ConnectionFactory {
    Connection abrir() throws SQLException;
}
