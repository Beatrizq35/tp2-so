# Questão 3 – Jogo estilo Asteroids (Java, threads × sequencial)

Responsáveis: Leticia e Jonathas

Jogo estilo Asteroids para 1 ou 2 jogadores (2 humanos, ou humano + bot), com duas versões que usam as **mesmas regras** (`Mundo.java`):

- **`MainParalelo`**: com threads (classe `Thread`).
- **`MainSequencial`**: sem threads próprias; todo o jogo roda em um único fluxo (o `Timer` da interface).

## Objetivo da demonstração

O foco do tema é **responsividade e concorrência**: mostrar o que as threads permitem que o programa sequencial não faz bem. O ganho de **desempenho** (speedup) é medido à parte, no `Benchmark`.

1. **Serviços lentos** (simulados com `sleep`): salvar o jogo e enviar o placar.
   - Na versão **paralela** cada serviço roda na sua thread (`Autosave`, `Placar`) e o jogo **continua** rodando.
   - Na **sequencial** o serviço roda dentro do laço do jogo, e o jogo inteiro **para** enquanto ele dorme (nada é atualizado nem desenhado, e o teclado não responde).
2. **Concorrência real:** cada jogador e o bot têm thread própria, e a lista de asteroides é compartilhada (sincronização com `ReentrantLock`).
3. **Threads visíveis:** tabela ao vivo na tela, cores por worker e log com o nome da thread de cada mensagem.

## Arquivos (`q3_asteroids/src/asteroids/`)

| Arquivo | Função |
|---|---|
| `MainParalelo.java` | Versão com threads (cria e inicia todas as threads) |
| `MainSequencial.java` | Versão sequencial equivalente |
| `Mundo.java` | Estado e regras do jogo (usado pelas duas versões) |
| `Nave.java`, `Asteroide.java`, `Tiro.java`, `Particula.java` | Entidades |
| `Bot.java` | Piloto automático do jogador 2 |
| `Servicos.java` | Salvar jogo e enviar placar (simulados com `sleep`) |
| `Monitor.java` | Tabela de threads exibida na tela |
| `Painel.java` | Desenho, teclado e métricas na tela |
| `Log.java` | Log com o nome da thread, no terminal e na janela |
| `Benchmark.java` | Mede Ts, Tp e speedup sem interface (gera `benchmark_q3.csv`) |

## Como compilar e rodar

Na raiz do repositório (precisa de JDK 11 ou superior):

```bash
rm -rf q3_asteroids/out && mkdir q3_asteroids/out
javac -encoding UTF-8 -d q3_asteroids/out q3_asteroids/src/asteroids/*.java
```

### Versão com threads
```bash
java -cp q3_asteroids/out asteroids.MainParalelo [threads] [jogadores] [salvar_ms]
```
- `threads`: quantidade de workers que dividem os asteroides. Sem esse argumento abre uma janela perguntando (padrão = nº de CPUs).
- `jogadores`: `1`, `2` (padrão, dois humanos) ou `bot` (jogador 1 humano e jogador 2 controlado pelo bot).
- `salvar_ms`: duração simulada do salvamento (padrão 1500; o envio de placar dura 2/3 disso).

Exemplo: `java -cp q3_asteroids/out asteroids.MainParalelo 2 bot 1500`

### Versão sequencial
```bash
java -cp q3_asteroids/out asteroids.MainSequencial [jogadores] [salvar_ms]
```
Exemplo: `java -cp q3_asteroids/out asteroids.MainSequencial bot 1500`

### Benchmark (speedup, sem interface)
```bash
java -cp q3_asteroids/out asteroids.Benchmark
```
Testa 1000, 2000, 4000 e 8000 corpos com 1, 2, 4 e 8 threads e salva `benchmark_q3.csv` na pasta atual. Leva alguns minutos; use o computador na tomada e sem outros programas abertos.

## Comandos do jogo

| Tecla | Ação |
|---|---|
| A / D, W, ESPAÇO | Jogador 1: girar, acelerar, atirar |
| ← / →, ↑, ENTER | Jogador 2: girar, acelerar, atirar (com 1 jogador ou bot, controlam o jogador 1) |
| **S** | Salvar agora (**demonstração**: congela o sequencial, não congela o paralelo) |
| P | Pausa |
| R | Reiniciar |

Regras: 3 vidas por jogador, até 4 tiros por jogador na tela, vida extra a cada 10000 pontos, invulnerabilidade ao reaparecer. Cada onda tem 8 asteroides grandes (+2 por onda, máximo 11); os asteroides ficam mais rápidos a cada onda. Pontos: grande 20, médio 50, pequeno 100. O jogo termina quando os dois jogadores ficam sem vidas.

## Threads da versão paralela

| Thread | Função |
|---|---|
| `Worker-i` | Move e processa uma fatia dos asteroides (cada um com cor própria) |
| `Logica` | Coordena o frame com `CyclicBarrier` e cuida do mundo (ondas, partículas) |
| `Jogador-1`, `Jogador-2` | Nave, tiros e colisões de cada jogador |
| `Bot-2` | Piloto automático do jogador 2 (opcional) |
| `Renderizacao` | Pede o redesenho da tela |
| `Autosave` | Salvamento automático (a cada 15 s) e por tecla S |
| `Placar` | Envio de placar ao concluir uma onda e no fim de jogo |

A tela mostra uma tabela com o estado e o trabalho de cada thread. O log (painel direito e terminal) traz o nome da thread em cada linha.

## Sincronização

- `ReentrantLock` em `Mundo` protege os trechos "verificar e depois alterar" da lista de asteroides: colisão com divisão em filhos, criação de onda e reinício. Sem ele, dois tiros no mesmo asteroide poderiam pontuar duas vezes, e a Lógica poderia achar que a onda acabou entre o `remove` e o `add` dos filhos.
- `CyclicBarrier(T+1)` separa as etapas do frame (3 esperas): mover, interagir e fechar o frame.
- Comandos do teclado só marcam pedidos (`AtomicBoolean`, `volatile`); quem executa é a thread dona do dado.

## Métricas exibidas

No rodapé da janela e no terminal (uma linha `MEDIDA` por segundo): FPS, `Lógica ms/frame`, **maior travada** (maior intervalo entre dois quadros desenhados, janela de 5 s) e **atraso máximo do teclado**.

## Resultados

Os benchmarks foram medidos em duas máquinas, descritas nas seções abaixo. Os CSVs originais estão em `resultados/q3/` (`benchmark_q3_jonathas.csv` e `benchmark_q3_leticia_1.csv` a `_3.csv`). Sp = Ts / Tp e E = Sp / nº de threads. Os números de uma máquina não devem ser misturados com os da outra.

## Resultados na máquina do Jonathas (i3-1215U)

Máquina: Intel Core i3-1215U (6 núcleos, 8 processadores lógicos), 30 frames por execução, média de 3 repetições. Sp = Ts / Tp e E = Sp / nº de threads.

### Speedup (`Benchmark`)

| Corpos | Ts (ms) | Sp (T=1) | Sp (T=2) | Sp (T=4) | Sp (T=8) |
|---|---|---|---|---|---|
| 1000 | 43,6 | 1,21 | 1,64 | 1,66 | 1,95 |
| 2000 | 193,1 | 1,32 | 2,00 | 2,02 | 2,19 |
| 4000 | 490,0 | 1,00 | 1,68 | 2,21 | **2,48** |
| 8000 | 2034,0 | 1,03 | 1,69 | 1,62 | 1,67 |

| Corpos | E (T=1) | E (T=2) | E (T=4) | E (T=8) |
|---|---|---|---|---|
| 1000 | 1,21 | 0,82 | 0,42 | 0,24 |
| 2000 | 1,32 | 1,00 | 0,51 | 0,27 |
| 4000 | 1,00 | 0,84 | 0,55 | 0,31 |
| 8000 | 1,03 | 0,85 | 0,41 | 0,21 |

O melhor speedup foi 2,48 (4000 corpos, 8 threads). Com 2 threads o aproveitamento é bom (E entre 0,82 e 1,00). A partir de 4 threads a eficiência cai, e com 8000 corpos os valores para 2, 4 e 8 threads praticamente se igualam (1,69, 1,62 e 1,67). Uma hipótese é que o i3-1215U é híbrido (2 núcleos de desempenho e 4 de eficiência), de modo que as threads além das duas primeiras caem em núcleos mais lentos; outras causas possíveis são o acesso à memória e o limite térmico do notebook.

Com 1000 e 2000 corpos, o speedup com T=1 ficou acima de 1 (1,21 e 1,32), o que não era esperado para uma única thread. Atribuímos isso ao aquecimento da JVM e ao ruído dos tamanhos pequenos, já que o Ts é medido antes e inclui o aquecimento. Com 4000 e 8000 corpos, T=1 fica em ~1,0, como esperado.

### Responsividade no jogo (bot, salvar_ms = 1500)

Execuções de 47 s (sequencial) e 37 s (paralelo, 2 threads), descartando os primeiros 10 s (abertura da janela).

| Métrica | Sequencial | Paralelo (T=2) |
|---|---|---|
| Maior travada da tela | 1568 ms | 68 ms |
| Maior atraso do teclado | 1445 ms | 13 ms |
| FPS mínimo | 7 | 58 |
| FPS mediano | 34 | 60 |

No sequencial, cada salvamento parou o jogo por ~1,5 s. No paralelo, o log mostra "o jogo CONTINUA rodando" nos mesmos eventos. O FPS do sequencial fica em ~34 porque o `Timer` do Swing no Windows dispara a cada ~30 ms; por isso a comparação vale para travada e atraso do teclado, não para FPS.

## Resultados no computador com Ryzen 5 5600

Máquina: AMD Ryzen 5 5600 (6 núcleos físicos, 12 threads lógicas, 3,5 GHz base), Windows 11 Pro, OpenJDK Temurin 21.0.13.1 (LTS), computador de mesa na tomada com plano de energia "Alto desempenho". `Benchmark` com 30 frames por execução e média de 3 repetições; o benchmark inteiro foi executado 3 vezes seguidas e a tabela mostra a **mediana** das 3 execuções (a variação entre elas chegou a ~11%).

### Speedup (`Benchmark`)

| Corpos | Ts (ms) | Sp (T=1) | Sp (T=2) | Sp (T=4) | Sp (T=8) |
|---|---|---|---|---|---|
| 1000 | 28,8 | 1,09 | 1,77 | 2,96 | 2,92 |
| 2000 | 116,0 | 0,93 | 1,64 | 3,01 | 3,60 |
| 4000 | 869,9 | 1,19 | 2,00 | 3,37 | **4,08** |
| 8000 | 2628,2 | 0,82 | 1,90 | 3,19 | 3,18 |

| Corpos | E (T=1) | E (T=2) | E (T=4) | E (T=8) |
|---|---|---|---|---|
| 1000 | 1,09 | 0,89 | 0,74 | 0,37 |
| 2000 | 0,93 | 0,82 | 0,75 | 0,45 |
| 4000 | 1,19 | 1,00 | 0,84 | 0,51 |
| 8000 | 0,82 | 0,95 | 0,80 | 0,40 |

O melhor speedup foi 4,08 (4000 corpos, 8 threads). O ganho cresce de 2 para 4 e para 8 threads em todos os tamanhos, exceto em 8000 corpos, onde 4 e 8 threads empatam em ~3,19; a eficiência cai conforme as threads aumentam. O ponto de T=1 não é confiável: deu 1,19 com 4000 corpos e 0,82 com 8000, quando o esperado era ~1,0 (a mesma conta em uma thread variou ~20% entre tamanhos). Por isso a análise se baseia em T=2, 4 e 8.

**Cautela com o ponto de 4000 corpos.** O Ts de 4000 corpos (869,9 ms) ficou cerca de 7,5 vezes acima do de 2000 corpos (116 ms), quando o esperado pelo custo quadrático seria cerca de 4 vezes, e o valor se repetiu nas 3 execuções (869,9, 869,7 e 874,2 ms). A versão paralela com 1 thread (~733 ms) também foi mais rápida que a sequencial, que faz o mesmo trabalho. Por isso o speedup de 4,08 provavelmente está inflado: em relação ao tempo com 1 thread, o ganho com 8 threads seria de cerca de 3,4. Não identificamos a causa (uma hipótese, não verificada, é o comportamento do JIT da JVM nessa faixa de tamanho). Os valores de 8000 corpos (~3,2) são mais estáveis e devem ser lidos junto com o de 4000. Não foram medidos 6 e 12 threads (6 é o número de núcleos físicos desta máquina), então não é possível dizer se o limite de ~4× vem do hardware ou do código.

### Responsividade no jogo (bot, salvar_ms = 1500)

Execuções de ~115 s (sequencial) e do trecho de t = 51 s a 105 s (paralelo, 2 threads).

| Métrica | Sequencial | Paralelo (T=2) |
|---|---|---|
| Maior travada da tela | 1566 ms | 21 ms |
| Maior atraso do teclado | 1509 ms | 3 ms |
| FPS mínimo | 1 (envio do placar final) | 61 |
| FPS mediano | ~40 | 62 |

No sequencial, cada salvamento parou o jogo por ~1,5 s e cada envio de placar por ~1,0 s; o log mostra "o jogo PARA e espera". No paralelo, o log mostra "o jogo CONTINUA rodando" nos mesmos eventos. Como nas outras máquinas, o FPS menor do sequencial (~40) se deve ao `Timer` do Swing no Windows, então a comparação vale para travada e atraso do teclado.

## Limitações

- O jogo tem poucos asteroides (cerca de 10 a 100), então a divisão do trabalho entre workers **não acelera o jogo**: com poucos corpos a sincronização por barreira custa mais do que o ganho (por isso `Lógica ms/frame` é maior no paralelo). O ganho de desempenho foi medido no `Benchmark`, com corpos sintéticos.
- O `Benchmark` mede apenas mover e interagir os corpos, sem desenho nem os demais serviços do jogo; o ganho de responsividade do jogo completo é mostrado pelas métricas de travada e atraso do teclado.
- O salvamento e o envio de placar são simulados com `sleep` (permitido pelo enunciado); não gravam arquivo nem usam rede.
- As medições foram feitas em dois computadores (um notebook com i3-1215U e um desktop com Ryzen 5 5600); os números não são comparáveis entre máquinas e têm ruído, em especial o ponto de T=1 e o de 4000 corpos no Ryzen (ver análises acima). No Ryzen não foram medidos 6 e 12 threads, e com 8000 corpos o ganho deixa de crescer nas máquinas testadas (causa não confirmada).

## Fontes e uso de IA

Código desenvolvido com apoio do assistente de IA Claude (Anthropic) para revisão, projeto das duas versões, implementação e análise dos resultados. Referências: documentação do Java (`Thread`, `ReentrantLock`, `CyclicBarrier`, Swing) e o enunciado do trabalho.