package com.fiap.mecanica.execucao.adapter.out.messaging;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document("outbox")
@CompoundIndex(name = "pendentes", def = "{'publicadaEm': 1, 'criadaEm': 1}")
public record OutboxDocument(
        @Id String id,
        String tipo,
        String corpo,
        String traceparent,
        String requestId,
        Instant criadaEm,
        Instant publicadaEm
) {
}
