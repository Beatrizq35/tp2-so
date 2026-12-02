package asteroids;

import javax.swing.*;
import java.awt.BorderLayout;
import java.util.concurrent.BrokenBarrierException;
import java.util.concurrent.CyclicBarrier;

/**
 * Versão COM threads.
 *  - N threads "Worker-i": cada uma move e processa uma fatia dos asteroides
 *  - "Logica": coordena o frame (barreira) e cuida do mundo (ondas, partículas)
 *  - "Jogador-1" e "Jogador-2": cada jogador tem sua thread (nave, tiros e colisões dele)
 *  - "Bot-2": piloto automático do jogador 2 (opcional)
 *  - "Renderizacao": pede o redesenho da tela
 *  - "Autosave" e "Placar": serviços lentos (simulados com sleep) em threads próprias; o jogo não para
 */
public class MainParalelo {
    static final double DT = 1.0 / 60;

    // uso: java asteroids.MainParalelo [threads] [jogadores: 1 | 2 | bot] [salvar_ms]
    //   padrões: threads = nº de CPUs (ou pergunta numa janela), 2 jogadores humanos,
    //            salvar_ms = 1500 (duração simulada do salvamento; o envio de placar dura 2/3 disso)
    public static void main(String[] args) {
        int t = args.length > 0 ? Integer.parseInt(args[0]) : 0;
        if (t <= 0) t = perguntar("Número de threads de atualização:", Runtime.getRuntime().availableProcessors());
        String modo = args.length > 1 ? args[1].toLowerCase() : "2";
        if (args.length > 2) { Servicos.SALVAR_MS = Math.max(0, Integer.parseInt(args[2])); Servicos.PLACAR_MS = Servicos.SALVAR_MS * 2 / 3; }
        final int T = t, J = modo.equals("1") ? 1 : 2;
        final boolean bot = modo.equals("bot");
        SwingUtilities.invokeLater(() -> iniciar(T, J, bot));
    }

    static int perguntar(String msg, int padrao) {
        try { return Math.max(1, Integer.parseInt(JOptionPane.showInputDialog(msg, padrao).trim())); }
        catch (Exception e) { return padrao; }
    }

    static void iniciar(int T, int J, boolean bot) {
        Mundo mundo = new Mundo(960, 640, 0, System.nanoTime(), J);
        mundo.botP2 = bot;
        mundo.log = Log::print;
        Painel painel = new Painel(mundo, "PARALELO", T);

        JFrame f = new JFrame("Asteroids - versão PARALELA (" + T + " threads)");
        f.setLayout(new BorderLayout());
        f.add(painel, BorderLayout.CENTER);
        f.add(Log.criarPainel(), BorderLayout.EAST);
        f.pack();
        f.setResizable(false);
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        f.setLocationRelativeTo(null);
        f.setVisible(true);
        painel.requestFocusInWindow();
        Log.print("Iniciando: " + T + " workers + Logica + " + J + " jogador(es)" + (bot ? " (P2 = bot)" : "")
                + " + Renderizacao + Autosave + Placar");

        CyclicBarrier barreira = new CyclicBarrier(T + 1); // T workers + thread Logica
        for (int i = 0; i < T; i++)
            iniciarThread(new Trabalhador(i, T, mundo, barreira, Monitor.registrar("Worker-" + i, i)), "Worker-" + i);
        Monitor.Linha mLogica = Monitor.registrar("Logica");
        iniciarThread(() -> loopLogica(mundo, barreira, mLogica), "Logica");
        for (int i = 0; i < J; i++) {
            final int id = i;
            Monitor.Linha m = Monitor.registrar("Jogador-" + (i + 1));
            iniciarThread(() -> loopJogador(mundo, id, m), "Jogador-" + (i + 1));
        }
        if (bot) { Monitor.Linha m = Monitor.registrar("Bot-2"); iniciarThread(() -> loopBot(mundo, m), "Bot-2"); }
        Monitor.Linha mRender = Monitor.registrar("Renderizacao");
        iniciarThread(() -> {
            while (!Thread.currentThread().isInterrupted()) { painel.repaint(); mRender.trabalho.incrementAndGet(); dormir(16); }
        }, "Renderizacao");

        // Serviços lentos: cada um na sua thread, então o jogo não para enquanto eles "dormem".
        Monitor.Linha mSalvar = Monitor.registrar("Autosave"), mPlacar = Monitor.registrar("Placar");
        mSalvar.estado = "dormindo"; mPlacar.estado = "dormindo";
        Servicos sv = new Servicos(mundo, true, mSalvar, mPlacar);
        iniciarThread(() -> { while (!Thread.currentThread().isInterrupted()) { sv.verificarSalvar(); dormir(50); } }, "Autosave");
        iniciarThread(() -> { while (!Thread.currentThread().isInterrupted()) { sv.verificarPlacar(); dormir(50); } }, "Placar");
    }

    static void iniciarThread(Runnable r, String nome) {
        Thread t = new Thread(r, nome);
        t.setDaemon(true);
        t.start();
    }

    static void dormir(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    /** Coordena cada frame: libera os workers, espera as duas fases e faz a parte serial. */
    static void loopLogica(Mundo mundo, CyclicBarrier barreira, Monitor.Linha linha) {
        int frame = 0;
        try {
            while (!Thread.currentThread().isInterrupted()) {
                long ini = System.nanoTime();
                mundo.prepararQuadro(); // foto da lista: todos os workers usam a mesma
                barreira.await();   // 1: libera os workers para MOVER
                barreira.await();   // 2: todos moveram -> workers vão INTERAGIR
                barreira.await();   // 3: todos terminaram
                mundo.passoMundo(DT);
                mundo.msLogica = (System.nanoTime() - ini) / 1e6;
                linha.trabalho.incrementAndGet();
                if (++frame % 60 == 0)
                    Log.print(String.format("frame %d concluído: %d corpos, %d tiros (%.2f ms)",
                            frame, mundo.asteroides.size(), mundo.tiros.size(), mundo.msLogica));
                long resto = 16 - (System.nanoTime() - ini) / 1_000_000;
                if (resto > 0) dormir(resto);
            }
        } catch (InterruptedException | BrokenBarrierException e) { /* encerrando */ }
    }

    /** Uma thread por jogador: atualiza a nave, os tiros e as colisões dele, a 60 Hz, independente dos workers. */
    static void loopJogador(Mundo mundo, int id, Monitor.Linha linha) {
        int frame = 0;
        while (!Thread.currentThread().isInterrupted()) {
            long ini = System.nanoTime();
            mundo.passoJogador(id, DT);
            linha.trabalho.incrementAndGet();
            Nave n = mundo.naves[id];
            if (++frame % 120 == 0)
                Log.print(String.format("Jogador %d: pontos=%d vidas=%d %s (x=%.0f y=%.0f)", id + 1, n.pontos, n.vidas,
                        n.viva ? "viva" : "destruida", n.x, n.y));
            long resto = 16 - (System.nanoTime() - ini) / 1_000_000;
            if (resto > 0) dormir(resto);
        }
    }

    /** Piloto automático do jogador 2: "pensa" 30 vezes por segundo e mexe nas mesmas flags do teclado. */
    static void loopBot(Mundo mundo, Monitor.Linha linha) {
        int n = 0;
        while (!Thread.currentThread().isInterrupted()) {
            double d = Bot.pensar(mundo, mundo.naves[1]);
            linha.trabalho.incrementAndGet();
            if (++n % 90 == 0 && d >= 0) Log.print(String.format("Bot mirando o asteroide mais próximo (%.0f px)", d));
            dormir(33);
        }
    }

    static class Trabalhador implements Runnable {
        private final int id, total;
        private final Mundo mundo;
        private final CyclicBarrier barreira;
        private final Monitor.Linha linha;

        Trabalhador(int id, int total, Mundo mundo, CyclicBarrier barreira, Monitor.Linha linha) {
            this.id = id; this.total = total; this.mundo = mundo; this.barreira = barreira; this.linha = linha;
        }

        @Override public void run() {
            int frame = 0;
            try {
                while (!Thread.currentThread().isInterrupted()) {
                    barreira.await();
                    long t0 = System.nanoTime();
                    int qtd = mundo.moverQuadro(id, total, DT);
                    long t1 = System.nanoTime();
                    barreira.await();
                    long t2 = System.nanoTime();
                    mundo.interagirQuadro(id, total);
                    long t3 = System.nanoTime();
                    barreira.await();
                    linha.trabalho.incrementAndGet();
                    if (++frame % 60 == 0)
                        Log.print(String.format("frame %d: cuidou de %d corpos (%.2f ms de CPU)",
                                frame, qtd, ((t1 - t0) + (t3 - t2)) / 1e6));
                }
            } catch (InterruptedException | BrokenBarrierException e) { /* encerrando */ }
        }
    }
}