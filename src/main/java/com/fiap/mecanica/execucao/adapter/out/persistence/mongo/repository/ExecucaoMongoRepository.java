package com.fiap.mecanica.execucao.adapter.out.persistence.mongo.repository;

import com.fiap.mecanica.execucao.adapter.out.persistence.mongo.document.ExecucaoDocument;
import com.fiap.mecanica.execucao.domain.SituacaoExecucao;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Collection;
import java.util.List;

public interface ExecucaoMongoRepository extends MongoRepository<ExecucaoDocument, String> {

    List<ExecucaoDocument> findAllBySituacaoInOrderByAbertaEmAscOsIdAsc(Collection<SituacaoExecucao> situacoes);
}
