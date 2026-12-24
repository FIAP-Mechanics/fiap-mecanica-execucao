package com.fiap.mecanica.execucao.adapter.out.persistence.mongo.document;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Document("mensagens_processadas")
public record MensagemProcessadaDocument(@Id String id, Instant processadaEm) {
}
