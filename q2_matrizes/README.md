# Questão 2 – Multiplicação de matrizes (Java + Threads)

## Arquivos
- `Common.java` – inicialização determinística, checksum, tempo e formato da linha CSV
- `MatMulSeq.java` – versão sequencial (ordens de laços `ijk` e `ikj`)
- `MatMulPar.java` – versão paralela (classe `Thread`), nº de threads escolhido pelo usuário, 3 estratégias de divisão
- `run_bench.sh` – roda todos os experimentos (até 30 repetições por configuração) e gera `resultados_<maquina>.csv`
- `analyze.py` – calcula Speedup, gera `tabelas.md`, `speedup_completo.csv` e gráficos PNG
- `gerar_latex.py` – gera `tabelas_q2.tex` (tabelas do relatório) a partir do `speedup_completo.csv`

## Requisitos
JDK 11 ou superior (`javac` e `java` no PATH). Verifique com `javac -version`.

## Uso manual
    mkdir -p bin
    javac -d bin Common.java MatMulSeq.java MatMulPar.java
    java -cp bin MatMulSeq 1000 ikj 5            # N=1000, ordem ikj, 5 repetições
    java -cp bin MatMulPar 1000 4 linhas ikj 5   # N=1000, 4 threads
    java -cp bin MatMulPar 1000 4 blocos ikj 5 64  # blocos 64x64

## Experimentos (cada colega, na própria máquina)
    ./run_bench.sh nome          # ex.: ./run_bench.sh leticia
O script compila o código, detecta CPU e nº de núcleos (Linux, macOS, WSL ou Git Bash) e registra o resultado. No Windows (Git Bash) o nome da CPU não é detectado: edite a linha `# cpu=` do CSV à mão.
Depois, junte os CSVs em `../resultados/q2/` e rode, dentro de `resultados/analise/q2/`:
    pip install pandas matplotlib tabulate
    python3 ../../../q2_matrizes/analyze.py ../../q2/resultados_*.csv
    python3 ../../../q2_matrizes/gerar_latex.py

## Máquinas testadas
| Arquivo | Máquina | CPUs lógicas |
|---|---|---|
| `resultados_beatriz.csv` | Apple M3 | 8 |
| `resultados_leticia.csv` | AMD Ryzen 5 5600 (Windows 11) | 12 |
| `resultados_codespace_2vcpu.csv` | GitHub Codespaces, AMD EPYC 7763 (máquina virtual; o processador do Codespace muda entre sessões) | 2 |

Os resultados da VM têm mais ruído que os das máquinas físicas, porque o hardware é compartilhado.

## Estratégias paralelas
- `linhas`: cada thread recebe uma faixa contígua de linhas de C
- `ciclico`: linhas intercaladas (i, i+T, i+2T, ...) – melhor balanceamento
- `blocos`: C dividida em tiles BSxBS distribuídos ciclicamente

## Observações sobre Java
- **Aquecimento (JIT):** cada execução do programa repete a multiplicação *sem medir* por pelo menos 1 s antes de medir, para que o compilador JIT da JVM já tenha otimizado o código. Depois mede até 30 repetições (para após 5 se o tempo acumulado passar de 10 s, em matrizes grandes).
- **Memória:** N=2000 usa ~100 MB. Se aparecer `OutOfMemoryError`, rode com `java -Xmx2g -cp bin ...` ou reduza `TAMANHOS` no script.
- **Speedup:** Sp = Ts / Tp, com tempos **médios** (Ts = melhor sequencial para o mesmo N; a coluna `Sp_mesmo_algoritmo` usa a mesma ordem de laços).
- O checksum impresso deve ser idêntico em todas as versões (validação do resultado).