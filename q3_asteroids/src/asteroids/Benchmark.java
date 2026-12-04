package asteroids;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Locale;
import java.util.TreeSet;
import java.util.concurrent.CyclicBarrier;

/**
 * Modo sem interface: mede Ts (sequencial), Tp (paralelo) e o speedup Sp = Ts / Tp.
 * Cuidados para a medição ser estável:
 *  - aquecimento da JVM (JIT) POR TAMANHO, por tempo, antes de medir: >= 1 s do sequencial e >= 0,5 s do
 *    paralelo para cada quantidade de threads testada;
 *  - coleta de lixo (GC) forçada antes de cada medição;
 *  - cada tempo é a MEDIANA de REPS repetições (resiste a uma repetição ruim).
 */
public class Benchmark {
    static final double DT = 1.0 / 60;
    static final int FRAMES = 30, REPS = 5;
    static final double AQUECIMENTO_S = 1.0;
    static final int[] TAMANHOS = {1000, 2000, 4000, 8000}; // nº de asteroides

    // uso: java asteroids.Benchmark   (gera benchmark_q3.csv na pasta atual)
    public static void main(String[] args) throws Exception {
        int cpus = Runtime.getRuntime().availableProcessors();
        int[] threads = threadsTestadas(cpus);
        System.out.println("CPUs disponíveis: " + cpus + " | threads: " + Arrays.toString(threads)
                + " | frames por execução: " + FRAMES + " | repetições: " + REPS + " (mediana)");

        StringBuilder csv = new StringBuilder("cpus,asteroides,threads,Ts_ms,Tp_ms,speedup\n");
        System.out.printf(Locale.US, "%-11s %-8s %-10s %-10s %-8s %-10s%n", "asteroides", "threads", "Ts (ms)", "Tp (ms)", "Sp", "variacao");
        for (int n : TAMANHOS) {
            aquecer(n, threads);
            double[] seq = new double[REPS];
            for (int r = 0; r < REPS; r++) { System.gc(); seq[r] = sequencial(n); }
            double ts = mediana(seq);
            for (int t : threads) {
                double[] par = new double[REPS];
                for (int r = 0; r < REPS; r++) { System.gc(); par[r] = paralelo(n, t); }
                double tp = mediana(par);
                double sp = ts / tp;
                // "variacao" = (maior - menor) / mediana das repetições do paralelo (só no terminal)
                System.out.printf(Locale.US, "%-11d %-8d %-10.1f %-10.1f %-8.2f %-10.2f%n", n, t, ts, tp, sp, dispersao(par));
                csv.append(String.format(Locale.US, "%d,%d,%d,%.1f,%.1f,%.2f%n", cpus, n, t, ts, tp, sp));
            }
            System.out.printf(Locale.US, "  (Ts de %d: variacao entre as %d repetições = %.2f)%n", n, REPS, dispersao(seq));
        }
        Files.writeString(Path.of("benchmark_q3.csv"), csv.toString());
        System.out.println("Resultados salvos em benchmark_q3.csv");
    }

    /** 1, 2, 4, 8, metade das CPUs e todas as CPUs (sem repetir). */
    static int[] threadsTestadas(int cpus) {
        TreeSet<Integer> s = new TreeSet<>();
        for (int t : new int[]{1, 2, 4, 8, cpus / 2, cpus}) if (t >= 1) s.add(t);
        return s.stream().mapToInt(Integer::intValue).toArray();
    }

    /** Aquecimento por tamanho: roda (sem medir) o sequencial e o paralelo com CADA quantidade de threads. */
    static void aquecer(int n, int[] threads) throws Exception {
        long fim = System.nanoTime() + (long) (AQUECIMENTO_S * 1e9);
        do { sequencial(n); } while (System.nanoTime() < fim);
        for (int t : threads) {
            fim = System.nanoTime() + (long) (AQUECIMENTO_S / 2 * 1e9);
            do { paralelo(n, t); } while (System.nanoTime() < fim);
        }
    }

    static double mediana(double[] v) {
        double[] c = v.clone();
        Arrays.sort(c);
        return c.length % 2 == 1 ? c[c.length / 2] : (c[c.length / 2 - 1] + c[c.length / 2]) / 2;
    }

    static double dispersao(double[] v) {
        double[] c = v.clone();
        Arrays.sort(c);
        return (c[c.length - 1] - c[0]) / mediana(v);
    }

    static double sequencial(int n) {
        Mundo m = new Mundo(1000, 700, n, 42L);
        long ini = System.nanoTime();
        for (int f = 0; f < FRAMES; f++) {
            m.moverAsteroides(0, 1, DT);
            m.interagirAsteroides(0, 1);
        }
        return (System.nanoTime() - ini) / 1e6;
    }

    static double paralelo(int n, int t) throws Exception {
        Mundo m = new Mundo(1000, 700, n, 42L);
        CyclicBarrier b = new CyclicBarrier(t);
        Thread[] ths = new Thread[t];
        long ini = System.nanoTime();
        for (int i = 0; i < t; i++) {
            final int id = i;
            ths[i] = new Thread(() -> {
                try {
                    for (int f = 0; f < FRAMES; f++) {
                        m.moverAsteroides(id, t, DT);
                        b.await();
                        m.interagirAsteroides(id, t);
                        b.await();
                    }
                } catch (Exception e) { throw new RuntimeException(e); }
            }, "Bench-" + i);
            ths[i].start();
        }
        for (Thread th : ths) th.join();
        return (System.nanoTime() - ini) / 1e6;
    }
}