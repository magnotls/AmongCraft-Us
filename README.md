# AmongCraft Us

Mod de Among Us para Minecraft Java **26.3** (Fabric). Todos os jogadores precisam ter o mod instalado.

## Como jogar
1. Crie um mundo novo: o tipo **AmongCraft Us** já vem escolhido. O mundo é vazio e o mapa aparece sozinho.
2. Chame os amigos (servidor ou LAN, de 3 a 12 jogadores).
3. Digite `/among iniciar`. Cada um vê se é **TRIPULANTE** ou **IMPOSTOR**.

- Todos começam com a mão vazia (slot 1). A **Corneta** fica no slot 2 e, para o impostor, a **Faca** no slot 3.
- O impostor mata com a **Faca** (recarga de 25 s) ou **joga a faca** com o botão direito (recarga de 1 minuto).
- Achou um corpo? Clique nele ou toque a **Corneta do Among** perto dele.
- O **botão vermelho** do refeitório chama uma reunião de emergência (1 por jogador).
- A reunião dura 60 s e já dá para votar desde o começo; se todos votarem, acaba antes. O menu abre sozinho (tecla **F** reabre).
  Clique no rosto e em **VOTAR**, ou em **PULAR**. O número de votos aparece em cima da cabeça.
- **Puzzles:** cada tripulante recebe um puzzle numa sala (aviso no alto da tela e brilho no bloco). Nunca dois jogadores na mesma sala.
  1 minuto para chegar e 30 s para fazer. Errar = choque (-1 coração); chegar tarde ou não terminar = -3 corações. Coração perdido não volta; zerou, morreu.
  Depois de completar, 30 s de descanso.
- **Ventilação:** o impostor clica no alçapão de ferro e escolhe a saída (recarga de 10 s).
- O mais votado cai na lava. Empate ou maioria pulando: ninguém sai.
- A tripulação vence expulsando todos os impostores; o impostor vence quando sobram tantos impostores quanto tripulantes.

## Comandos
- `/among iniciar` · `/among parar` · `/among mapa` (reconstrói o mapa)
- `/among impostor <jogador>` — escolhe o impostor da próxima partida (só quem digitou vê) · `/among impostor aleatorio` volta ao sorteio

Tempos e quantidade de impostores em `config/amongcraft.json`.
