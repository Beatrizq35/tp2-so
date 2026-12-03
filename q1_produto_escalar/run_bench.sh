#!/bin/bash
# run_bench.sh - roda todos os experimentos da Questao 1 (Java) e grava resultados_<maquina>.csv
# Uso: ./run_bench.sh NOME_DA_MAQUINA        (ex.: ./run_bench.sh ruthelene)
# Requer JDK (javac e java) e python3.
# Para um teste rapido: TAMANHOS="1000 10000" ./run_bench.sh teste
set -e
cd "$(dirname "$0")"
MAQ=${1:-maquina}
REPS=${REPS:-30}   # repeticoes por configuracao (pode mudar: REPS=5 ./run_bench.sh)
javac DotprodSeq.java DotprodPar.java

# numero de nucleos logicos (Linux: nproc; macOS: sysctl)
NCPU=$(nproc 2>/dev/null || sysctl -n hw.logicalcpu 2>/dev/null || echo 4)
# nome do processador (Linux: lscpu/cpuinfo; macOS: sysctl)
CPU=$(lscpu 2>/dev/null | grep 'Model name' | sed 's/.*: *//')
[ -z "$CPU" ] && CPU=$(sysctl -n machdep.cpu.brand_string 2>/dev/null)
[ -z "$CPU" ] && CPU=$(grep -m1 'model name' /proc/cpuinfo 2>/dev/null | sed 's/.*: *//')
[ -z "$CPU" ] && CPU="desconhecido"
# quantidades de threads: 1,2,4,... ate 2*nucleos (inclui o numero de nucleos)
THREADS=$(python3 - <<PY
n=$NCPU
s={1,2,4,n,2*n}
s|={x for x in (8,16) if x<=2*n}
print(" ".join(map(str,sorted(s))))
PY
)
TAMANHOS=${TAMANHOS:-"1000 10000 100000 1000000 10000000"}   # N = tamanho do vetor

OUT="resultados_${MAQ}.csv"
{
  echo "# maquina=$MAQ"
  echo "# cpu=$CPU"
  echo "# nucleos_logicos=$NCPU"
  echo "# repeticoes=$REPS"
  echo "versao,N,threads,tempo_medio_s,tempo_min_s,checksum"
} > "$OUT"

echo ">> Sequencial"
for N in $TAMANHOS; do java DotprodSeq $N $REPS >> "$OUT"; done

echo ">> Paralelo: N x threads"
for N in $TAMANHOS; do
  for T in $THREADS; do
    echo "   N=$N T=$T"
    java DotprodPar $N $T $REPS >> "$OUT"
  done
done
echo "Pronto: $OUT"
