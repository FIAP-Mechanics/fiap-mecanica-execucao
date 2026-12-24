package com.fiap.mecanica.execucao.application.port.out;

import com.fiap.mecanica.execucao.domain.Evento;

public interface EventoGateway {

    void publicar(Evento evento);
}
