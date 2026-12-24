package com.fiap.mecanica.execucao.adapter.out.persistence.mongo.repository;

import com.fiap.mecanica.execucao.adapter.out.persistence.mongo.document.EstoqueDocument;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface EstoqueMongoRepository extends MongoRepository<EstoqueDocument, String> {

    List<EstoqueDocument> findAllByAtivoTrue();
}
