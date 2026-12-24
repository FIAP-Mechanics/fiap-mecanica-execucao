package com.fiap.mecanica.execucao;

import com.fiap.mecanica.execucao.application.command.AtualizarInsumoCommand;
import com.fiap.mecanica.execucao.application.port.in.ComandoExecucaoUseCase;
import com.fiap.mecanica.execucao.application.port.in.EstoqueUseCase;
import com.fiap.mecanica.execucao.domain.Estoque;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

class ConcorrenciaIntegracaoTest extends IntegracaoTest {

    @Autowired
    private ComandoExecucaoUseCase comandos;
    @Autowired
    private EstoqueUseCase estoque;

    @RepeatedTest(5)
    void apenasUmaOsDeveReservarOUltimoInsumo() throws Exception {
        String oleo = cadastrarInsumo("Óleo", "45.90", 1);
        String filtro = cadastrarInsumo("Filtro", "20.00", 5);
        List<String> ordens = List.of(novaOs(), novaOs());
        for (String osId : ordens) {
            diagnosticar(osId, "[%s,%s]".formatted(item(filtro, 1), item(oleo, 1)));
        }

        emParalelo(ordens.stream().<Runnable>map(osId -> () -> comandos.reservarInsumos(novoId(), osId)).toList());

        assertThat(quantidadeEmEstoque(oleo)).isZero();
        assertThat(quantidadeEmEstoque(filtro)).isEqualTo(4);
        org.awaitility.Awaitility.await().until(() -> total(ordens, "execucao.insumos-reservados") == 1
                && total(ordens, "execucao.insumos-insuficientes") == 1);
    }

    @Test
    void naoDeveVenderAlemDoEstoqueNemPerderBaixasSobDisputa() throws Exception {
        String oleo = cadastrarInsumo("Óleo", "45.90", 5);
        List<String> ordens = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            ordens.add(novaOs());
            diagnosticar(ordens.getLast(), "[" + item(oleo, 1) + "]");
        }
        List<Runnable> tarefas = new ArrayList<>(ordens.stream()
                .<Runnable>map(osId -> () -> comandos.reservarInsumos(novoId(), osId)).toList());
        tarefas.add(() -> estoque.atualizarInsumo(oleo, new AtualizarInsumoCommand("Óleo novo", null)));

        emParalelo(tarefas);

        Estoque restante = estoque.buscarPorIdInsumo(oleo);
        assertThat(restante.getQuantidadeInsumo()).isZero();
        assertThat(restante.getInsumo().getNome()).isEqualTo("Óleo novo");
        org.awaitility.Awaitility.await().until(() -> total(ordens, "execucao.insumos-reservados") == 5
                && total(ordens, "execucao.insumos-insuficientes") == 3);
    }

    @RepeatedTest(5)
    void mensagemDuplicadaECancelamentoSimultaneosNaoDevemDevolverDuasVezes() throws Exception {
        String oleo = cadastrarInsumo("Óleo", "45.90", 10);
        String osId = novaOs();
        diagnosticar(osId, "[" + item(oleo, 3) + "]");
        comandos.reservarInsumos(novoId(), osId);
        String repetida = novoId();

        emParalelo(List.of(
                () -> comandos.cancelar(repetida, osId, "ORCAMENTO_RECUSADO"),
                () -> comandos.cancelar(repetida, osId, "ORCAMENTO_RECUSADO"),
                () -> comandos.cancelar(novoId(), osId, "ORCAMENTO_RECUSADO")));

        assertThat(quantidadeEmEstoque(oleo)).isEqualTo(10);
        esperarEvento(osId, "execucao.cancelada", 2);
    }

    private long total(List<String> ordens, String tipo) {
        return ordens.stream().mapToLong(osId -> caixa.corpos(osId, tipo).size()).sum();
    }

    private String novoId() {
        return UUID.randomUUID().toString();
    }

    private void emParalelo(List<Runnable> tarefas) throws Exception {
        CyclicBarrier largada = new CyclicBarrier(tarefas.size());
        try (var executor = Executors.newFixedThreadPool(tarefas.size())) {
            List<Future<Object>> resultados = new ArrayList<>();
            for (Runnable tarefa : tarefas) {
                resultados.add(executor.submit(() -> {
                    largada.await();
                    tarefa.run();
                    return null;
                }));
            }
            for (Future<Object> resultado : resultados) {
                resultado.get();
            }
        }
    }
}
