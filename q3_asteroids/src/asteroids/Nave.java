package asteroids;

/** Nave de um jogador. Cada jogador tem sua própria pontuação, vidas e (na versão paralela) sua própria thread. */
public class Nave {
    public final int id;
    public double x, y, vx, vy, ang = -Math.PI / 2;
    public double cooldown, invulneravel, respawn;
    public final double raio = 10;
    public volatile boolean viva = true;
    // escritas pela thread de interface (teclado) ou pelo Bot, lidas pela thread do jogador
    public volatile boolean esq, dir, acel, atirando;
    public volatile int pontos, vidas = 3;
    public int proximaVida = 10000;
    public final double ix, iy;

    static final double GIRO = 4.6;        // rad/s
    static final double EMPUXO = 230;      // px/s²
    static final double ATRITO = 0.70;     // fração da velocidade que sobra após 1 s (inércia bem leve)
    static final double VMAX = 420;        // px/s

    public Nave(int id, double x, double y) { this.id = id; this.x = ix = x; this.y = iy = y; }

    public void reiniciar() { x = ix; y = iy; vx = vy = 0; ang = -Math.PI / 2; cooldown = 0; }

    public void atualizar(double dt, int w, int h) {
        if (esq) ang -= GIRO * dt;
        if (dir) ang += GIRO * dt;
        if (acel) { vx += Math.cos(ang) * EMPUXO * dt; vy += Math.sin(ang) * EMPUXO * dt; }
        double atrito = Math.pow(ATRITO, dt);
        vx *= atrito; vy *= atrito;
        double v = Math.hypot(vx, vy);
        if (v > VMAX) { vx *= VMAX / v; vy *= VMAX / v; }
        x += vx * dt; y += vy * dt;
        if (x < 0) x += w; else if (x > w) x -= w;
        if (y < 0) y += h; else if (y > h) y -= h;
        if (cooldown > 0) cooldown -= dt;
        if (invulneravel > 0) invulneravel -= dt;
    }
}