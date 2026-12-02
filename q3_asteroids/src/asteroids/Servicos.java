package asteroids;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Serviços LENTOS do jogo, simulados com sleep (como o enunciado permite):
 *   - Salvar o jogo (periódico, ou na hora com a tecla S): grava o progresso em "disco".
 *   - Enviar o placar (a cada onda concluída e no fim de jogo): manda a pontuação para um "servidor".
 *
 * As DUAS versões fazem exatamente o mesmo trabalho, só muda QUEM executa:
 *   - PARALELA  : cada serviço roda na sua própria thread ("Autosave", "Placar"); o jogo continua fluindo.
 *   - SEQUENCIAL: o serviço roda DENTRO do laço do jogo; enquanto dorme, o jogo inteiro para
 *                 (nada é atualizado, nada é desenhado, o teclado não responde).
 */
public class Servicos {
    public static volatile int SALVAR_MS = 1500;     // duração simulada de um salvamento
    public static volatile int PLACAR_MS = 1000;     // duração simulada de um envio de placar
    public static final int PERIODO_SALVAR_S = 15;   // salvamento automático

    private static final AtomicBoolean pedidoSalvar = new AtomicBoolean();

    /** Tecla S: pede um salvamento imediato. */
    public static void pedirSalvar() { pedidoSalvar.set(true); }

    private final Mundo mundo;
    private final boolean emThread;
    private final Monitor.Linha linhaSalvar, linhaPlacar;
    private long proximoSalvar = System.nanoTime() + PERIODO_SALVAR_S * 1_000_000_000L;
    private int ondaEnviada = 1;
    private boolean fimEnviado;

    public Servicos(Mundo mundo, boolean emThread, Monitor.Linha linhaSalvar, Monitor.Linha linhaPlacar) {
        this.mundo = mundo; this.emThread = emThread;
        this.linhaSalvar = linhaSalvar; this.linhaPlacar = linhaPlacar;
    }

    /** Salva se passou o período ou se o jogador pediu (S). Devolve true se executou (e bloqueou quem chamou). */
    public boolean verificarSalvar() {
        boolean pedido = pedidoSalvar.getAndSet(false);
        long agora = System.nanoTime();
        if (!pedido && agora < proximoSalvar) return false;
        proximoSalvar = agora + PERIODO_SALVAR_S * 1_000_000_000L;
        executar(linhaSalvar, "GRAVANDO", SALVAR_MS,
                "Salvando o jogo (" + (pedido ? "tecla S" : "automático") + ", " + SALVAR_MS + " ms)",
                "Jogo salvo (onda " + mundo.onda + ")");
        return true;
    }

    /** Envia o placar ao concluir uma onda e ao fim de jogo. Devolve true se executou. */
    public boolean verificarPlacar() {
        int onda = mundo.onda;
        if (mundo.estado == Mundo.Estado.GAME_OVER) {
            if (fimEnviado) return false;
            fimEnviado = true;
            executar(linhaPlacar, "ENVIANDO", PLACAR_MS, "Enviando placar final (" + PLACAR_MS + " ms)", "Placar final enviado");
            return true;
        }
        fimEnviado = false;
        if (onda < ondaEnviada) ondaEnviada = onda;        // nova partida
        if (onda == ondaEnviada) return false;
        ondaEnviada = onda;
        executar(linhaPlacar, "ENVIANDO", PLACAR_MS, "Enviando placar da onda " + (onda - 1) + " (" + PLACAR_MS + " ms)",
                "Placar da onda " + (onda - 1) + " enviado");
        return true;
    }

    private void executar(Monitor.Linha linha, String estadoAtivo, int ms, String inicio, String fim) {
        Log.print(inicio + (emThread ? ": o jogo CONTINUA rodando" : ": o jogo PARA e espera"));
        linha.estado = estadoAtivo;
        try { Thread.sleep(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        linha.estado = emThread ? "dormindo" : "ativo";
        linha.trabalho.incrementAndGet();
        Log.print(fim);
    }
}