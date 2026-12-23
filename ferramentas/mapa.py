"""Gera src/main/resources/amongcraft/mapa.txt (piso + objetos + nomes) e uma prévia em PNG.

Piso:  ' ' vazio, '#' parede, 'x' janela, 'A' arco (passagem com parede em cima), 'D' porta, 'L' lava,
       minúscula = chão aberto, maiúscula = chão coberto (g grama, o tábua, s pedra lisa, w concreto branco, v deepslate)
Objetos: '.' nada, 'P' pedestal, 'E' botão de emergência, 'f' cerca, 'b'/'B' barril (1/2 alto), 'e' alto-forno (2),
       'i'/'I' bloco de ferro (2/1), 't' alvo, 'm' cama de lã, 'T' mesa de cartografia, 'r' lanterna do mar,
       'q' vidro ciano (2), 'n' bloco musical, 'k' estante (2), 'c' bancada, 'z' defumador, 'j' jukebox, 'h' feno
"""
import math, sys
N = 63  # índices 0..62
piso = [[' '] * N for _ in range(N)]
obj = [['.'] * N for _ in range(N)]
nomes = []

def ret(x0, z0, x1, z1, chao):
    for z in range(z0, z1 + 1):
        for x in range(x0, x1 + 1):
            borda = x in (x0, x1) or z in (z0, z1)
            if borda:
                piso[z][x] = '#'
            elif piso[z][x] == ' ' or piso[z][x] == '#':
                piso[z][x] = chao

def sala(nome, x0, z0, x1, z1, chao):
    ret(x0, z0, x1, z1, chao)
    nomes.append((nome, (x0 + x1) / 2, (z0 + z1) / 2))

def porta(x, z):
    piso[z][x] = 'D'

def o(x, z, c):
    obj[z][x] = c

def bloco(x0, z0, x1, z1, c):
    for z in range(z0, z1 + 1):
        for x in range(x0, x1 + 1):
            obj[z][x] = c

# Faixa norte (z 0..16) e sul (z 46..62): linhas de parede em x 0,16,31,46,62
sala("MOTORES", 0, 0, 16, 16, 's')
sala("ARMAS", 16, 0, 31, 16, 'o')
sala("ESCUDOS", 31, 0, 46, 16, 'w')
sala("NAVEGAÇÃO", 46, 0, 62, 16, 'o')
sala("ENFERMARIA", 0, 16, 16, 46, 'w')
sala("ADMIN", 46, 16, 62, 46, 'o')
sala("REATOR", 0, 46, 16, 62, 'V')
sala("ELÉTRICA", 16, 46, 31, 62, 'S')
sala("DEPÓSITO", 31, 46, 46, 62, 'o')
sala("COMUNICAÇÃO", 46, 46, 62, 62, 's')

# Corredor em anel (3 de largura) em volta do refeitório
for z in range(17, 46):
    for x in range(17, 46):
        piso[z][x] = 'g'
# trecho sul do anel coberto
for z in range(42, 46):
    for x in range(17, 46):
        piso[z][x] = 'G'
for z in range(17, 46):
    for x in range(42, 46):
        piso[z][x] = 'G' if z >= 30 else piso[z][x]

# Refeitório / sala de reunião (21 x 21), centro em (31, 31)
ret(21, 21, 41, 41, 'g')
nomes.append(("REFEITÓRIO", 31, 26.5))
for d in (30, 31, 32):
    piso[21][d] = piso[41][d] = piso[d][21] = piso[d][41] = 'A'

# Poço de lava com cerca
for z in range(29, 34):
    for x in range(29, 34):
        piso[z][x] = 'L'
for z in range(28, 35):
    for x in range(28, 35):
        if x in (28, 34) or z in (28, 34):
            o(x, z, 'f')
# 12 pedestais em círculo
for k in range(12):
    a = math.radians(15 + 30 * k)
    o(round(31 + 7 * math.cos(a)), round(31 + 7 * math.sin(a)), 'P')
o(24, 24, 'E')

# Portas
for (x, z) in [(16, 8), (8, 16), (23, 16), (31, 8), (39, 16), (46, 8), (54, 16), (16, 31), (8, 46), (46, 31),
               (54, 46), (16, 54), (23, 46), (31, 54), (39, 46), (46, 54), (16, 22), (46, 40)]:
    porta(x, z)

# Janelas nas paredes de fora da Navegação e do Escudos
for z in range(3, 14):
    if z % 3 != 0: piso[z][62] = 'x'
for x in range(34, 44):
    if x % 3 != 1: piso[0][x] = 'x'

# Decoração
bloco(3, 3, 5, 6, 'e'); bloco(3, 10, 5, 13, 'e'); bloco(10, 3, 12, 5, 'i')
for x in (19, 22, 25, 28): o(x, 3, 't')
bloco(19, 9, 28, 9, 'f'); o(23, 9, '.'); o(24, 9, '.')
bloco(34, 5, 36, 7, 'q'); bloco(41, 5, 43, 7, 'q'); o(38, 11, 'r')
bloco(57, 6, 59, 10, 'T'); o(52, 4, 'n'); o(52, 12, 'n')
for z in (20, 24, 28, 32, 36, 40): bloco(3, z, 5, z + 1, 'm')
o(12, 21, 'c'); o(13, 21, 'c')
bloco(52, 27, 56, 31, 'T'); bloco(59, 19, 61, 19, 'k'); bloco(59, 43, 61, 43, 'k')
bloco(6, 52, 10, 56, 'q'); bloco(7, 53, 9, 55, 'r')
# Elétrica: labirintinho de painéis
bloco(20, 49, 20, 55, 'i'); bloco(24, 52, 24, 59, 'i'); bloco(28, 49, 28, 55, 'i'); o(26, 50, 'n'); o(22, 58, 'j')
# Depósito: caixas
for (x0, z0, c) in [(34, 49, 'B'), (34, 54, 'b'), (38, 51, 'B'), (41, 49, 'b'), (41, 55, 'B'), (36, 58, 'b'), (43, 59, 'h')]:
    bloco(x0, z0, x0 + 1, z0 + 1, c)
bloco(50, 50, 52, 50, 'i'); bloco(56, 54, 58, 56, 'z'); o(59, 59, 'n')

# ---- Enfeites (versão 0.2)
# Refeitório: caminho de quartzo dos arcos até a cerca, luminárias e plantas nos cantos
for d in (30, 31, 32):
    for k in range(22, 28):
        piso[k][d] = 'q'; piso[62 - k][d] = 'q'; piso[d][k] = 'q'; piso[d][62 - k] = 'q'
for (x, z) in [(23, 39), (39, 23), (39, 39)]: o(x, z, 'U')
for (x, z) in [(22, 22), (40, 22), (22, 40), (40, 40)]: o(x, z, 'a')
# Corredor: luminárias nos cantos e plantas
for (x, z) in [(18, 18), (44, 18), (18, 44), (44, 44)]: o(x, z, 'U')
for (x, z) in [(17, 36), (45, 24), (26, 17), (36, 45), (45, 36), (17, 26)]: o(x, z, 'p')
# Motores
bloco(14, 11, 14, 13, 'F'); o(9, 12, 'W'); o(10, 12, 'W'); o(12, 9, 'U'); o(2, 8, 'K'); o(1, 15, 'p')
# Armas
o(19, 13, 'A'); o(28, 13, 'A'); o(21, 13, 'g'); o(26, 13, 'g'); o(18, 1, 'K'); o(29, 1, 'K'); o(17, 15, 'p'); o(30, 15, 'U')
# Escudos
o(35, 6, 'G'); o(42, 6, 'G'); o(33, 14, 'U'); o(44, 14, 'U'); o(32, 1, 'p'); o(45, 1, 'p')
# Navegação
bloco(60, 6, 60, 10, 'C'); o(49, 3, 'y'); o(49, 13, 'y'); o(61, 1, 'p'); o(61, 15, 'p'); o(55, 2, 'U'); o(55, 14, 'U')
# Enfermaria
o(12, 26, 'W'); o(12, 36, 'W'); o(13, 44, 'K'); o(14, 44, 'K'); o(1, 17, 'p'); o(15, 45, 'p'); o(7, 20, 'a'); o(7, 40, 'a')
o(10, 29, 'U'); bloco(9, 38, 11, 40, 'M')
# Admin
for x in (52, 54, 56): o(x, 26, 'C'); o(x, 32, 'C')
o(49, 20, 'U'); o(49, 42, 'U'); o(61, 25, 'p'); o(61, 35, 'p'); o(58, 29, 'y')
# Reator: grade em volta do núcleo e máquinas
for z in range(51, 58):
    for x in range(5, 12):
        if x in (5, 11) or z in (51, 57): o(x, z, 'x')
o(2, 48, 'D'); o(3, 48, 'O'); o(13, 60, 'O'); o(14, 60, 'D')
# Elétrica
o(18, 60, 'O'); o(19, 60, 'O'); o(30, 48, 'D'); o(22, 48, 'u'); o(26, 61, 'u'); o(17, 47, 'K')
# Depósito
o(45, 48, 'K'); o(45, 49, 'K'); o(33, 61, 'U'); bloco(39, 56, 40, 56, 'b'); o(32, 47, 'p')
# Comunicação
o(60, 48, 'N'); o(48, 60, 'N'); o(54, 48, 'u'); o(61, 52, 'K'); o(47, 47, 'p'); bloco(50, 58, 52, 58, 'i')

# ---- Puzzles (um por sala) e ventilação (versão 0.3)
estacoes = [("ADMIN", 58, 36), ("ELÉTRICA", 26, 57), ("REATOR", 13, 50), ("MOTORES", 8, 3), ("ESCUDOS", 38, 3),
            ("NAVEGAÇÃO", 54, 8), ("COMUNICAÇÃO", 54, 52), ("ARMAS", 23, 6), ("DEPÓSITO", 40, 60), ("ENFERMARIA", 13, 34),
            ("REFEITÓRIO", 36, 39)]
ventilacoes = [("MOTORES", 12, 14), ("REATOR", 2, 58), ("ELÉTRICA", 18, 50), ("ENFERMARIA", 2, 44), ("ADMIN", 48, 24),
               ("NAVEGAÇÃO", 48, 6), ("ESCUDOS", 33, 10)]
for _, x, z in estacoes:
    if obj[z][x] != '.': sys.exit(f"estação em cima de {obj[z][x]} em {x},{z}")
    o(x, z, 'Z')
for _, x, z in ventilacoes:
    if obj[z][x] != '.': sys.exit(f"ventilação em cima de {obj[z][x]} em {x},{z}")
    o(x, z, 'V')

# Confere: nada em cima de parede, porta ou lava
for z in range(N):
    for x in range(N):
        if obj[z][x] != '.' and piso[z][x] in '#xADL ':
            sys.exit(f"objeto em cima de {piso[z][x]!r} em {x},{z}")

with open(sys.argv[1], 'w', encoding='utf-8') as f:
    f.write('[piso]\n' + '\n'.join(''.join(l) for l in piso) + '\n')
    f.write('[objetos]\n' + '\n'.join(''.join(l) for l in obj) + '\n')
    f.write('[nomes]\n' + ''.join(f'{n};{x};{z}\n' for n, x, z in nomes))
    f.write('[estacoes]\n' + ''.join(f'{n};{x};{z}\n' for n, x, z in estacoes))
    f.write('[ventilacoes]\n' + ''.join(f'{n};{x};{z}\n' for n, x, z in ventilacoes))

if len(sys.argv) > 2:
    from PIL import Image, ImageDraw
    cores = {' ': (20, 20, 30), '#': (235, 230, 222), 'x': (150, 210, 240), 'A': (200, 195, 185), 'D': (120, 80, 40), 'L': (255, 120, 20),
             'g': (90, 170, 60), 'G': (60, 120, 45), 'o': (190, 150, 90), 'O': (150, 115, 70), 's': (170, 170, 170), 'S': (110, 110, 110),
             'w': (245, 245, 245), 'W': (200, 200, 200), 'q': (236, 232, 226), 'v': (70, 70, 80), 'V': (50, 50, 60)}
    ob = {'P': (255, 255, 255), 'E': (220, 30, 30), 'f': (140, 100, 50), 'b': (120, 85, 50), 'B': (90, 60, 35), 'e': (80, 80, 90), 'i': (210, 210, 215),
          'I': (210, 210, 215), 't': (230, 60, 60), 'm': (250, 250, 250), 'T': (160, 120, 70), 'r': (170, 240, 230), 'q': (40, 160, 170),
          'n': (110, 70, 40), 'k': (130, 90, 50), 'c': (160, 110, 60), 'z': (90, 90, 90), 'j': (100, 60, 40), 'h': (220, 190, 60),
          'p': (40, 140, 40), 'a': (90, 170, 80), 'U': (255, 220, 120), 'u': (255, 200, 90), 'C': (150, 110, 60), 'M': (80, 140, 50), 'g': (120, 120, 120), 'A': (60, 60, 60), 'G': (250, 220, 120), 'W': (60, 90, 200), 'K': (170, 120, 40), 'F': (100, 100, 100), 'O': (90, 90, 90), 'D': (110, 110, 110), 'Q': (240, 240, 235), 'x': (70, 70, 70), 'y': (150, 100, 50), 'N': (200, 120, 70), 'Z': (255, 0, 200), 'V': (40, 40, 40)}
    E = 12
    im = Image.new('RGB', (N * E, N * E)); d = ImageDraw.Draw(im)
    for z in range(N):
        for x in range(N):
            c = piso[z][x]
            cor = cores.get(c, (255, 0, 255))
            if c == 'D' and (x, z) in [(x0, z0) for x0 in range(N) for z0 in range(N)] and False: pass
            d.rectangle([x * E, z * E, x * E + E - 1, z * E + E - 1], fill=cor)
            if obj[z][x] != '.':
                d.rectangle([x * E + 2, z * E + 2, x * E + E - 3, z * E + E - 3], fill=ob[obj[z][x]])
    for n, x, z in nomes:
        d.text((x * E + 6 - len(n) * 3, z * E), n, fill=(0, 0, 0))
    im.save(sys.argv[2])
