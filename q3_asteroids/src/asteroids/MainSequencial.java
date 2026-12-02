package asteroids;

import javax.swing.*;
import java.awt.BorderLayout;

/** Versão SEM threads próprias: tudo (jogo, jogadores, salvar, placar) acontece em um único fluxo (timer da interface). */
public class MainSequencial {
    static final double DT = 1.0 / 60;

    // uso: java asteroids.MainSequencial [jogadores: 1 | 2 | bot] [salvar_ms]
    //   padrões: 2 jogadores humanos, salvar_ms = 1500
    //   (salvar e enviar placar rodam DENTRO do laço: enquanto dormem, o jogo inteiro para)
    public static void main(String[] args) {
        String modo = args.length > 0 ? args[0].toLowerCase() : "2";
        if (args.length > 1) { Servicos.SALVAR_MS = Math.max(0, Integer.parseInt(args[1])); Servicos.PLACAR_MS = Servicos.SALVAR_MS * 2 / 3; }
        int j = modo.equals("1") ? 1 : 2;
        boolean bot = modo.equals("bot");
        SwingUtilities.invokeLater(() -> iniciar(j, bot));
    }

    static void iniciar(int jogadores, boolean bot) {
        Mundo mundo = new Mundo(960, 640, 0, System.nanoTime(), jogadores);
        mundo.botP2 = bot;
        mundo.log = Log::print;
        Painel painel = new Painel(mundo, "SEQUENCIAL", 0);

        JFrame f = new JFrame("Asteroids - versão SEQUENCIAL");
        f.setLayout(new BorderLayout());
        f.add(painel, BorderLayout.CENTER);
        f.add(Log.criarPainel(), BorderLayout.EAST);
        f.pack();
        f.setResizable(false);
        f.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        f.setLocationRelativeTo(null);
        f.setVisible(true);
        painel.requestFocusInWindow();
        Log.print("Iniciado SEM threads extras: tudo (mundo, jogadores, salvar e placar) em um único fluxo.");

        Monitor.Linha fluxo = Monitor.registrar("Fluxo unico");
        Servicos sv = new Servicos(mundo, false, fluxo, fluxo);

        int[] frame = {0};
        new Timer(16, e -> {
            long ini = System.nanoTime();
            int proc = mundo.moverAsteroides(0, 1, DT);
            mundo.interagirAsteroides(0, 1);
            if (bot) Bot.pensar(mundo, mundo.naves[1]);   // sem thread própria: o bot "pensa" no mesmo fluxo
            mundo.passoJogo(DT);                          // mundo + todos os jogadores, um depois do outro
            mundo.msLogica = (System.nanoTime() - ini) / 1e6;
            fluxo.trabalho.incrementAndGet();
            if (++frame[0] % 60 == 0)
                Log.print(String.format("frame %d: processou sozinho %d corpos (%.2f ms)", frame[0], proc, mundo.msLogica));
            sv.verificarSalvar();     // ações lentas rodam AQUI, no mesmo fluxo: enquanto dormem, o jogo inteiro para
            sv.verificarPlacar();
            painel.repaint();
        }).start();
    }
}