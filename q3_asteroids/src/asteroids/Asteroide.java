package asteroids;

/**
 * Um corpo que flutua pelo mundo. Cada thread de atualização escreve apenas nos seus próprios corpos.
 * nivel: 3 = asteroide grande, 2 = médio, 1 = pequeno, 0 = "detrito" (inofensivo, usado como carga
 * para a demonstração de paralelismo: é movido e processado pelos workers, mas não colide com nada).
 */
public class Asteroide {
    public double x, y, vx, vy, ang, vang;
    public final double raio;
    public final int nivel;
    public final boolean detrito;
    public final double[] forma;     // fatores radiais do contorno irregular (null para detritos)
    public volatile int dono = -1;   // índice da thread que moveu o corpo (usado para colorir)
    public volatile int contatos;    // quantos corpos estão sobrepostos a este

    public Asteroide(double x, double y, double vx, double vy, double raio, double vang, int nivel, double[] forma) {
        this.x = x; this.y = y; this.vx = vx; this.vy = vy;
        this.raio = raio; this.vang = vang;
        this.nivel = nivel; this.detrito = nivel == 0; this.forma = forma;
    }

    public void mover(double dt, int w, int h) {
        x += vx * dt; y += vy * dt; ang += vang * dt;
        if (x < 0) x += w; else if (x > w) x -= w;
        if (y < 0) y += h; else if (y > h) y -= h;
    }
}