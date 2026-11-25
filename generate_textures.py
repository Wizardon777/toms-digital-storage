import os
import struct
import zlib

BASE_DIR = "src/main/resources/assets/tomsdigitalstorage/textures"

def write_png(path, width, height, pixels):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    raw = bytearray()
    for y in range(height):
        raw.append(0)
        for x in range(width):
            r, g, b, a = pixels[y][x]
            raw.extend((r, g, b, a))

    def chunk(tag, data):
        return struct.pack("!I", len(data)) + tag + data + struct.pack("!I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    ihdr = struct.pack("!IIBBBBB", width, height, 8, 6, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b"")
    with open(path, "wb") as f:
        f.write(png)
    print(f"Created {path}")

def make_canvas(w, h, color=(0, 0, 0, 0)):
    return [[color for _ in range(w)] for _ in range(h)]

def fill_rect(px, x0, y0, w, h, color):
    for y in range(y0, y0 + h):
        for x in range(x0, x0 + w):
            if 0 <= y < len(px) and 0 <= x < len(px):
                px[y][x] = color

def draw_bevel_box(px, x0, y0, w, h, tl, br, fill=None):
    if fill is not None:
        fill_rect(px, x0, y0, w, h, fill)
    for x in range(x0, x0 + w):
        px[y0][x] = tl
        px[y0 + h - 1][x] = br
    for y in range(y0, y0 + h):
        px[y][x0] = tl
        px[y][x0 + w - 1] = br

# Tom's Simple Storage Palette (Warm Oak Wood + Dark Iron Trim + Slate Bays)
WOOD_LIGHT = (188, 152, 98, 255)
WOOD_MID   = (162, 130, 78, 255)
WOOD_GRAIN = (138, 108, 62, 255)
WOOD_DARK  = (103, 80, 44, 255)

TRIM_LIGHT = (98, 102, 108, 255)
TRIM_MID   = (66, 70, 76, 255)
TRIM_DARK  = (38, 41, 46, 255)
RIVET      = (132, 138, 146, 255)

BAY_BG     = (26, 28, 32, 255)
BAY_SLOT   = (46, 50, 56, 255)

def draw_toms_wood_frame(px):
    # Outer oak wood border with subtle horizontal plank grain
    draw_bevel_box(px, 0, 0, 16, 16, WOOD_LIGHT, WOOD_DARK, WOOD_MID)
    for y in (1, 14):
        for x in range(2, 14, 3):
            px[y][x] = WOOD_GRAIN
    for x in (1, 14):
        for y in range(3, 13, 3):
            px[y][x] = WOOD_GRAIN
    # Dark iron corner brackets + rivets (signature Tom's Storage look)
    for cx, cy in ((0, 0), (14, 0), (0, 14), (14, 14)):
        fill_rect(px, cx, cy, 2, 2, TRIM_DARK)
    px = RIVET
    px = RIVET
    px = RIVET
    px = RIVET

# 1. white_pixel.png (1x1 pure white for BER LEDs)
write_png(f"{BASE_DIR}/block/white_pixel.png", 1, 1, [[(255, 255, 255, 255)]])

# 2. Block Top & Side (Oak wood frame + recessed iron/stone center plate)
for face in ("top", "side"):
    px = make_canvas(16, 16, WOOD_MID)
    draw_toms_wood_frame(px)
    draw_bevel_box(px, 2, 2, 12, 12, TRIM_DARK, TRIM_LIGHT, TRIM_MID)
    # Subtle wood/iron cross-brace on side/top
    fill_rect(px, 3, 7, 10, 2, (54, 58, 64, 255))
    write_png(f"{BASE_DIR}/block/disk_drive_{face}.png", 16, 16, px)

# 3. Block Front (Oak frame + 8 dark slate drive bays aligned with BER LEDs)
front = make_canvas(16, 16, WOOD_MID)
draw_toms_wood_frame(front)
fill_rect(front, 2, 2, 12, 12, BAY_BG)
# Center vertical divider in dark iron trim
fill_rect(front, 7, 2, 2, 12, TRIM_MID)
for row in range(4):
    by = 3 + row * 3
    for col in range(2):
        bx = 3 + col * 6
        fill_rect(front, bx, by, 4, 2, BAY_SLOT)
        front[by][bx] = (16, 18, 22, 255)  # LED socket at (3,y) and (9,y)
write_png(f"{BASE_DIR}/block/disk_drive_front.png", 16, 16, front)

# 4. Item Textures (Warm oak & dark iron casing + Vanilla-inspired tier colors)
TIERS = {
    "1k":  ((195, 75, 65, 255),  (245, 130, 120, 255)),  # Redstone/Quartz Red
    "4k":  ((228, 178, 42, 255), (255, 224, 112, 255)),  # Gold
    "16k": ((62, 208, 204, 255), (155, 248, 245, 255)),  # Diamond
    "64k": ((45, 168, 135, 255), (110, 225, 190, 255)),  # Ender Pearl Teal
}

# Storage Housing (Warm oak cartridge shell with iron shutter)
housing = make_canvas(16, 16)
draw_bevel_box(housing, 2, 1, 12, 14, WOOD_LIGHT, WOOD_DARK, WOOD_MID)
fill_rect(housing, 4, 2, 8, 4, RIVET)
fill_rect(housing, 5, 3, 2, 2, TRIM_DARK)
fill_rect(housing, 4, 8, 8, 5, TRIM_DARK)
write_png(f"{BASE_DIR}/item/storage_housing.png", 16, 16, housing)

for tier, (main_c, hi_c) in TIERS.items():
    # Storage Part (Quartz/Redstone core framed in dark iron)
    part = make_canvas(16, 16)
    draw_bevel_box(part, 3, 3, 10, 10, TRIM_LIGHT, TRIM_DARK, TRIM_MID)
    fill_rect(part, 5, 5, 6, 6, main_c)
    fill_rect(part, 6, 6, 2, 2, hi_c)
    write_png(f"{BASE_DIR}/item/{tier}_storage_part.png", 16, 16, part)

    # Storage Disk (Oak housing + tier-colored label plate)
    disk = [row[:] for row in housing]
    fill_rect(disk, 4, 8, 8, 5, main_c)
    fill_rect(disk, 5, 9, 6, 1, hi_c)
    disk = hi_c
    write_png(f"{BASE_DIR}/item/{tier}_storage_disk.png", 16, 16, disk)

# 5. GUI Background (256x256, active area 176x188 with Tom's warm wood outer trim)
gui = make_canvas(256, 256, (0, 0, 0, 0))
PANEL_BG = (198, 198, 198, 255)
WHITE = (255, 255, 255, 255)
DARK = (85, 85, 85, 255)
SLOT_BORDER_TL = (55, 55, 55, 255)
SLOT_BG = (139, 139, 139, 255)

draw_bevel_box(gui, 0, 0, 176, 188, WOOD_LIGHT, WOOD_DARK, PANEL_BG)
draw_bevel_box(gui, 1, 1, 174, 186, WOOD_MID, WOOD_GRAIN)
draw_bevel_box(gui, 2, 2, 172, 184, WHITE, DARK)

# Capacity bar well at (15, 17, 14x72) -> inner (16, 18, 12x70)
draw_bevel_box(gui, 15, 17, 14, 72, SLOT_BORDER_TL, WHITE, (38, 41, 46, 255))
for pct_y in (35, 53, 70):
    gui[pct_y] = (120, 120, 120, 255)
    gui[pct_y] = (120, 120, 120, 255)

# 8 Disk Slots (2 cols x 4 rows at inner x=80,98; y=18,36,54,72)
for row in range(4):
    for col in range(2):
        sx = 79 + col * 18
        sy = 17 + row * 18
        draw_bevel_box(gui, sx, sy, 18, 18, SLOT_BORDER_TL, WHITE, (118, 114, 108, 255))

# Player Inventory (3x9 at inner x=8+col*18, y=106+row*18)
for row in range(3):
    for col in range(9):
        draw_bevel_box(gui, 7 + col * 18, 105 + row * 18, 18, 18, SLOT_BORDER_TL, WHITE, SLOT_BG)

# Player Hotbar (1x9 at inner x=8+col*18, y=164)
for col in range(9):
    draw_bevel_box(gui, 7 + col * 18, 163, 18, 18, SLOT_BORDER_TL, WHITE, SLOT_BG)

write_png(f"{BASE_DIR}/gui/disk_drive.png", 256, 256, gui)
