# Trabalho Prático 2 – Sistemas Operacionais (UFAM)
Programação paralela com threads (**Java**, classe `Thread`). Entrega: 27/11/2026 (ColabWeb).

## Estrutura
| Pasta | Conteúdo | Responsável |
|---|---|---|
| `q1_produto_escalar/` | Produto escalar sequencial e paralelo | Ruthelene |
| `q2_matrizes/` | Multiplicação de matrizes sequencial e paralela | Beatriz |
| `q3_asteroids/` | Jogo estilo Asteroids (com e sem threads) | Leticia e Jonathas |
| `resultados/q1`, `resultados/q2` | CSV gerado em cada máquina (`resultados_<nome>.csv`) | todos |
| `resultados/q3` | CSV do `Benchmark` da Q3 em cada máquina (`benchmark_q3_<nome>.csv`) | Leticia e Jonathas |
| `resultados/analise/` | Tabelas e gráficos gerados pelo `analyze.py` | quem consolida |
| `relatorio/` | Relatório em LaTeX (modelo SBC) | todos |

## Rodar os experimentos (Q1 e Q2)
Linux, macOS, WSL ou Git Bash, com JDK 11+ (`javac -version`):

    cd q2_matrizes
    ./run_bench.sh seunome        # gera resultados_seunome.csv
    mv resultados_seunome.csv ../resultados/q2/

A Questão 3 tem instruções próprias em `q3_asteroids/README.md`.

## Gerar tabelas e gráficos
    pip install pandas matplotlib tabulate
    cd resultados/analise/q2
    python3 ../../../q2_matrizes/analyze.py ../../q2/resultados_*.csv

Copie os PNGs desejados para `relatorio/prism-uploads/`. Os gráficos da Q2 têm os mesmos nomes dos da Q1: ao copiar, acrescente o prefixo `q2_` (ex.: `q2_grafico_tempo_leticia.png`) para não sobrescrever.

## Padrão combinado
Java (JDK 11+), `javac` + `java -cp bin`, até 30 execuções precedidas de aquecimento da JVM por tempo (mínimo de 1 s, não medido), mesma inicialização determinística dos dados. Referência do speedup: tempo mínimo na Q1, média na Q2 e mediana de 5 repetições na Q3.
Registrar qualquer uso de IA, site ou livro (exigência do enunciado) na seção "Registro de Fontes" do relatório.