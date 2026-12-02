package asteroids;

import java.util.List;
import java.util.Random;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Consumer;

/**
 * Estado e regras do jogo. As DUAS versões (sequencial e
 * paralela) usam esta mesma classe, então fazem exatamente o mesmo trabalho: só muda QUEM executa cada parte.
 *
 * Quem executa o quê na versão paralela:
 *   - Worker-i  : move/processa uma fatia dos corpos (moverQuadro / interagirQuadro)
 *   - Logica    : coordena os workers e cuida do mundo (ondas, partículas) -> passoMundo
 *   - Jogador-k : nave, tiros e colisões do jogador k -> passoJogador(k)
 *   - Renderizacao: pede o redesenho; Bot-2: piloto do jogador 2 (opcional)
 *
 * SINCRONIZAÇÃO: a lista de asteroides é modificada por várias threads (os dois jogadores destroem/partem
 * asteroides; a Lógica cria ondas). Todo trecho do tipo "verificar e depois alterar" fica protegido por
 * 'trava' (ReentrantLock). Sem ela, dois tiros no mesmo asteroide poderiam pontuar duas vezes e partir o
 * asteroide em 4 pedaços, e a Lógica poderia achar que a onda acabou entre o "remove" e o "add" dos filhos.
 */
public class Mundo {
    public enum Estado { JOGANDO, GAME_OVER }

    public static final double[] RAIO = {3, 11, 22, 42};   // por nível (0 = detrito)
    public static final int[] PONTOS = {0, 100, 50, 20};
    public static final int MAX_TIROS = 4;                  // por jogador
    public static final int DETRITOS_MIN = 50;             // os detritos são obrigatórios
    public static final int DETRITOS_PADRAO = 2000;

    public final int largura, altura;
    public final List<Asteroide> asteroides = new CopyOnWriteArrayList<>();
    public final List<Tiro> tiros = new CopyOnWriteArrayList<>();
    public final List<Particula> particulas = new CopyOnWriteArrayList<>();
    public final Nave[] naves;
    public volatile boolean botP2;                          // jogador 2 controlado por Bot
    public volatile Estado estado = Estado.JOGANDO;
    public volatile boolean pausado;
    public volatile int onda, recorde;
    public volatile double msLogica, avisoOnda;
    public volatile Asteroide[] quadro = new Asteroide[0]; // foto da lista, igual para todos os workers no frame
    public Consumer<String> log = s -> { };

    private final Random rnd;
    private final ReentrantLock trava = new ReentrantLock();
    private final AtomicBoolean pedidoReiniciar = new AtomicBoolean(), pedidoPausa = new AtomicBoolean();
    private double esperaOnda = -1;

    public Mundo(int largura, int altura, int detritos, long seed) { this(largura, altura, detritos, seed, 2); }

    public Mundo(int largura, int altura, int detritos, long seed, int jogadores) {
        this.largura = largura; this.altura = altura;
        this.rnd = new Random(seed);
        jogadores = Math.max(1, Math.min(2, jogadores));
        naves = new Nave[jogadores];
        for (int i = 0; i < jogadores; i++) {
            double x = jogadores == 1 ? largura / 2.0 : largura * (i + 1) / 3.0;
            naves[i] = new Nave(i, x, altura / 2.0);
            naves[i].invulneravel = 2;
        }
        novaOnda();
        for (int i = 0; i < detritos; i++) asteroides.add(novoDetrito());
    }

    // ---------- comandos vindos do teclado (só marcam o pedido; quem executa é a thread dona do dado) ----------
    public void pedirReiniciar() { pedidoReiniciar.set(true); }
    public void pedirPausa() { pedidoPausa.set(true); }

    public int melhorPontos() {
        int m = recorde;
        for (Nave n : naves) m = Math.max(m, n.pontos);
        return m;
    }

    // ---------- criação de corpos ----------

    private double fator() { return 1 + 0.08 * Math.min(onda, 10); }  // asteroides ficam mais rápidos a cada onda

    private Asteroide criarAsteroide(double x, double y, int nivel, double fatorVel) {
        double vel = (20 + rnd.nextDouble() * 35) * (1 + (3 - nivel) * 0.6) * fatorVel;
        double dir = rnd.nextDouble() * Math.PI * 2;
        double[] forma = new double[11];
        for (int i = 0; i < forma.length; i++) forma[i] = 0.72 + rnd.nextDouble() * 0.43;
        return new Asteroide(x, y, Math.cos(dir) * vel, Math.sin(dir) * vel, RAIO[nivel],
                (rnd.nextDouble() - 0.5) * 2.4, nivel, forma);
    }

    private double distanciaDasNaves(double x, double y) {
        double d = Double.MAX_VALUE;
        for (Nave n : naves) d = Math.min(d, Math.hypot(x - n.ix, y - n.iy));
        return d;
    }

    private Asteroide novoAsteroideGrande() {
        double x, y;
        int tentativas = 0;
        do {
            if (rnd.nextBoolean()) { x = rnd.nextBoolean() ? 0 : largura; y = rnd.nextDouble() * altura; }
            else { x = rnd.nextDouble() * largura; y = rnd.nextBoolean() ? 0 : altura; }
        } while (distanciaDasNaves(x, y) < 200 && ++tentativas < 50);
        return criarAsteroide(x, y, 3, fator());
    }

    /** Detrito inofensivo, em posição aleatória. */
    private Asteroide novoDetrito() {
        double raio = 2 + rnd.nextDouble() * 2.5;
        double vel = 30 + rnd.nextDouble() * 80;
        double dir = rnd.nextDouble() * Math.PI * 2;
        return new Asteroide(rnd.nextDouble() * largura, rnd.nextDouble() * altura, Math.cos(dir) * vel,
                Math.sin(dir) * vel, raio, (rnd.nextDouble() - 0.5) * 3, 0, null);
    }

    private void novaOnda() {
        trava.lock();
        try {
            onda++;
            int n = Math.min(8 + 2 * (onda - 1), 11);
            for (int i = 0; i < n; i++) asteroides.add(novoAsteroideGrande());
            avisoOnda = 2.0;
            log.accept("ONDA " + onda + ": " + n + " asteroides grandes");
        } finally { trava.unlock(); }
    }

    // ---------- Parte PARALELIZÁVEL: cada "parte" (thread) cuida de uma fatia da lista ----------

    /** A thread Lógica tira uma foto da lista; todos os workers do frame usam a MESMA foto (fatias consistentes). */
    public void prepararQuadro() { quadro = asteroides.toArray(new Asteroide[0]); }

    /** Fase 1: move a fatia 'parte' de 'partes'. Retorna quantos corpos processou. */
    public int moverAsteroides(int parte, int partes, double dt) {
        return mover(asteroides.toArray(new Asteroide[0]), parte, partes, dt);
    }

    public int moverQuadro(int parte, int partes, double dt) { return mover(quadro, parte, partes, dt); }

    private int mover(Asteroide[] a, int parte, int partes, double dt) {
        int de = (int) ((long) a.length * parte / partes);
        int ate = (int) ((long) a.length * (parte + 1) / partes);
        if (pausado) return ate - de;
        for (int i = de; i < ate; i++) { a[i].mover(dt, largura, altura); a[i].dono = parte; }
        return ate - de;
    }

    /** Fase 2 (custo O(n²)): conta sobreposições de cada corpo da fatia com todos os outros. */
    public void interagirAsteroides(int parte, int partes) { interagir(asteroides.toArray(new Asteroide[0]), parte, partes); }

    public void interagirQuadro(int parte, int partes) { interagir(quadro, parte, partes); }

    private void interagir(Asteroide[] a, int parte, int partes) {
        int de = (int) ((long) a.length * parte / partes);
        int ate = (int) ((long) a.length * (parte + 1) / partes);
        for (int i = de; i < ate; i++) {
            Asteroide ai = a[i];
            int c = 0;
            for (int j = 0; j < a.length; j++) {
                if (j == i) continue;
                double dx = ai.x - a[j].x, dy = ai.y - a[j].y, r = ai.raio + a[j].raio;
                if (dx * dx + dy * dy < r * r) c++;
            }
            ai.contatos = c;
        }
    }

    // ---------- Parte SERIAL do mundo (uma thread: Lógica) ----------

    /** Versão sequencial: um único fluxo cuida do mundo e de todos os jogadores. */
    public void passoJogo(double dt) {
        passoMundo(dt);
        for (int i = 0; i < naves.length; i++) passoJogador(i, dt);
    }

    public void passoMundo(double dt) {
        if (pedidoReiniciar.getAndSet(false)) reiniciarPartida();
        if (pedidoPausa.getAndSet(false)) pausado = !pausado;
        if (pausado) return;
        if (avisoOnda > 0) avisoOnda = Math.max(0, avisoOnda - dt);

        for (Particula q : particulas) { q.mover(dt); if (q.vida <= 0) particulas.remove(q); }

        // onda limpa -> pausa curta e nova onda (a checagem é atômica em relação a destruir/partir asteroides)
        if (estado == Estado.JOGANDO) {
            boolean existe = false;
            trava.lock();
            try { for (Asteroide a : asteroides) if (!a.detrito) { existe = true; break; } } finally { trava.unlock(); }
            if (existe) esperaOnda = -1;
            else if (esperaOnda < 0) { esperaOnda = 2.0; log.accept("Onda limpa!"); }
            else if ((esperaOnda -= dt) <= 0) { esperaOnda = -1; novaOnda(); }
        }
    }

    // ---------- Parte de CADA JOGADOR (uma thread por jogador na versão paralela) ----------

    public void passoJogador(int i, double dt) {
        if (pausado) return;
        Nave n = naves[i];
        String nome = "Jogador " + (i + 1);
        if (n.viva) {
            n.atualizar(dt, largura, altura);
            if (n.atirando && n.cooldown <= 0 && tirosDe(i) < MAX_TIROS) {
                double c = Math.cos(n.ang), s = Math.sin(n.ang);
                tiros.add(new Tiro(i, n.x + c * 14, n.y + s * 14, n.vx * 0.5 + c * 520, n.vy * 0.5 + s * 520));
                n.cooldown = 0.18;
                log.accept(nome + " atirou (tiros dele na tela: " + tirosDe(i) + ")");
            }
        } else if (estado == Estado.JOGANDO && n.vidas > 0) {
            n.respawn -= dt;
            if (n.respawn <= 0 && posicaoLivre(n)) {
                n.reiniciar(); n.viva = true; n.invulneravel = 3.0;
                log.accept(nome + " reapareceu (invulnerável por 3 s)");
            }
        }
        for (Tiro t : tiros) if (t.dono == i) { t.mover(dt, largura, altura); if (t.vida <= 0) tiros.remove(t); }

        trava.lock();   // colisões: "verificar e depois alterar" a lista compartilhada de asteroides
        try {
            for (Tiro t : tiros) {
                if (t.dono != i) continue;
                for (Asteroide a : asteroides) {
                    if (a.detrito) continue;
                    double dx = t.x - a.x, dy = t.y - a.y, r = a.raio * 0.9 + 2;
                    if (dx * dx + dy * dy < r * r) { tiros.remove(t); destruir(n, a); break; }
                }
            }
            if (n.viva && n.invulneravel <= 0) {
                for (Asteroide a : asteroides) {
                    if (a.detrito) continue;
                    if (Math.hypot(n.x - a.x, n.y - a.y) < a.raio * 0.9 + n.raio * 0.8) {
                        destruir(n, a); morrerNave(n); break;
                    }
                }
            }
        } finally { trava.unlock(); }
    }

    private int tirosDe(int jogador) {
        int c = 0;
        for (Tiro t : tiros) if (t.dono == jogador) c++;
        return c;
    }

    /** Chamado com a trava já adquirida. */
    private void destruir(Nave n, Asteroide a) {
        asteroides.remove(a);
        n.pontos += PONTOS[a.nivel];
        if (n.pontos >= n.proximaVida) {
            n.vidas++; n.proximaVida += 10000;
            log.accept("VIDA EXTRA para o Jogador " + (n.id + 1) + "! Vidas: " + n.vidas);
        }
        explodir(a.x, a.y, 5 + a.nivel * 4, 80 + a.nivel * 15);
        if (a.nivel > 1) {
            asteroides.add(criarAsteroide(a.x, a.y, a.nivel - 1, fator()));
            asteroides.add(criarAsteroide(a.x, a.y, a.nivel - 1, fator()));
        }
        log.accept("Jogador " + (n.id + 1) + " destruiu asteroide nível " + a.nivel + " (+" + PONTOS[a.nivel]
                + "). Pontos dele: " + n.pontos);
    }

    /** Chamado com a trava já adquirida. */
    private void morrerNave(Nave n) {
        n.viva = false;
        explodir(n.x, n.y, 16, 140);
        n.vidas--;
        n.respawn = 2.0;
        log.accept("Nave do Jogador " + (n.id + 1) + " destruída! Vidas: " + n.vidas);
        boolean acabou = true;
        for (Nave o : naves) if (o.vidas > 0) acabou = false;
        if (acabou) {
            estado = Estado.GAME_OVER;
            recorde = melhorPontos();
            log.accept("GAME OVER (R reinicia)");
        } else if (n.vidas <= 0) log.accept("Jogador " + (n.id + 1) + " ficou sem vidas; o outro continua");
    }

    private boolean posicaoLivre(Nave n) {
        for (Asteroide a : asteroides)
            if (!a.detrito && Math.hypot(a.x - n.ix, a.y - n.iy) < a.raio + 110) return false;
        return true;
    }

    private void explodir(double x, double y, int n, double vel) {
        for (int i = 0; i < n; i++) {
            double dir = rnd.nextDouble() * Math.PI * 2, v = vel * (0.4 + rnd.nextDouble() * 0.8);
            particulas.add(new Particula(x, y, Math.cos(dir) * v, Math.sin(dir) * v, 0.5 + rnd.nextDouble() * 0.6));
        }
    }

    private void reiniciarPartida() {
        trava.lock();
        try {
            asteroides.removeIf(a -> !a.detrito);   // os detritos continuam
            tiros.clear(); particulas.clear();
            onda = 0; esperaOnda = -1;
            for (Nave n : naves) {
                n.reiniciar(); n.viva = true; n.invulneravel = 2.0; n.respawn = 0;
                n.pontos = 0; n.vidas = 3; n.proximaVida = 10000;
            }
            estado = Estado.JOGANDO; pausado = false;
            log.accept("Nova partida!");
            novaOnda();
        } finally { trava.unlock(); }
    }
}