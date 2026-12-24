package com.fiap.mecanica.execucao.adapter.out.persistence.mongo.gateway;

import com.fiap.mecanica.execucao.adapter.out.persistence.mongo.document.MensagemProcessadaDocument;
import com.fiap.mecanica.execucao.adapter.out.persistence.mongo.repository.MensagemProcessadaMongoRepository;
import com.fiap.mecanica.execucao.application.port.out.MensagemProcessadaGateway;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Instant;

@AllArgsConstructor
@Component
public class MensagemProcessadaMongoGateway implements MensagemProcessadaGateway {

    private final MensagemProcessadaMongoRepository repository;

    @Override
    public boolean registrar(String mensagemId) {
        if (repository.existsById(mensagemId)) {
            return false;
        }
        repository.insert(new MensagemProcessadaDocument(mensagemId, Instant.now()));
        return true;
    }
}
