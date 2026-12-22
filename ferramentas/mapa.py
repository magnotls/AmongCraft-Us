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

# Confere: nada em cima de parede, porta ou lava
for z in range(N):
    for x in range(N):
        if obj[z][x] != '.' and piso[z][x] in '#xADL ':
            sys.exit(f"objeto em cima de {piso[z][x]!r} em {x},{z}")

with open(sys.argv[1], 'w', encoding='utf-8') as f:
    f.write('[piso]\n' + '\n'.join(''.join(l) for l in piso) + '\n')
    f.write('[objetos]\n' + '\n'.join(''.join(l) for l in obj) + '\n')
    f.write('[nomes]\n' + ''.join(f'{n};{x};{z}\n' for n, x, z in nomes))

if len(sys.argv) > 2:
    from PIL import Image, ImageDraw
    cores = {' ': (20, 20, 30), '#': (235, 230, 222), 'x': (150, 210, 240), 'A': (200, 195, 185), 'D': (120, 80, 40), 'L': (255, 120, 20),
             'g': (90, 170, 60), 'G': (60, 120, 45), 'o': (190, 150, 90), 'O': (150, 115, 70), 's': (170, 170, 170), 'S': (110, 110, 110),
             'w': (245, 245, 245), 'W': (200, 200, 200), 'v': (70, 70, 80), 'V': (50, 50, 60)}
    ob = {'P': (255, 255, 255), 'E': (220, 30, 30), 'f': (140, 100, 50), 'b': (120, 85, 50), 'B': (90, 60, 35), 'e': (80, 80, 90), 'i': (210, 210, 215),
          'I': (210, 210, 215), 't': (230, 60, 60), 'm': (250, 250, 250), 'T': (160, 120, 70), 'r': (170, 240, 230), 'q': (40, 160, 170),
          'n': (110, 70, 40), 'k': (130, 90, 50), 'c': (160, 110, 60), 'z': (90, 90, 90), 'j': (100, 60, 40), 'h': (220, 190, 60)}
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
