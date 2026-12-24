package com.fiap.mecanica.execucao.adapter.in.messaging;

import tools.jackson.databind.JsonNode;

public record ComandoRecebido(String id, String tipo, Integer versao, String osId, JsonNode dados) {

    private static final int VERSAO_SUPORTADA = 1;

    void validar() {
        if (id == null || id.isBlank() || osId == null || osId.isBlank() || tipo == null) {
            throw new MensagemInvalidaException("Envelope sem id, osId ou tipo.");
        }
        if (versao == null || versao != VERSAO_SUPORTADA) {
            throw new MensagemInvalidaException("Versão de mensagem não suportada: " + versao);
        }
    }
}
