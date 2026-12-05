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

## Benchmark (speedup, sem interface)

```bash
java -cp q3_asteroids/out asteroids.Benchmark
```

Mede 30 quadros de mover e interagir os asteroides, no sequencial (Ts) e no paralelo (Tp), para 1000, 2000, 4000 e 8000 corpos sintéticos (além dos 8 asteroides da primeira onda, criados pelo `Mundo`). As quantidades de threads testadas são 1, 2, 4, 8, metade das CPUs e todas as CPUs (sem repetir): 1, 2, 4 e 8 em uma máquina de 8 CPUs; 1, 2, 4, 6, 8 e 12 em uma de 12 CPUs. O tempo paralelo inclui criar e juntar as threads.

Cuidados para a medição ser estável:
- **Aquecimento da JVM por tamanho**, antes de medir: pelo menos 1 s do sequencial e 0,5 s do paralelo para cada quantidade de threads testada.
- **Coleta de lixo forçada** (`System.gc()`) antes de cada repetição.
- Cada tempo é a **mediana de 5 repetições**.

Saída: `benchmark_q3.csv` na pasta atual, com as colunas `cpus,asteroides,threads,Ts_ms,Tp_ms,speedup`. No terminal também aparece a coluna `variacao` (diferença entre a maior e a menor repetição, dividida pela mediana), que não vai para o CSV. Leva alguns minutos; use o computador na tomada e sem outros programas abertos.

## Comandos do jogo

| Tecla | Ação |
|---|---|
| A / D, W, ESPAÇO | Jogador 1: girar, acelerar, atirar |
| ← / →, ↑, ENTER | Jogador 2: girar, acelerar, atirar (com 1 jogador ou bot, controlam o jogador 1) |
| **S** | Salvar agora (**demonstração**: congela o sequencial, não congela o paralelo) |
| P | Pausa |
| R | Reiniciar |

Regras: 3 vidas por jogador, até 4 tiros por jogador na tela, vida extra a cada 10000 pontos, invulnerabilidade ao reaparecer. Cada onda tem 8 asteroides grandes (+2 por onda, máximo 11); os asteroides ficam mais rápidos a cada onda. Cada asteroide grande se divide em dois médios e cada médio em dois pequenos, então há de 8 a, no máximo, 44 asteroides ao mesmo tempo. Pontos: grande 20, médio 50, pequeno 100. O jogo termina quando os dois jogadores ficam sem vidas.

## Threads da versão paralela

| Thread | Função |
|---|---|
| `Worker-i` | Move e processa uma fatia dos asteroides (cada um com cor própria) |
| `Logica` | Coordena o quadro com `CyclicBarrier` e cuida do mundo (ondas, partículas) |
| `Jogador-1`, `Jogador-2` | Nave, tiros e colisões de cada jogador |
| `Bot-2` | Piloto automático do jogador 2 (opcional) |
| `Renderizacao` | Pede o redesenho da tela |
| `Autosave` | Salvamento automático (a cada 15 s) e por tecla S |
| `Placar` | Envio de placar ao concluir uma onda e no fim de jogo |

A tela mostra uma tabela com o estado e o trabalho de cada thread. O log (painel direito e terminal) traz o nome da thread em cada linha.

## Sincronização

- `ReentrantLock` em `Mundo` protege os trechos "verificar e depois alterar" da lista de asteroides: colisão com divisão em filhos, criação de onda e reinício. Sem ele, dois tiros no mesmo asteroide poderiam pontuar duas vezes, e a Lógica poderia achar que a onda acabou entre o `remove` e o `add` dos filhos.
- `CyclicBarrier(T+1)` separa as etapas do quadro (3 esperas): mover, interagir e fechar o quadro.
- Comandos do teclado só marcam pedidos (`AtomicBoolean`, `volatile`); quem executa é a thread dona do dado.

## Métricas exibidas

No rodapé da janela e no terminal (uma linha `MEDIDA` por segundo): FPS, `Lógica ms/frame`, **maior travada** (maior intervalo entre dois quadros desenhados, janela de 5 s) e **atraso máximo do teclado**.

## Resultados

Os CSVs do `Benchmark` estão em `resultados/q3/`: `benchmark_q3_leticia.csv` (Ryzen 5 5600) e `benchmark_q3_jonathas.csv` (i3-1215U). Sp = Ts / Tp e E = Sp / nº de threads. Os números de uma máquina não devem ser misturados com os da outra.

Em ambas as máquinas: `Benchmark` com 30 quadros por execução, aquecimento por tamanho e mediana de 5 repetições (descritos acima), JDK Temurin 21.0.13.1, Windows 11.

### Ryzen 5 5600 (Leticia)

AMD Ryzen 5 5600 (6 núcleos físicos, 12 threads lógicas, 3,5 GHz base), Windows 11 Pro, computador de mesa na tomada com plano de energia "Alto desempenho".

| Corpos | Ts (ms) | Sp (T=1) | Sp (T=2) | Sp (T=4) | Sp (T=6) | Sp (T=8) | Sp (T=12) |
|---|---|---|---|---|---|---|---|
| 1000 | 33,5 | 0,74 | 1,34 | 2,53 | 2,43 | 2,68 | 2,69 |
| 2000 | 148,8 | 0,72 | 1,37 | 2,85 | 2,69 | 3,22 | 3,55 |
| 4000 | 760,3 | 0,81 | 1,56 | 2,79 | 2,87 | 3,48 | 4,08 |
| 8000 | 3179,9 | 0,78 | 1,59 | 2,91 | 3,33 | 3,82 | **4,61** |

| Corpos | E (T=1) | E (T=2) | E (T=4) | E (T=6) | E (T=8) | E (T=12) |
|---|---|---|---|---|---|---|
| 1000 | 0,74 | 0,67 | 0,63 | 0,40 | 0,34 | 0,22 |
| 2000 | 0,72 | 0,69 | 0,71 | 0,45 | 0,40 | 0,30 |
| 4000 | 0,81 | 0,78 | 0,70 | 0,48 | 0,44 | 0,34 |
| 8000 | 0,78 | 0,80 | 0,73 | 0,55 | 0,48 | 0,38 |

O melhor speedup foi 4,61 (8000 corpos, 12 threads). O speedup é o maior com 12 threads em todos os tamanhos e a eficiência diminui com o número de threads (há uma pequena queda de 4 para 6 threads com 1000 e 2000 corpos); com 8000 corpos, de 6 para 12 threads o speedup sobe de 3,33 para 4,61 (cerca de 38%), valor compatível com o uso das threads lógicas, o que não foi verificado diretamente.

Com 1 thread, o speedup ficou entre 0,72 e 0,81, abaixo de 1. A causa não foi identificada: em testes isolados com 4000 corpos, o paralelo com 1 thread ficou igual ao sequencial (razão de 0,92 a 1,12), o que descarta a criação da thread, a barreira e o aquecimento como explicação.

### i3-1215U (Jonathas)

Intel Core i3-1215U (6 núcleos, 8 processadores lógicos, híbrido), 3,7 GB de RAM, Windows 11 Home, notebook na tomada com o plano do fabricante (SAMSUNG MODE).

| Corpos | Ts (ms) | Sp (T=1) | Sp (T=2) | Sp (T=4) | Sp (T=8) |
|---|---|---|---|---|---|
| 1000 | 57,7 | 0,94 | 1,29 | 1,91 | 2,07 |
| 2000 | 208,1 | 0,88 | 1,99 | 2,46 | 2,44 |
| 4000 | 1118,9 | 1,14 | 2,09 | 2,28 | **2,83** |
| 8000 | 4384,4 | 0,51 | 0,72 | 0,71 | 0,83 |

| Corpos | E (T=1) | E (T=2) | E (T=4) | E (T=8) |
|---|---|---|---|---|
| 1000 | 0,94 | 0,65 | 0,48 | 0,26 |
| 2000 | 0,88 | 0,99 | 0,62 | 0,30 |
| 4000 | 1,14 | 1,04 | 0,57 | 0,35 |
| 8000 | 0,51 | 0,36 | 0,18 | 0,10 |

O melhor speedup foi 2,83 (4000 corpos, 8 threads). Com 8000 corpos, todas as configurações paralelas ficaram abaixo do sequencial (speedup entre 0,51 e 0,83; com 8 threads, 5291,0 ms contra 4384,4 ms do sequencial). Até a versão paralela com 1 thread foi quase duas vezes mais lenta (8540,5 ms), de modo que a sincronização entre threads não explica sozinha o resultado. A causa não foi identificada.

A variação relativa entre as 5 repetições do tempo sequencial foi de 0,19 a 0,46 (saída do `Benchmark` em `benchmark_saida.txt`), então as diferenças pequenas entre configurações não devem ser interpretadas.

### Responsividade no jogo (Ryzen 5 5600; bot, salvar_ms = 1500)

Execução de cerca de 115 s da versão sequencial e trecho de 54 s da paralela (2 threads), descartando os primeiros 10 s (abertura da janela).

| Métrica | Sequencial | Paralelo (T=2) |
|---|---|---|
| Maior travada da tela | 1566 ms | 21 ms |
| Maior atraso do teclado | 1509 ms | 3 ms |
| FPS mínimo | 1 (envio do placar final) | 61 |
| FPS mediano | ~40 | 62 |

No sequencial, cada salvamento parou o jogo por ~1,5 s e cada envio de placar por ~1,0 s; o log mostra "o jogo PARA e espera". No paralelo, o log mostra "o jogo CONTINUA rodando" nos mesmos eventos. O FPS menor do sequencial é atribuído ao `Timer` do Swing no Windows, então a comparação vale para travada e atraso do teclado, não para FPS.

## Limitações

- O jogo tem poucos asteroides (de 8 a, no máximo, 44), então a divisão do trabalho entre workers **não acelera o jogo**: com poucos corpos a sincronização por barreira custa mais do que o ganho (por isso `Lógica ms/frame` é maior no paralelo). O ganho de desempenho foi medido no `Benchmark`, com corpos sintéticos.
- O `Benchmark` mede apenas mover e interagir os corpos, sem desenho nem os demais serviços do jogo; o ganho de responsividade do jogo completo é mostrado pelas métricas de travada e atraso do teclado.
- O salvamento e o envio de placar são simulados com `sleep` (permitido pelo enunciado); não gravam arquivo nem usam rede.
- As medições foram feitas em dois computadores; os números não são comparáveis entre máquinas e têm ruído, em especial o ponto de T=1 no Ryzen e o de 8000 corpos no i3-1215U (causas não identificadas). A responsividade foi medida só no Ryzen.

## Fontes e uso de IA

Código desenvolvido com apoio do assistente de IA Claude (Anthropic) para revisão, projeto das duas versões, implementação e análise dos resultados. Referências: documentação do Java (`Thread`, `ReentrantLock`, `CyclicBarrier`, Swing) e o enunciado do trabalho.