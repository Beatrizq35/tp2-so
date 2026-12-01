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
Testa 1000, 2000, 4000 e 8000 corpos com 1, 2, 4 e 8 threads e salva `benchmark_q3.csv` na pasta atual. Leva alguns minutos; use o notebook na tomada e sem outros programas abertos.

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

Máquina: Intel Core i3-7020U (2 núcleos físicos, 4 threads), notebook na tomada.

### Speedup (`Benchmark`, 30 frames, média de 3 repetições)

| Corpos | Ts (ms) | T=1 | T=2 | T=4 | T=8 |
|---|---|---|---|---|---|
| 1000 | 180,5 | 1,28 | 1,59 | 2,12 | 1,88 |
| 2000 | 830,1 | 1,11 | 1,78 | 1,58 | 1,61 |
| 4000 | 4653,3 | 0,94 | 1,61 | **2,70** | 2,56 |
| 8000 | 18074,6 | 0,82 | 2,20 | 2,27 | 1,28 |

Eficiência (E = S/T) com 4000 corpos: T=2 0,81; T=4 0,68; T=8 0,32. Passar de 4 threads piora porque o processador tem 4 threads de hardware. Valores com E > 1 (T=1 em 1000 e 2000 corpos; T=2 em 8000) são ruído de medição (aquecimento da JVM e do notebook).

### Responsividade no jogo (bot, salvar_ms = 1500)

| Métrica | Sequencial | Paralelo (T=2) |
|---|---|---|
| FPS (mediana) | 62 | 60 |
| Maior travada | 1019 a 1528 ms | 90 ms |
| Maior atraso do teclado | 1484 ms | 119 ms |
| Janelas de 5 s com travada > 300 ms | 128 de 195 | 0 de 91 |
| Lógica ms/frame (mediana) | 0,03 | 0,49 |

Cada salvamento congelou o sequencial por ~1,5 s e cada envio de placar por ~1,0 s. No paralelo o log mostra "o jogo CONTINUA rodando" nos mesmos eventos.

## Resultados na máquina do Jonathas

Máquina: Intel Core i3-1215U (6 núcleos, 8 processadores lógicos), 30 frames por execução, média de 3 repetições. Sp = Ts / Tp e E = Sp / nº de threads. Os números desta seção não devem ser misturados com os do i3-7020U acima.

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
## Limitações

- O jogo tem poucos asteroides (cerca de 10 a 100), então a divisão do trabalho entre workers **não acelera o jogo**: com poucos corpos a sincronização por barreira custa mais do que o ganho (por isso `Lógica ms/frame` é maior no paralelo). O ganho de desempenho foi medido no `Benchmark`, com corpos sintéticos.
- O salvamento e o envio de placar são simulados com `sleep` (permitido pelo enunciado); não gravam arquivo nem usam rede.
- Medições feitas em um notebook de 2 núcleos físicos que aquece; os números têm ruído (ver análise acima).

## Fontes e uso de IA

Código desenvolvido com apoio do assistente de IA Claude (Anthropic) para revisão, projeto das duas versões, implementação e análise dos resultados. Referências: documentação do Java (`Thread`, `ReentrantLock`, `CyclicBarrier`, Swing) e o enunciado do trabalho.