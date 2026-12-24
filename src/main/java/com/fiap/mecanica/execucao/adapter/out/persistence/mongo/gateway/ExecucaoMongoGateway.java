package com.fiap.mecanica.execucao.adapter.out.persistence.mongo.gateway;

import com.fiap.mecanica.execucao.adapter.out.persistence.mongo.document.ExecucaoDocument;
import com.fiap.mecanica.execucao.adapter.out.persistence.mongo.repository.ExecucaoMongoRepository;
import com.fiap.mecanica.execucao.application.port.out.ExecucaoGateway;
import com.fiap.mecanica.execucao.domain.Execucao;
import com.fiap.mecanica.execucao.domain.SituacaoExecucao;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@AllArgsConstructor
@Component
public class ExecucaoMongoGateway implements ExecucaoGateway {

    private final ExecucaoMongoRepository repository;

    @Override
    public Optional<Execucao> buscarPorOsId(String osId) {
        return repository.findById(osId).map(ExecucaoDocument::paraDominio);
    }

    @Override
    public List<Execucao> buscarPorSituacoesEmOrdemDeChegada(Collection<SituacaoExecucao> situacoes) {
        return repository.findAllBySituacaoInOrderByAbertaEmAscOsIdAsc(situacoes).stream()
                .map(ExecucaoDocument::paraDominio)
                .toList();
    }

    @Override
    public Execucao salvar(Execucao execucao) {
        return repository.save(ExecucaoDocument.deDominio(execucao)).paraDominio();
    }
}
