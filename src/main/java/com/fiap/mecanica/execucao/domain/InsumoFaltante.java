package com.fiap.mecanica.execucao.domain;

public record InsumoFaltante(String insumoId, String nome, Long solicitado, Long disponivel) {
}
