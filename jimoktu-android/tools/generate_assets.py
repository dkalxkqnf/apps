#!/usr/bin/env python3
"""지목투 — 브랜드 에셋 생성기 (Pillow + numpy)

생성물:
  - store_assets/icon_512.png                  (플레이스토어 앱 아이콘 512x512)
  - store_assets/feature_graphic_1024x500.png  (플레이스토어 상단 그래픽)
  - store_assets/widget_preview_600x300.png    (위젯 미리보기)
  - app/src/main/res/mipmap-*/ic_launcher(.png) + ic_launcher_round.png
  - app/src/main/res/drawable/widget_preview.png

실행:  python3 tools/generate_assets.py
"""
import math
import os

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES = os.path.join(ROOT, "app", "src", "main", "res")
STORE = os.path.join(ROOT, "store_assets")
FONT_KR = "/usr/share/fonts/pickle-hwp/NotoSansCJKkr-Regular.ttf"

# 팔레트
CREAM = (250, 246, 240)
CARD = (255, 255, 255)
TEXT = (43, 36, 32)
QUIET = (122, 110, 101)
KEY = (255, 122, 89)
HERO_A = (255, 154, 118)
HERO_B = (255, 122, 89)
HERO_C = (244, 96, 126)
RED, RED_BG = (232, 93, 93), (255, 234, 234)
AMBER, AMBER_BG = (217, 130, 43), (255, 243, 224)
GREEN, GREEN_BG = (47, 158, 119), (230, 247, 240)


def hex_to_rgb(h):
    h = h.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def linear_gradient(size, stops, angle_deg=135):
    """CSS 각도 기준(0=위, 90=오른쪽) 선형 그라데이션. stops=[(offset, (r,g,b)), ...]"""
    w, h = size
    yy, xx = np.mgrid[0:h, 0:w].astype(np.float32)
    rad = math.radians(angle_deg)
    dx, dy = math.sin(rad), -math.cos(rad)
    proj = (xx / max(w - 1, 1)) * dx + (yy / max(h - 1, 1)) * dy
    proj = (proj - proj.min()) / max(proj.max() - proj.min(), 1e-6)
    out = np.zeros((h, w, 3), dtype=np.float32)
    for i in range(len(stops) - 1):
        o0, c0 = stops[i]
        o1, c1 = stops[i + 1]
        mask = (proj >= o0) & (proj <= o1)
        t = np.clip((proj - o0) / max(o1 - o0, 1e-6), 0, 1)
        t = (t * t * (3 - 2 * t)).astype(np.float32)
        for ch in range(3):
            out[..., ch] = np.where(mask, c0[ch] + (c1[ch] - c0[ch]) * t, out[..., ch])
        if i == 0:
            out[proj < o0] = c0
        if i == len(stops) - 2:
            out[proj > o1] = c1
    return Image.fromarray(out.clip(0, 255).astype(np.uint8), "RGB")


def rounded_mask(size, inset, radius):
    m = Image.new("L", (size, size), 0)
    d = ImageDraw.Draw(m)
    d.rounded_rectangle([inset, inset, size - inset - 1, size - inset - 1], radius=radius, fill=255)
    return m


def draw_thick_polyline(layer, pts, width, fill):
    d = ImageDraw.Draw(layer)
    d.line(pts, fill=fill, width=width, joint="curve")
    r = width / 2.0
    for (x, y) in pts:
        d.ellipse([x - r, y - r, x + r, y + r], fill=fill)


def build_icon_master(size=1024):
    S = size
    # 배경: 크림 + 은은한 웜 글로우
    bg = Image.new("RGB", (S, S), CREAM)
    grad = linear_gradient((S, S), [(0.0, (255, 250, 244)), (0.55, CREAM), (1.0, (243, 233, 223))], angle_deg=160)
    bg = Image.blend(bg, grad, 0.85)

    inset = int(S * 0.094)
    tile_size = S - inset * 2
    radius = int(S * 0.235)

    # 그림자
    shadow = Image.new("L", (S, S), 0)
    sd = ImageDraw.Draw(shadow)
    sd.rounded_rectangle([inset, inset + int(S * 0.02), S - inset - 1, S - inset - 1 + int(S * 0.02)],
                         radius=radius, fill=110)
    shadow = shadow.filter(ImageFilter.GaussianBlur(int(S * 0.030)))
    shadow_rgba = Image.new("RGBA", (S, S), (120, 55, 35, 0))
    shadow_rgba.putalpha(shadow)
    base = bg.convert("RGBA")
    base.alpha_composite(shadow_rgba)

    # 타일 그라데이션 (135deg: #FF9A76 -> #FF7A59 -> #F4607E)
    tile_grad = linear_gradient(
        (tile_size, tile_size),
        [(0.0, HERO_A), (0.48, HERO_B), (1.0, HERO_C)],
        angle_deg=135,
    ).convert("RGBA")
    tile_mask = rounded_mask(tile_size, 0, radius)
    tile = Image.new("RGBA", (tile_size, tile_size), (0, 0, 0, 0))
    tile.paste(tile_grad, (0, 0), tile_mask)

    # 좌상단 하이라이트
    hl = Image.new("L", (tile_size, tile_size), 0)
    hd = ImageDraw.Draw(hl)
    hd.ellipse([-tile_size * 0.25, -tile_size * 0.45, tile_size * 0.72, tile_size * 0.42], fill=52)
    hl = hl.filter(ImageFilter.GaussianBlur(int(tile_size * 0.06)))
    hl_img = Image.new("RGBA", (tile_size, tile_size), (255, 255, 255, 0))
    hl_img.putalpha(Image.composite(hl, Image.new("L", (tile_size, tile_size), 0), tile_mask))
    tile.alpha_composite(hl_img)

    # 체크 마크
    t = float(tile_size)
    def p(fx, fy):
        return (fx * t, fy * t)

    check_layer = Image.new("RGBA", (tile_size, tile_size), (0, 0, 0, 0))
    chk_pts = [p(0.29, 0.44), p(0.43, 0.58), p(0.71, 0.295)]
    # 체크 그림자
    chk_shadow = Image.new("RGBA", (tile_size, tile_size), (0, 0, 0, 0))
    draw_thick_polyline(chk_shadow, [(x, y + t * 0.012) for x, y in chk_pts], int(t * 0.096), (150, 45, 45, 70))
    chk_shadow = chk_shadow.filter(ImageFilter.GaussianBlur(int(t * 0.012)))
    tile.alpha_composite(chk_shadow)
    draw_thick_polyline(check_layer, chk_pts, int(t * 0.092), (255, 255, 255, 255))
    tile.alpha_composite(check_layer)

    # 1·2·3순위 점 3개
    dot_layer = Image.new("RGBA", (tile_size, tile_size), (0, 0, 0, 0))
    dd = ImageDraw.Draw(dot_layer)
    dot_r = t * 0.026
    dot_y = t * 0.745
    for fx, alpha in ((0.375, 255), (0.50, 190), (0.625, 120)):
        cx = fx * t
        dd.ellipse([cx - dot_r, dot_y - dot_r, cx + dot_r, dot_y + dot_r], fill=(255, 255, 255, alpha))
    tile.alpha_composite(dot_layer)

    base.alpha_composite(tile, (inset, inset))
    return base


def make_round(img):
    S = img.size[0]
    mask = Image.new("L", (S, S), 0)
    ImageDraw.Draw(mask).ellipse([0, 0, S - 1, S - 1], fill=255)
    out = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    out.paste(img.convert("RGBA"), (0, 0), mask)
    return out


def font(size):
    return ImageFont.truetype(FONT_KR, size)


def text_bold(draw, xy, s, fnt, fill, stroke=1, anchor="la"):
    draw.text(xy, s, font=fnt, fill=fill, stroke_width=stroke, stroke_fill=fill, anchor=anchor)


def text_mean_line(draw, x, baseline_y, big_size, small_size, fill, small_fill, stroke=1):
    """지(도) · 목(표) · 투(두리스트) — 지·목·투는 크게, 괄호 뜻풀이는 작고 살짝 연하게, 베이스라인 맞춤."""
    big_f, small_f = font(big_size), font(small_size)
    segs = [
        ("지", True), ("(도)", False), (" · ", False),
        ("목", True), ("(표)", False), (" · ", False),
        ("투", True), ("(두리스트)", False),
    ]
    cur = x
    for s, is_big in segs:
        if is_big:
            draw.text((cur, baseline_y), s, font=big_f, fill=fill, stroke_width=stroke,
                      stroke_fill=fill, anchor="ls")
            cur += draw.textlength(s, font=big_f)
        else:
            draw.text((cur, baseline_y), s, font=small_f, fill=small_fill, anchor="ls")
            cur += draw.textlength(s, font=small_f)
    return cur


def build_widget_preview(w=600, h=300, transparent=True):
    scale = 2
    W, H = w * scale, h * scale
    img = Image.new("RGBA", (W, H), (0, 0, 0, 0))

    # 카드
    card_mask = Image.new("L", (W, H), 0)
    ImageDraw.Draw(card_mask).rounded_rectangle([8, 8, W - 9, H - 9], radius=44 * scale, fill=255)
    shadow = card_mask.filter(ImageFilter.GaussianBlur(10 * scale))
    shadow_img = Image.new("RGBA", (W, H), (120, 55, 35, 0))
    shadow_img.putalpha(shadow.point(lambda v: int(v * 0.22)))
    img.alpha_composite(shadow_img)

    card = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(card).rounded_rectangle([8, 8, W - 9, H - 9], radius=44 * scale, fill=CARD + (255,))
    # 테두리
    d = ImageDraw.Draw(card)
    d.rounded_rectangle([8, 8, W - 9, H - 9], radius=44 * scale, outline=(255, 122, 89, 36), width=2 * scale)
    img.alpha_composite(card)

    d = ImageDraw.Draw(img)
    pad_x = 34 * scale
    top = 24 * scale

    # 헤더
    text_bold(d, (pad_x, top), "지목투", font(22 * scale), TEXT, stroke=1)
    d.text((W - pad_x, top + 4 * scale), "12월 18일 금", font=font(15 * scale), fill=QUIET, anchor="ra")
    # 나의 목표 (위젯 상단에 표시되는 사용자 목표 문구)
    text_bold(d, (pad_x, top + 33 * scale), "나의 목표 · 주 3회 30분 운동", font(14 * scale), KEY, stroke=1)

    rows = [
        ("1순위", RED, RED_BG, "오전 10시 고객 미팅 자료 마무리"),
        ("2순위", AMBER, AMBER_BG, "밀린 메일 회신 및 일정 확인"),
        ("3순위", GREEN, GREEN_BG, "내일 업무 준비 및 자료 정리"),
    ]
    y = top + 66 * scale
    for badge, color, bg, label in rows:
        # 체크박스
        box = 22 * scale
        d.rounded_rectangle([pad_x, y + 3 * scale, pad_x + box, y + 3 * scale + box], radius=6 * scale,
                            outline=KEY + (255,), width=2 * scale)
        # 배지
        bf = font(13 * scale)
        tw = d.textlength(badge, font=bf)
        bx = pad_x + box + 12 * scale
        d.rounded_rectangle([bx, y + 1 * scale, bx + tw + 18 * scale, y + 26 * scale], radius=12 * scale, fill=bg + (255,))
        text_bold(d, (bx + 9 * scale, y + 4 * scale), badge, bf, color, stroke=1)
        # 텍스트
        d.text((bx + tw + 28 * scale, y + 1 * scale), label, font=font(17 * scale), fill=TEXT)
        y += 54 * scale

    # 푸터
    fy = H - 40 * scale
    d.text((pad_x, fy), "남은 3개", font=font(14 * scale), fill=QUIET)
    text_bold(d, (W - pad_x, fy), "앱 열기 →", font(14 * scale), KEY, stroke=1, anchor="ra")

    img = img.resize((w, h), Image.LANCZOS)
    return img


def build_feature_graphic(w=1024, h=500):
    from PIL import ImageChops

    scale = 2
    W, H = w * scale, h * scale
    bg = linear_gradient((W, H), [(0.0, HERO_A), (0.5, HERO_B), (1.0, HERO_C)], angle_deg=120).convert("RGBA")

    # 장식 원 (반투명 레이어 합성)
    deco = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    dd = ImageDraw.Draw(deco)
    dd.ellipse([W * 0.68, -H * 0.55, W * 1.25, H * 0.70], fill=(255, 255, 255, 26))
    dd.ellipse([-W * 0.18, H * 0.55, W * 0.35, H * 1.35], fill=(255, 255, 255, 22))
    bg.alpha_composite(deco)

    d = ImageDraw.Draw(bg)

    # 왼쪽 문구
    x0 = int(W * 0.055)
    text_bold(d, (x0, int(H * 0.20)), "지목투", font(int(H * 0.165)), (255, 255, 255), stroke=3 * scale)
    mean_big = int(H * 0.090)   # 출력 1024x500 기준 약 45pt
    mean_small = int(H * 0.055)  # 약 27.5pt
    mean_small_fill = (255, 231, 225)  # 흰색을 배경 코랄에 18% 섞은 살짝 연한 톤
    text_mean_line(d, x0, int(H * 0.42) + int(mean_big * 0.80), mean_big, mean_small,
                   (255, 255, 255), mean_small_fill, stroke=1 * scale)
    d.text((x0, int(H * 0.515)), "내 삶의 지도를 그리고, 월별 목표로 점수를 매기며,", font=font(int(H * 0.050)),
           fill=(255, 255, 255, 255))
    d.text((x0, int(H * 0.578)), "오늘의 1·2·3순위를 실행하는 플래너", font=font(int(H * 0.050)),
           fill=(255, 255, 255, 235))

    # 칩 (반투명 배경은 레이어 합성 후 글자 그리기)
    chip_text = "홈 화면 위젯으로 바로 보고 체크"
    cf = font(int(H * 0.050))
    cw = d.textlength(chip_text, font=cf)
    ctop = int(H * 0.74)
    chip_h = int(H * 0.115)
    chip_layer = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    cld = ImageDraw.Draw(chip_layer)
    cld.rounded_rectangle([x0, ctop, x0 + cw + int(H * 0.07), ctop + chip_h], radius=chip_h // 2,
                          fill=(255, 255, 255, 46), outline=(255, 255, 255, 140), width=2 * scale)
    bg.alpha_composite(chip_layer)
    d.text((x0 + int(H * 0.035), ctop + int(H * 0.022)), chip_text, font=cf, fill=(255, 255, 255, 255))

    # 오른쪽: 크림 카드 목업 (별도 이미지로 그린 뒤 카드 모양으로 클립)
    cw_, ch_ = int(W * 0.32), int(H * 0.72)
    cx, cy = int(W * 0.635), int(H * 0.14)

    shadow = Image.new("L", (W, H), 0)
    ImageDraw.Draw(shadow).rounded_rectangle([cx, cy + 14 * scale, cx + cw_, cy + ch_ + 14 * scale],
                                             radius=34 * scale, fill=120)
    shadow = shadow.filter(ImageFilter.GaussianBlur(16 * scale))
    sh_img = Image.new("RGBA", (W, H), (140, 40, 60, 0))
    sh_img.putalpha(shadow.point(lambda v: int(v * 0.35)))
    bg.alpha_composite(sh_img)

    card = Image.new("RGBA", (cw_, ch_), CREAM + (255,))
    band_h = int(ch_ * 0.30)
    band = linear_gradient((cw_, band_h), [(0.0, HERO_A), (0.5, HERO_B), (1.0, HERO_C)], angle_deg=120).convert("RGBA")
    band_mask = Image.new("L", (cw_, band_h), 0)
    ImageDraw.Draw(band_mask).rounded_rectangle([0, 0, cw_ - 1, band_h + 60 * scale], radius=30 * scale, fill=255)
    card.paste(band, (0, 0), band_mask)

    cd = ImageDraw.Draw(card)
    px = int(cw_ * 0.10)
    text_bold(cd, (px, int(ch_ * 0.075)), "지목투", font(int(ch_ * 0.085)), (255, 255, 255), stroke=1 * scale)
    cd.text((px, int(ch_ * 0.175)), "남은 3  ·  완료 1 / 전체 4", font=font(int(ch_ * 0.050)),
            fill=(255, 255, 255, 255))
    bx0, bx1 = px, cw_ - int(cw_ * 0.10)
    by = int(ch_ * 0.255)
    bh = int(ch_ * 0.022)
    cd.rounded_rectangle([bx0, by, bx1, by + bh], radius=bh // 2, fill=(255, 255, 255, 90))
    cd.rounded_rectangle([bx0, by, bx0 + int((bx1 - bx0) * 0.25), by + bh], radius=bh // 2, fill=(255, 255, 255, 255))

    items = [
        ("1순위", RED, RED_BG, "고객 미팅 자료 마무리", False),
        ("2순위", AMBER, AMBER_BG, "밀린 메일 회신하기", False),
        ("3순위", GREEN, GREEN_BG, "내일 업무 자료 정리", False),
        ("1순위", RED, RED_BG, "어제 끝낸 일 확인", True),
    ]
    iy = int(ch_ * 0.36)
    row_h = int(ch_ * 0.145)
    for badge, color, bgc, label, done in items:
        cd.rounded_rectangle([px - int(cw_ * 0.03), iy, cw_ - int(cw_ * 0.04), iy + row_h - 8 * scale],
                             radius=18 * scale, fill=(255, 255, 255, 255))
        box = int(ch_ * 0.068)
        bxx, byy = px, iy + (row_h - box) // 2 - 4 * scale
        if done:
            cd.rounded_rectangle([bxx, byy, bxx + box, byy + box], radius=6 * scale, fill=KEY + (255,))
            p1 = (bxx + box * 0.25, byy + box * 0.52)
            p2 = (bxx + box * 0.43, byy + box * 0.70)
            p3 = (bxx + box * 0.77, byy + box * 0.30)
            cd.line([p1, p2, p3], fill=(255, 255, 255, 255), width=max(2, int(box * 0.14)), joint="curve")
        else:
            cd.rounded_rectangle([bxx, byy, bxx + box, byy + box], radius=6 * scale, outline=KEY + (255,), width=2 * scale)

        bf = font(int(ch_ * 0.038))
        tw = cd.textlength(badge, font=bf)
        bx = bxx + box + int(cw_ * 0.03)
        cd.rounded_rectangle([bx, byy - 2 * scale, bx + tw + 14 * scale, byy + box + 2 * scale],
                             radius=12 * scale, fill=bgc + (255,))
        text_bold(cd, (bx + 7 * scale, byy + 2 * scale), badge, bf, color, stroke=1)
        tcol = QUIET if done else TEXT
        tf = font(int(ch_ * 0.044))
        tx = bx + tw + 22 * scale
        cd.text((tx, byy + int(box * 0.10)), label, font=tf, fill=tcol)
        if done:
            twd = cd.textlength(label, font=tf)
            ly = byy + int(box * 0.58)
            cd.line([(tx, ly), (tx + twd, ly)], fill=QUIET, width=max(2, int(ch_ * 0.006)))
        iy += row_h

    # 카드 모양으로 클립
    clip_mask = Image.new("L", (cw_, ch_), 0)
    ImageDraw.Draw(clip_mask).rounded_rectangle([0, 0, cw_ - 1, ch_ - 1], radius=34 * scale, fill=255)
    card.putalpha(ImageChops.multiply(card.getchannel("A"), clip_mask))
    bg.alpha_composite(card, (cx, cy))

    return bg.convert("RGB").resize((w, h), Image.LANCZOS)


def main():
    os.makedirs(STORE, exist_ok=True)

    master = build_icon_master(1024)  # RGBA 1024

    # 1) 스토어 아이콘 512 (알파 없는 RGB)
    icon512 = master.resize((512, 512), Image.LANCZOS).convert("RGB")
    icon512.save(os.path.join(STORE, "icon_512.png"), "PNG", optimize=True)

    # 2) 레거시 런처 mipmap
    densities = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    round_master = make_round(master)
    for name, px in densities.items():
        out_dir = os.path.join(RES, "mipmap-" + name)
        os.makedirs(out_dir, exist_ok=True)
        master.resize((px, px), Image.LANCZOS).save(os.path.join(out_dir, "ic_launcher.png"), "PNG", optimize=True)
        round_master.resize((px, px), Image.LANCZOS).save(os.path.join(out_dir, "ic_launcher_round.png"), "PNG", optimize=True)

    # 3) 512 아이콘을 drawable에 미리보기용으로도 둠 (스토어 아이콘과 별개로 앱 내 사용 안 함)
    # 4) 위젯 미리보기
    wp = build_widget_preview(600, 300)
    wp.save(os.path.join(RES, "drawable", "widget_preview.png"), "PNG", optimize=True)
    wp.save(os.path.join(STORE, "widget_preview_600x300.png"), "PNG", optimize=True)

    # 5) 피처 그래픽
    fg = build_feature_graphic(1024, 500)
    fg.save(os.path.join(STORE, "feature_graphic_1024x500.png"), "PNG", optimize=True)

    # 아이콘 미리보기 (검수용)
    preview = Image.new("RGB", (512 + 512 + 32, 512), (240, 235, 228))
    preview.paste(icon512, (0, 0))
    preview.paste(round_master.resize((512, 512), Image.LANCZOS).convert("RGB"), (544, 0))
    preview.save(os.path.join(STORE, "_icon_preview.png"), "PNG", optimize=True)

    print("done")
    for p in [
        os.path.join(STORE, "icon_512.png"),
        os.path.join(STORE, "feature_graphic_1024x500.png"),
        os.path.join(STORE, "widget_preview_600x300.png"),
        os.path.join(STORE, "_icon_preview.png"),
    ]:
        print(p, os.path.getsize(p))


if __name__ == "__main__":
    main()
