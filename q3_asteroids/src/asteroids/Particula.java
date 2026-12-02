package asteroids;

/** Fagulha de explosão (efeito visual). */
public class Particula {
    public double x, y, vx, vy, vida;
    public final double vidaMax;

    public Particula(double x, double y, double vx, double vy, double vida) {
        this.x = x; this.y = y; this.vx = vx; this.vy = vy;
        this.vida = this.vidaMax = vida;
    }

    public void mover(double dt) { x += vx * dt; y += vy * dt; vida -= dt; }
}