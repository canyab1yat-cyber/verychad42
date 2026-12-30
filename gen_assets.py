"""Генерирует JSON звуков, модель предмета и процедурные текстуры. Запуск из корня проекта."""
import json, random, struct, zlib, pathlib

A = pathlib.Path("src/main/resources/assets/orbital_designator")

def png(path, pixel, size=16):
    raw = b"".join(b"\0" + b"".join(bytes(pixel(x, y)) for x in range(size)) for y in range(size))
    chunk = lambda t, d: struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d))
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))

def noisy(base, amount, line):
    rnd = random.Random(sum(base))
    def pixel(x, y):
        k = rnd.randint(-amount, amount) + (line if x % 8 == 0 or y % 8 == 0 else 0)
        return [max(0, min(255, c + k)) for c in base] + [255]
    return pixel

tex = A / "textures/item"
png(tex / "metal.png", noisy((130, 140, 160), 10, -35))
png(tex / "dark.png", noisy((45, 40, 62), 6, -15))
png(tex / "glow.png", noisy((60, 250, 190), 12, 50))

def box(a, b, t):
    return {"from": a, "to": b, "faces": {f: {"uv": [0, 0, 16, 16], "texture": "#" + t}
            for f in ("north", "south", "east", "west", "up", "down")}}

elements = [
    box([7, 1, 10], [9, 7, 13], "dark"),      # рукоять
    box([7.5, 4, 8.5], [8.5, 6, 9.5], "glow"),  # спуск
    box([5.5, 7, 4], [10.5, 11, 14], "metal"),  # корпус
    box([6.5, 11, 9], [9.5, 12, 13], "dark"),
    box([7, 12, 10], [9, 13, 12], "glow"),      # прицел
    box([6.5, 8, -2], [9.5, 10, 4], "dark"),    # ствол
    box([5, 6.5, 2], [11, 11.5, 3], "glow"),    # кольца
    box([5.5, 7, 0], [10.5, 11, 1], "glow"),
    box([4, 8.5, 8], [5.5, 9.5, 13], "glow"),   # боковые ячейки
    box([10.5, 8.5, 8], [12, 9.5, 13], "glow"),
    box([7.5, 8.5, -4], [8.5, 9.5, -2], "glow"),  # излучатель
]
model = {
    "textures": {"metal": "orbital_designator:item/metal", "dark": "orbital_designator:item/dark",
                 "glow": "orbital_designator:item/glow", "particle": "orbital_designator:item/metal"},
    "elements": elements,
    "gui_light": "front",
    "display": {
        "gui": {"rotation": [25, 115, 0], "translation": [0, 0, 0], "scale": [0.8, 0.8, 0.8]},
        "ground": {"translation": [0, 2, 0], "scale": [0.5, 0.5, 0.5]},
        "fixed": {"rotation": [0, 90, 0], "scale": [0.8, 0.8, 0.8]},
        "thirdperson_righthand": {"translation": [0, 1, 0], "scale": [0.7, 0.7, 0.7]},
        "firstperson_righthand": {"translation": [1, 2, 0], "scale": [0.6, 0.6, 0.6]},
        "firstperson_lefthand": {"translation": [1, 2, 0], "scale": [0.6, 0.6, 0.6]},
    },
}
(A / "models/item/designator.json").write_text(json.dumps(model, indent=2))

def ev(name, pitch=1.0, volume=1.0):
    return {"name": "minecraft:" + name, "type": "event", "pitch": pitch, "volume": volume}

sounds = {
    "ufo_arrive": [ev("block.end_portal.spawn", 1.4, 0.8)],
    "console_beep": [ev("block.note_block.bit", 1.5)],
    "button_press": [ev("block.stone_button.click_on", 0.5)],
    "alarm": [ev("block.note_block.bit", 0.7)],
    "laser_charge": [ev("block.beacon.power_select")],
    "laser_fire": [ev("entity.warden.sonic_boom", 0.6)],
    "blast": [ev("entity.generic.explode", 0.5)],
    "zeus_shot": [ev("item.trident.thunder", 1.5)],
    "zeus_alarm": [ev("block.bell.use", 1.3)],
    "zeus_wake": [ev("entity.ravager.roar", 0.7)],
    "zeus_flight": [ev("item.elytra.flying", 1.2)],
    "zeus_charge": [ev("block.conduit.activate", 1.0)],
    "zeus_strike": [ev("entity.lightning_bolt.thunder", 1.0, 3.0)],
}
(A / "sounds.json").write_text(json.dumps({k: {"sounds": v} for k, v in sounds.items()}, indent=2))

# --- Пистолет Зевса ---
png(tex / "zeus_gold.png", noisy((232, 188, 70), 12, -28))
png(tex / "zeus_white.png", noisy((236, 232, 220), 7, -20))

def bolt(x, y):  # 4 кадра по 16 px: бегущая молния
    frame, row = y // 16, y % 16
    zig = 7 + [0, 2, 1, -1, -2, 0, 2, -1][(row // 2 + frame * 3) % 8]
    d = abs(x - zig)
    return [235, 250, 255, 255] if d < 2 else [90, 190, 255, 255] if d < 4 else [30, 80, 200, 255]

def tall_png(path, pixel, w, h):
    raw = b"".join(b"\0" + b"".join(bytes(pixel(x, y)) for x in range(w)) for y in range(h))
    chunk = lambda t, d: struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d))
    path.write_bytes(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
                     + chunk(b"IDAT", zlib.compress(raw)) + chunk(b"IEND", b""))

tall_png(tex / "zeus_bolt.png", bolt, 16, 64)
(tex / "zeus_bolt.png.mcmeta").write_text(json.dumps({"animation": {"frametime": 2, "interpolate": True}}))

gun = [
    box([6.8, 1, 10], [9.2, 7, 13], "zeus_white"),   # рукоять
    box([6.6, 0, 9.8], [9.4, 1, 13.2], "zeus_gold"),
    box([7.6, 4, 8.6], [8.4, 6, 9.4], "zeus_gold"),  # спуск
    box([7.4, 3.4, 7.6], [8.6, 4, 10], "zeus_gold"), # скоба
    box([6, 7, 4], [10, 10.5, 14], "zeus_white"),    # корпус
    box([5.7, 8.3, 6], [10.3, 9.1, 12], "zeus_bolt"),
    box([6.4, 10.5, 4], [9.6, 11.2, 14], "zeus_gold"),
    box([7, 8, -1], [9, 10, 4], "zeus_gold"),        # ствол
    box([6, 7.2, 0], [10, 10.8, 1], "zeus_white"),
    box([6.4, 7.6, 2], [9.6, 10.4, 2.6], "zeus_bolt"),
    box([7.4, 8.4, -2.4], [8.6, 9.6, -1], "zeus_bolt"),  # дуло
    box([7.6, 11.2, 11], [8.4, 14, 12], "zeus_gold"),    # лавровые "крылья"
    box([5, 10, 12], [6, 12.5, 13], "zeus_gold"),
    box([10, 10, 12], [11, 12.5, 13], "zeus_gold"),
]
zeus = dict(model, elements=gun, textures={n: "orbital_designator:item/" + n
            for n in ("zeus_gold", "zeus_white", "zeus_bolt")} | {"particle": "orbital_designator:item/zeus_gold"})
(A / "models/item/zeus_call_pistol.json").write_text(json.dumps(zeus, indent=2))
