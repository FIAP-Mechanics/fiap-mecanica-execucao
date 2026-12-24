package com.fiap.mecanica.execucao.adapter.out.messaging;

import com.fiap.mecanica.execucao.application.port.out.EventoGateway;
import com.fiap.mecanica.execucao.domain.Evento;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import lombok.AllArgsConstructor;
import org.slf4j.MDC;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@AllArgsConstructor
@Component
public class OutboxEventoGateway implements EventoGateway {

    static final String TRACEPARENT = "traceparent";
    private static final String MDC_REQUEST_ID = "request_id";
    private static final int VERSAO = 1;

    private final MongoTemplate mongoTemplate;
    private final ObjectMapper objectMapper;
    private final Tracer tracer;
    private final Propagator propagator;

    @Override
    public void publicar(Evento evento) {
        String id = UUID.randomUUID().toString();
        Instant agora = Instant.now();
        String corpo = objectMapper.writeValueAsString(
                new Envelope(id, evento.tipo(), VERSAO, evento.osId(), agora, evento.dados()));
        mongoTemplate.insert(new OutboxDocument(
                id, evento.tipo(), corpo, traceparentAtual(), MDC.get(MDC_REQUEST_ID), agora, null));
    }

    private String traceparentAtual() {
        Span span = tracer.currentSpan();
        if (span == null) {
            return null;
        }
        Map<String, String> cabecalhos = new HashMap<>();
        propagator.inject(span.context(), cabecalhos, Map::put);
        return cabecalhos.get(TRACEPARENT);
    }

    record Envelope(String id, String tipo, int versao, String osId, Instant ocorridoEm, Object dados) {
    }
}
