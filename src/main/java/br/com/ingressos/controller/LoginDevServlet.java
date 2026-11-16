package br.com.ingressos.controller;

import java.io.IOException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.*;

@WebServlet("/login")
public class LoginDevServlet extends HttpServlet {
    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        req.getSession().setAttribute("usuarioId", 1L); // ID mostrado pelo seed
        resp.sendRedirect(req.getContextPath() + "/calendario");
    }
}