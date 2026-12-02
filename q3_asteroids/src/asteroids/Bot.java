package asteroids;

/** Piloto automático simples: usado quando o jogador 2 é um bot (roda na thread "Bot-2"). Mexe nas mesmas flags do teclado. */
public class Bot {
    /** Retorna a distância até o asteroide mais próximo (ou -1 se não há). */
    public static double pensar(Mundo m, Nave n) {
        if (!n.viva) { n.esq = n.dir = n.acel = n.atirando = false; return -1; }
        Asteroide alvo = null;
        double melhor = Double.MAX_VALUE;
        for (Asteroide a : m.asteroides) {
            if (a.detrito) continue;
            double d = Math.hypot(a.x - n.x, a.y - n.y);
            if (d < melhor) { melhor = d; alvo = a; }
        }
        if (alvo == null) { n.esq = n.dir = n.acel = n.atirando = false; return -1; }
        double desejado = Math.atan2(alvo.y - n.y, alvo.x - n.x);
        boolean fugir = melhor < 120 + alvo.raio;
        if (fugir) desejado += Math.PI;
        double dif = Math.atan2(Math.sin(desejado - n.ang), Math.cos(desejado - n.ang));
        n.esq = dif < -0.08;
        n.dir = dif > 0.08;
        n.atirando = !fugir && Math.abs(dif) < 0.12;
        n.acel = fugir && Math.abs(dif) < 0.5;
        return melhor;
    }
}