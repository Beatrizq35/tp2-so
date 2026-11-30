package asteroids;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Painel de threads: cada thread (ou o fluxo único, na versão sequencial) registra uma linha com o nome,
 * o estado atual e um contador de trabalho. O Painel desenha essa tabela na tela, ao vivo, para deixar
 * bem visível o que cada thread está fazendo.
 */
public class Monitor {
    public static class Linha {
        public final String nome;
        public final int dono;                       // índice do worker (para a cor), ou -1
        public volatile String estado = "ativo";
        public final AtomicLong trabalho = new AtomicLong();
        Linha(String nome, int dono) { this.nome = nome; this.dono = dono; }
    }

    private static final List<Linha> linhas = new CopyOnWriteArrayList<>();

    public static Linha registrar(String nome, int dono) {
        Linha l = new Linha(nome, dono);
        linhas.add(l);
        return l;
    }

    public static Linha registrar(String nome) { return registrar(nome, -1); }

    public static List<Linha> linhas() { return linhas; }
}