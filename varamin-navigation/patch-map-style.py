#!/usr/bin/env python3
"""Add visible speed-bump symbols to Atlas' offline MapLibre style."""
import json
from pathlib import Path

root = Path(".")
if not (root / "lib/map-style/src/main/assets/style-template.json").is_file():
    root = root / "atlas"
target = root / "lib/map-style/src/main/assets/style-template.json"
style = json.loads(target.read_text(encoding="utf-8"))
layers = style.get("layers")
if not isinstance(layers, list):
    raise SystemExit("Map style has no layers array")

circle_id = "varamin-traffic-calming-markers"
symbol_id = "varamin-traffic-calming-warning"
ids = {layer.get("id") for layer in layers}
if circle_id not in ids:
    layers.append({
        "id": circle_id,
        "type": "circle",
        "source": "openmaptiles",
        "source-layer": "traffic_calming",
        "minzoom": 13,
        "filter": ["has", "kind"],
        "paint": {
            "circle-radius": ["interpolate", ["linear"], ["zoom"], 13, 4, 17, 7],
            "circle-color": "#f57c00",
            "circle-opacity": 0.98,
            "circle-stroke-color": "#ffffff",
            "circle-stroke-width": 1.5
        }
    })
if symbol_id not in ids:
    layers.append({
        "id": symbol_id,
        "type": "symbol",
        "source": "openmaptiles",
        "source-layer": "traffic_calming",
        "minzoom": 13,
        "filter": ["has", "kind"],
        "layout": {
            "text-field": "!",
            "text-font": ["Roboto Medium"],
            "text-size": 10,
            "text-allow-overlap": True,
            "text-ignore-placement": True
        },
        "paint": {
            "text-color": "#ffffff",
            "text-halo-color": "#e65100",
            "text-halo-width": 0.6
        }
    })

target.write_text(json.dumps(style, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
print("Added offline traffic-calming markers to MapLibre style")
