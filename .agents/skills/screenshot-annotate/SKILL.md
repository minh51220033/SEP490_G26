---
name: screenshot-annotate
description: Annotate UI screenshots for User Manuals or documentation using Python Pillow with a clean red arrow and a single-line red label (no background box, no rounded rectangle).
---

# Screenshot Annotate (User Manual)

Use this skill when the user asks to annotate a screenshot with a red arrow and a short description for User Manuals or guides.

## Style Rules
- **Arrow**: Solid red (`#EF4444`), width `5px`, pointing directly to the target UI element.
- **Label**: Single line of bold red text (`#EF4444`, e.g. `arialbd.ttf`, size `22`) placed near the arrow tail.
- **No boxes / No background**: Do NOT draw a rounded rectangle around the target button or a background/border box behind the text.

## Quick Script Template (Python + Pillow)

```python
from PIL import Image, ImageDraw, ImageFont
import math

img = Image.open(in_path).convert("RGBA")
w, h = img.size
draw = ImageDraw.Draw(img)

# 1. Arrow from (ax1, ay1) to target (ax2, ay2)
ax1, ay1 = int(w * 0.80), int(h * 0.50)
ax2, ay2 = int(w * 0.738), int(h * 0.614)
draw.line([(ax1, ay1), (ax2, ay2)], fill="#EF4444", width=5)

angle = math.atan2(ay2 - ay1, ax2 - ax1)
arrow_len = 18
p1 = (ax2 - arrow_len * math.cos(angle - math.pi / 6), ay2 - arrow_len * math.sin(angle - math.pi / 6))
p2 = (ax2 - arrow_len * math.cos(angle + math.pi / 6), ay2 - arrow_len * math.sin(angle + math.pi / 6))
draw.polygon([(ax2, ay2), p1, p2], fill="#EF4444")

# 2. Single-line red text without background
font = ImageFont.truetype(r"C:\Windows\Fonts\arialbd.ttf", 22)
text = "Bấm nút này để ..."
bbox = draw.textbbox((0, 0), text, font=font)
th = bbox[3] - bbox[1]
draw.text((int(w * 0.72), ay1 - th - 10), text, fill="#EF4444", font=font)

img.save(out_path)
```

## Verification
- Always inspect the output image with `read_file` to confirm the arrow points accurately and the text does not overlap key UI elements.
