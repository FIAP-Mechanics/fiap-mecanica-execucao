package com.fiap.mecanica.execucao.domain;

public enum SituacaoExecucao {
    AGUARDANDO_DIAGNOSTICO,
    EM_DIAGNOSTICO,
    AGUARDANDO_PAGAMENTO,
    AGUARDANDO_REPARO,
    EM_REPARO,
    CONCLUIDA,
    CANCELADA
}
