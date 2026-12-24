package com.fiap.mecanica.execucao.adapter.out.persistence.mongo.repository;

import com.fiap.mecanica.execucao.adapter.out.persistence.mongo.document.MensagemProcessadaDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface MensagemProcessadaMongoRepository extends MongoRepository<MensagemProcessadaDocument, String> {
}
