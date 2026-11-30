package asteroids;

import javax.swing.*;
import java.awt.*;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.geom.Path2D;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Desenha o jogo (visual vetorial, como no Atari) e trata o teclado. Roda na thread de interface (EDT). */
public class Painel extends JPanel {
    private static final Font F_GRANDE = new Font(Font.MONOSPACED, Font.BOLD, 28);
    private static final Font F_TITULO = new Font(Font.MONOSPACED, Font.BOLD, 56);
    private static final Font F_MEDIA = new Font(Font.MONOSPACED, Font.BOLD, 20);
    private static final Font F_PEQ = new Font(Font.MONOSPACED, Font.BOLD, 12);

    private final Mundo mundo;
    private final String modo;
    private final int threads; // 0 = versão sequencial
    private int quadros, fps, tick;
    private long ultimo = System.nanoTime();
    private double somaLogica; private int amostras, seg;

    // Métricas de responsividade (janelas de 5 s): maior intervalo entre dois quadros desenhados
    // ("travada") e maior atraso entre apertar uma tecla e o jogo receber o evento.
    private long ultimoQuadro = System.nanoTime(), inicioJanela = System.nanoTime();
    private double travadaAtual, travadaAnterior, tecladoAtual, tecladoAnterior;

    // Tratamento de teclas: no Linux, segurar uma tecla gera pares "solta/aperta" (auto-repeat).
    // Por isso a soltura só vale depois de 20 ms sem uma nova apertada da mesma tecla.
    private final Set<Integer> baixo = new HashSet<>();
    private final Map<Integer, Timer> soltando = new HashMap<>();

    public Painel(Mundo mundo, String modo, int threads) {
        this.mundo = mundo; this.modo = modo; this.threads = threads;
        setPreferredSize(new Dimension(mundo.largura, mundo.altura));
        setBackground(Color.BLACK);
        setFocusable(true);
        setFocusTraversalKeysEnabled(false);
        addKeyListener(new KeyAdapter() {
            @Override public void keyPressed(KeyEvent e) {
                int c = e.getKeyCode();
                double atraso = System.currentTimeMillis() - e.getWhen();
                if (atraso >= 0 && atraso < 60_000) tecladoAtual = Math.max(tecladoAtual, atraso);
                Timer t = soltando.remove(c);
                if (t != null) t.stop();                       // era só auto-repeat
                if (baixo.add(c)) tecla(c, true);
            }
            @Override public void keyReleased(KeyEvent e) {
                int c = e.getKeyCode();
                Timer t = new Timer(20, ev -> { soltando.remove(c); baixo.remove(c); tecla(c, false); });
                t.setRepeats(false);
                Timer antigo = soltando.put(c, t);
                if (antigo != null) antigo.stop();
                t.start();
            }
        });
    }

    private void tecla(int code, boolean down) {
        Nave[] ns = mundo.naves;
        Nave p1 = ns[0];
        // Com 2 jogadores humanos, as setas controlam o jogador 2; com 1 jogador (ou bot no P2), controlam o jogador 1.
        boolean doisHumanos = ns.length > 1 && !mundo.botP2;
        Nave p2 = doisHumanos ? ns[1] : ns[0];
        switch (code) {
            case KeyEvent.VK_A: p1.esq = down; break;
            case KeyEvent.VK_D: p1.dir = down; break;
            case KeyEvent.VK_W: p1.acel = down; break;
            case KeyEvent.VK_SPACE: p1.atirando = down; break;
            case KeyEvent.VK_LEFT: p2.esq = down; break;
            case KeyEvent.VK_RIGHT: p2.dir = down; break;
            case KeyEvent.VK_UP: p2.acel = down; break;
            case KeyEvent.VK_ENTER: p2.atirando = down; break;
            case KeyEvent.VK_S: if (down) Servicos.pedirSalvar(); break;   // demonstração: salvar agora
            case KeyEvent.VK_P: if (down) mundo.pedirPausa(); break;
            case KeyEvent.VK_R: if (down) mundo.pedirReiniciar(); break;
            default:
        }
    }

    @Override protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);
        Graphics2D g = (Graphics2D) g0;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setStroke(new BasicStroke(1.5f));
        tick++;

        int reais = 0;
        for (Asteroide a : mundo.asteroides) {
            reais++;
            g.setColor(threads > 0 ? cor(a.dono, 0.45f) : Color.WHITE);   // colorido conforme o worker que o moveu
            g.draw(contorno(a));
        }

        for (Tiro t : mundo.tiros) { g.setColor(corJogador(t.dono)); g.fillRect((int) t.x - 1, (int) t.y - 1, 3, 3); }

        for (Particula q : mundo.particulas) {
            int al = (int) Math.max(0, Math.min(255, 255 * q.vida / q.vidaMax));
            g.setColor(new Color(255, 255, 255, al));
            g.drawLine((int) q.x, (int) q.y, (int) (q.x - q.vx * 0.04), (int) (q.y - q.vy * 0.04));
        }

        for (Nave n : mundo.naves) {
            if (!n.viva || (n.invulneravel > 0 && (tick / 4) % 2 != 0)) continue;
            g.setColor(corJogador(n.id));
            desenharNave(g, n.x, n.y, n.ang, 1.0);
        }

        quadros++;
        somaLogica += mundo.msLogica; amostras++;
        long agora = System.nanoTime();
        travadaAtual = Math.max(travadaAtual, (agora - ultimoQuadro) / 1e6);
        ultimoQuadro = agora;
        if (agora - inicioJanela >= 5_000_000_000L) {
            travadaAnterior = travadaAtual; tecladoAnterior = tecladoAtual;
            travadaAtual = 0; tecladoAtual = 0; inicioJanela = agora;
        }
        if (agora - ultimo >= 1_000_000_000L) {
            fps = quadros; quadros = 0; ultimo = agora;
            // Medição para o relatório: uma linha por segundo no terminal (não vai para o painel de log)
            System.out.printf("MEDIDA t=%ds modo=%s threads=%d fps=%d logica_ms=%.2f travada_ms=%.0f teclado_ms=%.0f%n",
                    ++seg, threads > 0 ? "PARALELO" : "SEQUENCIAL", threads, fps, somaLogica / Math.max(1, amostras),
                    Math.max(travadaAtual, travadaAnterior), Math.max(tecladoAtual, tecladoAnterior));
            somaLogica = 0; amostras = 0;
        }

        desenharInterface(g, reais);
        Toolkit.getDefaultToolkit().sync(); // evita animação travada no Linux (X11)
    }

    private Path2D.Double contorno(Asteroide a) {
        Path2D.Double p = new Path2D.Double();
        int k = a.forma.length;
        for (int i = 0; i < k; i++) {
            double ang = a.ang + i * 2 * Math.PI / k, r = a.raio * a.forma[i];
            double px = a.x + Math.cos(ang) * r, py = a.y + Math.sin(ang) * r;
            if (i == 0) p.moveTo(px, py); else p.lineTo(px, py);
        }
        p.closePath();
        return p;
    }

    private void desenharNave(Graphics2D g, double x, double y, double a, double s) {
        Path2D.Double p = new Path2D.Double();
        p.moveTo(x + Math.cos(a) * 14 * s, y + Math.sin(a) * 14 * s);
        p.lineTo(x + Math.cos(a + 2.6) * 11 * s, y + Math.sin(a + 2.6) * 11 * s);
        p.lineTo(x + Math.cos(a + Math.PI) * 5 * s, y + Math.sin(a + Math.PI) * 5 * s);
        p.lineTo(x + Math.cos(a - 2.6) * 11 * s, y + Math.sin(a - 2.6) * 11 * s);
        p.closePath();
        g.draw(p);
    }

    private static Color corJogador(int id) { return id == 0 ? Color.WHITE : new Color(110, 230, 255); }

    private void desenharInterface(Graphics2D g, int reais) {
        int w = getWidth(), h = getHeight();
        Nave[] ns = mundo.naves;
        for (Nave n : ns) {
            boolean dir = n.id == 1;
            g.setColor(corJogador(n.id));
            g.setFont(F_GRANDE);
            String pts = String.format("%05d", n.pontos);
            g.drawString(pts, dir ? w - 20 - g.getFontMetrics().stringWidth(pts) : 20, 36);
            for (int i = 0; i < Math.min(n.vidas, 10); i++)
                desenharNave(g, dir ? w - 28 - i * 22 : 28 + i * 22, 62, -Math.PI / 2, 0.8);
            g.setFont(F_PEQ);
            String nome = "J" + (n.id + 1) + (n.id == 1 && mundo.botP2 ? " (BOT)" : "");
            g.drawString(nome, dir ? w - 20 - g.getFontMetrics().stringWidth(nome) : 20, 80);
        }
        g.setColor(Color.WHITE);
        g.setFont(F_MEDIA);
        centro(g, String.format("REC %05d", mundo.melhorPontos()), 28, w);
        g.setFont(F_PEQ);
        centro(g, "ONDA " + mundo.onda, 46, w);

        if (mundo.avisoOnda > 0 && mundo.estado == Mundo.Estado.JOGANDO) {
            g.setFont(F_GRANDE);
            centro(g, "ONDA " + mundo.onda, h / 2 - 90, w);
        }
        if (mundo.estado == Mundo.Estado.GAME_OVER) {
            g.setFont(F_TITULO);
            centro(g, "GAME OVER", h / 2 - 20, w);
            g.setFont(F_MEDIA);
            if (ns.length > 1) {
                int a = ns[0].pontos, b = ns[1].pontos;
                centro(g, "J1: " + a + "    J2: " + b, h / 2 + 24, w);
                centro(g, a == b ? "Empate!" : "Vencedor: Jogador " + (a > b ? 1 : 2), h / 2 + 52, w);
            } else centro(g, "Pontos: " + ns[0].pontos + "    Recorde: " + mundo.melhorPontos(), h / 2 + 24, w);
            if ((tick / 30) % 2 == 0) centro(g, "Pressione R para jogar novamente", h / 2 + 90, w);
        } else if (mundo.pausado) {
            g.setFont(F_TITULO);
            centro(g, "PAUSADO", h / 2, w);
        }

        g.setFont(F_PEQ);
        g.setColor(new Color(200, 200, 200));
        g.drawString("Modo: " + modo + (threads > 0 ? " (" + threads + " workers + 1 thread por jogador)" : " (1 thread só)")
                + "   FPS: " + fps + "   Lógica: " + String.format("%.2f", mundo.msLogica) + " ms/frame", 10, h - 55);
        g.drawString("Asteroides: " + reais + "   [P] pausa   [R] reiniciar   [S] salvar agora", 10, h - 40);
        double trav = Math.max(travadaAtual, travadaAnterior), tec = Math.max(tecladoAtual, tecladoAnterior);
        g.setColor(trav > 300 ? new Color(255, 110, 110) : new Color(200, 200, 200));
        g.drawString(String.format("Maior travada (5 s): %.0f ms   Atraso máx. do teclado: %.0f ms", trav, tec), 10, h - 70);
        g.setColor(new Color(200, 200, 200));
        if (ns.length > 1 && !mundo.botP2) {
            g.drawString("J1: A/D girar, W acelerar, ESPAÇO atirar", 10, h - 25);
            g.drawString("J2: setas esq/dir girar, seta cima acelerar, ENTER atirar", 10, h - 10);
        } else {
            g.drawString("Setas ou A/D/W: girar e acelerar | ESPAÇO ou ENTER: atirar", 10, h - 25);
            if (mundo.botP2) g.drawString("Jogador 2 é um BOT (thread Bot-2)", 10, h - 10);
        }

        // Tabela de threads (ao vivo): nome, estado e quantidade de trabalho feito
        int x = w - 226, y = 100;
        g.setColor(Color.WHITE);
        g.drawString(threads > 0 ? "THREADS (estado / trabalho)" : "FLUXO ÚNICO (estado / trabalho)", x, y);
        y += 16;
        for (Monitor.Linha l : Monitor.linhas()) {
            g.setColor(l.dono >= 0 ? cor(l.dono, 1f) : new Color(150, 150, 150));
            g.fillRect(x - 12, y - 9, 8, 8);
            boolean ocupado = l.estado.equals(l.estado.toUpperCase()) && !l.estado.equals("ativo");
            g.setColor(ocupado ? new Color(255, 200, 80) : Color.WHITE);
            g.drawString(String.format("%-12s %-9s %7d", l.nome, l.estado, l.trabalho.get()), x, y);
            y += 14;
        }
    }

    private void centro(Graphics2D g, String s, int y, int w) {
        g.drawString(s, (w - g.getFontMetrics().stringWidth(s)) / 2, y);
    }

    private Color cor(int dono, float sat) {
        if (threads == 0 || dono < 0) return Color.LIGHT_GRAY;
        return Color.getHSBColor((float) dono / Math.max(threads, 1), sat, 1f);
    }
}