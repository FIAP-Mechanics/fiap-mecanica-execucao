package com.fiap.mecanica.execucao.domain;

import java.util.List;
import java.util.Map;

public record Evento(String osId, String tipo, Object dados) {

    public static Evento diagnosticoIniciado(Execucao execucao) {
        return new Evento(execucao.getOsId(), "execucao.diagnostico-iniciado", Map.of());
    }

    public static Evento diagnosticoConcluido(Execucao execucao) {
        return new Evento(execucao.getOsId(), "execucao.diagnostico-concluido", new DiagnosticoConcluido(
                execucao.getObservacoes(), List.copyOf(execucao.getServicos()), List.copyOf(execucao.getInsumos())));
    }

    public static Evento insumosReservados(Execucao execucao) {
        return new Evento(execucao.getOsId(), "execucao.insumos-reservados", Map.of());
    }

    public static Evento insumosInsuficientes(Execucao execucao) {
        return new Evento(execucao.getOsId(), "execucao.insumos-insuficientes",
                Map.of("faltantes", List.copyOf(execucao.getFaltantes())));
    }

    public static Evento reparoConcluido(Execucao execucao) {
        return new Evento(execucao.getOsId(), "execucao.reparo-concluido", Map.of());
    }

    public static Evento reparoFalhou(Execucao execucao) {
        return new Evento(execucao.getOsId(), "execucao.reparo-falhou", Map.of("motivo", execucao.getMotivoFalha()));
    }

    public static Evento cancelada(Execucao execucao) {
        return new Evento(execucao.getOsId(), "execucao.cancelada", Map.of());
    }

    public record DiagnosticoConcluido(String observacoes, List<ItemServico> servicos, List<ItemInsumo> insumos) {
    }
}
