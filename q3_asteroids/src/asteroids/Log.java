package asteroids;

import javax.swing.*;
import java.awt.*;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Log thread-safe: imprime no console e na janela, sempre com o nome da thread que gerou a mensagem.
 * As linhas da janela são acumuladas numa fila e escritas em lote a cada 150 ms (um invokeLater por
 * linha engasgava a thread de interface e derrubava o FPS do jogo).
 */
public class Log {
    private static JTextArea area;
    private static final ConcurrentLinkedQueue<String> fila = new ConcurrentLinkedQueue<>();

    public static JScrollPane criarPainel() {
        JTextArea a = new JTextArea();
        area = a;
        a.setEditable(false);
        a.setFocusable(false);                      // o foco fica sempre no jogo
        a.setLineWrap(false);
        a.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11));
        a.setBackground(new Color(20, 20, 30));
        a.setForeground(new Color(180, 255, 180));
        JScrollPane sp = new JScrollPane(a);
        sp.setFocusable(false);
        sp.getVerticalScrollBar().setFocusable(false);
        sp.getHorizontalScrollBar().setFocusable(false);
        sp.setPreferredSize(new Dimension(400, 640));

        new Timer(150, e -> {
            if (fila.isEmpty()) return;
            StringBuilder sb = new StringBuilder();
            String l;
            int n = 0;
            while ((l = fila.poll()) != null) { if (++n > 120) continue; sb.append(l).append('\n'); } // descarta excesso
            a.append(sb.toString());
            int linhas = a.getLineCount();
            if (linhas > 300) {
                try { a.replaceRange("", 0, a.getLineStartOffset(linhas - 200)); } catch (Exception ex) { }
            }
            a.setCaretPosition(a.getDocument().getLength());
        }).start();
        return sp;
    }

    public static void print(String msg) {
        String linha = "[" + Thread.currentThread().getName() + "] " + msg;
        System.out.println(linha);
        if (area != null) fila.add(linha);
    }
}