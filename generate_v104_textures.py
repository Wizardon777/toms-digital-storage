from pathlib import Path
from PIL import Image, ImageDraw

PROJECT_ROOT = Path(__file__).resolve().parent
BLOCK_TEX_DIR = PROJECT_ROOT / "src/main/resources/assets/tomsdigitalstorage/textures/block"
ITEM_TEX_DIR = PROJECT_ROOT / "src/main/resources/assets/tomsdigitalstorage/textures/item"

SIZE = 16


def new_canvas() -> tuple[Image.Image, ImageDraw.Draw]:
    img = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    return img, ImageDraw.Draw(img)


def px(draw: ImageDraw.Draw, x: int, y: int, color: tuple[int, int, int, int]) -> None:
    if 0 <= x < SIZE and 0 <= y < SIZE:
        draw.point((x, y), fill=color)


def rect(
    draw: ImageDraw.Draw,
    x0: int,
    y0: int,
    x1: int,
    y1: int,
    fill: tuple[int, int, int, int] | None = None,
    outline: tuple[int, int, int, int] | None = None,
) -> None:
    draw.rectangle((x0, y0, x1, y1), fill=fill, outline=outline)


def make_processor_block() -> Image.Image:
    """Oak/brass framed machine casing matching Disk Drive, with a cyan processor core."""
    img, draw = new_canvas()
    wood_dark = (88, 58, 22, 255)
    wood_mid = (138, 94, 38, 255)
    wood_hi = (182, 130, 58, 255)
    rivet = (30, 36, 44, 255)
    rivet_hi = (64, 76, 90, 255)
    panel_bg = (22, 26, 32, 255)
    panel_rim = (42, 50, 62, 255)
    cyan_dark = (22, 118, 138, 255)
    cyan_mid = (46, 186, 212, 255)
    cyan_hi = (128, 244, 255, 255)

    # Wood casing with top/left highlight and bottom/right shadow
    rect(draw, 0, 0, 15, 15, fill=wood_mid, outline=wood_dark)
    draw.line((1, 1, 14, 1), fill=wood_hi)
    draw.line((1, 1, 1, 14), fill=wood_hi)

    # Dark slate corner brackets matching Disk Drive
    for rx, ry in ((0, 0), (14, 0), (0, 14), (14, 14)):
        rect(draw, rx, ry, rx + 1, ry + 1, fill=rivet)
    px(draw, 1, 1, rivet_hi)
    px(draw, 14, 1, rivet_hi)

    # Recessed dark front bay
    rect(draw, 3, 3, 12, 12, fill=panel_bg, outline=panel_rim)

    # Cyan processor die & traces inside the bay
    rect(draw, 6, 6, 9, 9, fill=cyan_mid, outline=cyan_dark)
    rect(draw, 7, 7, 8, 8, fill=cyan_hi)
    for pos in (6, 9):
        draw.line((pos, 4, pos, 5), fill=cyan_dark)
        draw.line((pos, 10, pos, 11), fill=cyan_dark)
        draw.line((4, pos, 5, pos), fill=cyan_dark)
        draw.line((10, pos, 11, pos), fill=cyan_dark)

    return img


def make_overclock_upgrade() -> Image.Image:
    """Matches Auto Pickup / Interdimensional Upgrade 12x12 PCB silhouette + 3 gold pins."""
    img, draw = new_canvas()
    outline = (22, 24, 28, 255)
    # Warm amber/crimson overclock PCB palette
    pcb_dark = (118, 42, 24, 255)
    pcb_mid = (164, 62, 34, 255)
    pcb_hi = (218, 104, 56, 255)
    bolt_dark = (214, 134, 28, 255)
    bolt_mid = (248, 188, 52, 255)
    bolt_hi = (255, 240, 150, 255)
    gold_dark = (188, 132, 28, 255)
    gold_hi = (246, 202, 74, 255)

    # Exact 12x12 card frame (x: 2..13, y: 2..13) with 1px bevel
    rect(draw, 2, 2, 13, 13, fill=pcb_mid, outline=outline)
    draw.line((3, 3, 12, 3), fill=pcb_hi)
    draw.line((3, 3, 3, 12), fill=pcb_hi)
    draw.line((3, 12, 12, 12), fill=pcb_dark)
    draw.line((12, 4, 12, 12), fill=pcb_dark)

    # Exact 3 gold edge connector pins matching existing upgrade cards
    rect(draw, 4, 14, 4, 15, fill=gold_hi)
    px(draw, 4, 15, gold_dark)
    rect(draw, 6, 14, 6, 15, fill=gold_hi)
    px(draw, 6, 15, gold_dark)
    rect(draw, 8, 14, 9, 15, fill=gold_hi)
    draw.line((8, 15, 9, 15), fill=gold_dark)

    # Centered gold/white lightning bolt emblem
    bolt_pixels = [
        (8, 4, bolt_hi), (7, 5, bolt_hi), (8, 5, bolt_mid),
        (6, 6, bolt_hi), (7, 6, bolt_mid),
        (6, 7, bolt_mid), (7, 7, bolt_hi), (8, 7, bolt_mid), (9, 7, bolt_dark),
        (7, 8, bolt_mid), (8, 8, bolt_mid),
        (7, 9, bolt_mid), (8, 9, bolt_dark),
        (6, 10, bolt_mid), (7, 10, bolt_dark),
        (6, 11, bolt_dark),
    ]
    for bx, by, col in bolt_pixels:
        px(draw, bx, by, col)

    return img


def make_programmer() -> Image.Image:
    """Matches Portable Terminal wood-and-cyan handheld aesthetic with a card slot."""
    img, draw = new_canvas()
    outline = (22, 24, 28, 255)
    wood_dark = (104, 70, 26, 255)
    wood_mid = (154, 106, 42, 255)
    wood_hi = (196, 144, 64, 255)
    screen_border = (26, 30, 36, 255)
    cyan_dark = (28, 114, 126, 255)
    cyan_mid = (52, 178, 190, 255)
    cyan_hi = (132, 246, 246, 255)
    slot_bg = (34, 38, 46, 255)
    slot_hi = (88, 96, 110, 255)
    led_green = (72, 212, 86, 255)
    led_cyan = (76, 196, 242, 255)

    # Top connector port / stylus nub (matching Portable Terminal's top-right detail)
    rect(draw, 10, 1, 11, 2, fill=outline)
    px(draw, 10, 2, (190, 206, 224, 255))

    # Handheld wood body (x: 3..12, y: 2..14)
    rect(draw, 3, 2, 12, 14, fill=wood_mid, outline=outline)
    draw.line((4, 3, 11, 3), fill=wood_hi)
    draw.line((4, 3, 4, 13), fill=wood_hi)
    draw.line((4, 13, 11, 13), fill=wood_dark)
    draw.line((11, 4, 11, 13), fill=wood_dark)

    # Cyan screen matching Portable Terminal's gradient screen
    rect(draw, 5, 4, 10, 8, fill=cyan_mid, outline=screen_border)
    draw.line((6, 5, 9, 5), fill=cyan_hi)
    draw.line((6, 7, 9, 7), fill=cyan_dark)

    # Punch-card reader slot + indicator LEDs below screen
    rect(draw, 5, 10, 10, 11, fill=slot_bg)
    draw.line((6, 10, 9, 10), fill=slot_hi)
    px(draw, 5, 12, led_green)
    px(draw, 7, 12, led_cyan)

    return img


def make_punch_card() -> Image.Image:
    """Warm cream/tan data card matching the mod's storage disk shell & cyan accent."""
    img, draw = new_canvas()
    outline = (28, 30, 34, 255)
    shell_dark = (146, 124, 86, 255)
    shell_mid = (196, 172, 126, 255)
    shell_hi = (232, 212, 168, 255)
    cyan_band = (52, 174, 192, 255)
    cyan_dark = (28, 112, 128, 255)
    hole = (36, 40, 48, 255)

    # Floppy-inspired card silhouette (x: 2..13, y: 2..13) with notched top-right corner
    rect(draw, 2, 2, 13, 13, fill=shell_mid, outline=outline)
    px(draw, 13, 2, (0, 0, 0, 0))
    px(draw, 12, 2, outline)
    px(draw, 13, 3, outline)

    # Bevel highlights & shadows
    draw.line((3, 3, 11, 3), fill=shell_hi)
    draw.line((3, 3, 3, 12), fill=shell_hi)
    draw.line((3, 12, 12, 12), fill=shell_dark)
    draw.line((12, 4, 12, 12), fill=shell_dark)

    # Cyan data header strip
    draw.line((4, 5, 11, 5), fill=cyan_band)
    draw.line((4, 6, 11, 6), fill=cyan_dark)

    # Punched data holes
    for hx, hy in ((4, 8), (6, 8), (9, 8), (11, 8), (5, 10), (8, 10), (10, 10)):
        px(draw, hx, hy, hole)

    return img


def main() -> None:
    BLOCK_TEX_DIR.mkdir(parents=True, exist_ok=True)
    ITEM_TEX_DIR.mkdir(parents=True, exist_ok=True)

    outputs = {
        BLOCK_TEX_DIR / "processor.png": make_processor_block(),
        ITEM_TEX_DIR / "punch_card.png": make_punch_card(),
        ITEM_TEX_DIR / "overclock_upgrade.png": make_overclock_upgrade(),
        ITEM_TEX_DIR / "programmer.png": make_programmer(),
    }

    for path, img in outputs.items():
        img.save(path, format="PNG")
        print(f"Wrote {path.relative_to(PROJECT_ROOT)}")


if __name__ == "__main__":
    main()
