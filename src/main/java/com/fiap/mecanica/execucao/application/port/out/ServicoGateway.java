package com.fiap.mecanica.execucao.application.port.out;

import java.math.BigDecimal;

public interface ServicoGateway {

    ServicoCadastrado buscarServico(Long servicoId);

    record ServicoCadastrado(Long id, String nome, BigDecimal valor) {
    }
}
